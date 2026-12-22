package de.ja45.handy.erweiterung.messenger.ton;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/**
 * Mikrofon und Lautsprecher für Anrufe in voller Qualität: 48 kHz, Mono, Blöcke von 20 ms (Sprachnachrichten bleiben bei
 * {@link Ton} mit 16 kHz).
 */
public final class AnrufTon {
    public static final int RATE = 48000;
    public static final int BLOCK = 960;
    private static final AudioFormat[] FORMATE = {
        new AudioFormat(48000, 16, 1, true, false),
        new AudioFormat(48000, 16, 2, true, false),
        new AudioFormat(44100, 16, 1, true, false),
        new AudioFormat(44100, 16, 2, true, false),
        new AudioFormat(32000, 16, 1, true, false),
        new AudioFormat(16000, 16, 1, true, false),
    };

    private volatile boolean laeuft = true;
    private volatile String mikrofonFehler;
    private volatile String lautsprecherFehler;

    /**
     * Startet beides.
     *
     * @param mikrofon bekommt alle 20 ms einen Block (eigener Thread)
     * @param mischung liefert die nächsten 20 ms für den Lautsprecher, null bei Stille
     */
    public AnrufTon(Consumer<short[]> mikrofon, Supplier<short[]> mischung) {
        faden("HandyMod-Anruf-Mikrofon", () -> aufnehmen(mikrofon));
        faden("HandyMod-Anruf-Lautsprecher", () -> abspielen(mischung));
    }

    private static void faden(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.setPriority(Thread.MAX_PRIORITY - 1); // Ton ruckelt sonst als Erstes, wenn der PC viel zu tun hat
        t.start();
    }

    public void stopp() {
        laeuft = false;
    }

    public String fehler() {
        return mikrofonFehler != null ? mikrofonFehler : lautsprecherFehler;
    }

    private void aufnehmen(Consumer<short[]> ziel) {
        TargetDataLine l = null;
        try {
            if (Ton.testMikrofon != null) {
                long naechster = System.nanoTime();
                while (laeuft) {
                    short[] drei = hoch(TonEinstellungen.verstaerken(Ton.testMikrofon.get(), TonEinstellungen.mikrofonFaktor()));
                    for (int i = 0; i < 3 && laeuft; i++) {
                        ziel.accept(java.util.Arrays.copyOfRange(drei, i * BLOCK, (i + 1) * BLOCK));
                        naechster += 20_000_000L;
                        long warte = naechster - System.nanoTime();
                        if (warte > 0) {
                            Thread.sleep(warte / 1_000_000, (int) (warte % 1_000_000));
                        }
                    }
                }
                return;
            }
            AudioFormat f = null;
            Exception letzter = null;
            for (Mixer m : new Mixer[] {TonEinstellungen.mixer(TonEinstellungen.daten().mikrofon), null}) {
                for (AudioFormat a : FORMATE) {
                    if (l != null) {
                        break;
                    }
                    try {
                        DataLine.Info info = new DataLine.Info(TargetDataLine.class, a);
                        TargetDataLine v = (TargetDataLine) (m != null ? m.getLine(info) : AudioSystem.getLine(info));
                        v.open(a, bytes(a) * 5);
                        l = v;
                        f = a;
                    } catch (Exception e) {
                        letzter = e;
                    }
                }
            }
            if (l == null) {
                throw letzter != null ? letzter : new IllegalStateException("kein Format");
            }
            l.start();
            byte[] puffer = new byte[bytes(f)];
            Umrechner um = new Umrechner(Math.round(f.getSampleRate()), RATE);
            while (laeuft) {
                int n = 0;
                while (n < puffer.length && laeuft) {
                    int r = l.read(puffer, n, puffer.length - n);
                    if (r <= 0) {
                        break;
                    }
                    n += r;
                }
                if (n < puffer.length) {
                    break;
                }
                short[] s = um.rechnen(mono(puffer, f.getChannels()), BLOCK);
                ziel.accept(TonEinstellungen.verstaerken(s, TonEinstellungen.mikrofonFaktor()));
            }
        } catch (InterruptedException e) {
            // Ende
        } catch (Exception e) {
            mikrofonFehler = "Kein Mikrofon gefunden oder Zugriff verweigert.";
            HandyErweiterung.LOG.warn("[HandyErweiterung] Mikrofon: {}", e.toString());
        } finally {
            if (l != null) {
                l.stop();
                l.close();
            }
        }
    }

    private void abspielen(Supplier<short[]> quelle) {
        SourceDataLine l = null;
        try {
            if (Ton.testLautsprecher != null) {
                short[] drei = new short[BLOCK * 3];
                int n = 0;
                long naechster = System.nanoTime();
                while (laeuft) {
                    short[] s = quelle.get();
                    if (s != null) {
                        System.arraycopy(s, 0, drei, n * BLOCK, BLOCK);
                        if (++n == 3) {
                            n = 0;
                            Ton.testLautsprecher.accept(runter(drei));
                        }
                    }
                    naechster += 20_000_000L;
                    long warte = naechster - System.nanoTime();
                    if (warte > 0) {
                        Thread.sleep(warte / 1_000_000, (int) (warte % 1_000_000));
                    }
                }
                return;
            }
            AudioFormat f = null;
            Exception letzter = null;
            for (Mixer m : new Mixer[] {TonEinstellungen.mixer(TonEinstellungen.daten().ausgabe), null}) {
                for (AudioFormat a : FORMATE) {
                    if (l != null) {
                        break;
                    }
                    try {
                        DataLine.Info info = new DataLine.Info(SourceDataLine.class, a);
                        SourceDataLine v = (SourceDataLine) (m != null ? m.getLine(info) : AudioSystem.getLine(info));
                        v.open(a, bytes(a) * 4);
                        l = v;
                        f = a;
                    } catch (Exception e) {
                        letzter = e;
                    }
                }
            }
            if (l == null) {
                throw letzter != null ? letzter : new IllegalStateException("kein Format");
            }
            l.start();
            int frames = bytes(f) / 2 / f.getChannels();
            Umrechner um = new Umrechner(RATE, Math.round(f.getSampleRate()));
            short[] still = new short[BLOCK];
            while (laeuft) {
                short[] s = quelle.get();
                short[] z = um.rechnen(s == null ? still : s, frames);
                byte[] b = new byte[frames * 2 * f.getChannels()];
                float laut = Ton.lautstaerke();
                for (int i = 0; i < frames; i++) {
                    int v = Math.round(z[i] * laut);
                    for (int k = 0; k < f.getChannels(); k++) {
                        int o = (i * f.getChannels() + k) * 2;
                        b[o] = (byte) v;
                        b[o + 1] = (byte) (v >> 8);
                    }
                }
                l.write(b, 0, b.length); // wartet, bis Platz ist – das gibt den Takt vor
            }
        } catch (InterruptedException e) {
            // Ende
        } catch (Exception e) {
            lautsprecherFehler = "Kein Lautsprecher gefunden.";
            HandyErweiterung.LOG.warn("[HandyErweiterung] Lautsprecher: {}", e.toString());
        } finally {
            if (l != null) {
                l.close();
            }
        }
    }

    private static int bytes(AudioFormat f) {
        return Math.round(f.getSampleRate() / 50) * f.getChannels() * 2;
    }

    private static short[] mono(byte[] b, int kanaele) {
        short[] s = new short[b.length / 2 / kanaele];
        for (int i = 0; i < s.length; i++) {
            int summe = 0;
            for (int k = 0; k < kanaele; k++) {
                int o = (i * kanaele + k) * 2;
                summe += (short) (b[o] & 0xFF | b[o + 1] << 8);
            }
            s[i] = (short) (summe / kanaele);
        }
        return s;
    }

    /** Rechnet fortlaufend auf eine andere Abtastrate um, ohne Knacken zwischen den Blöcken. */
    static final class Umrechner {
        private final boolean gleich;
        private short letzter;

        Umrechner(int von, int nach) {
            gleich = von == nach;
        }

        short[] rechnen(short[] s, int n) {
            if (gleich) {
                return s;
            }
            short[] z = new short[n];
            double f = s.length / (double) n;
            for (int i = 0; i < n; i++) {
                double p = (i + 1) * f - 1;
                int a = (int) Math.floor(p);
                double t = p - a;
                int x0 = a < 0 ? letzter : s[a];
                int x1 = s[Math.min(s.length - 1, a + 1)];
                z[i] = (short) Math.round(x0 * (1 - t) + x1 * t);
            }
            letzter = s[s.length - 1];
            return z;
        }
    }

    /** 16 kHz → 48 kHz. */
    public static short[] hoch(short[] s) {
        short[] z = new short[s.length * 3];
        for (int i = 0; i < s.length; i++) {
            int a = s[i];
            int b = i + 1 < s.length ? s[i + 1] : a;
            z[i * 3] = (short) a;
            z[i * 3 + 1] = (short) ((a * 2 + b) / 3);
            z[i * 3 + 2] = (short) ((a + b * 2) / 3);
        }
        return z;
    }

    /** 48 kHz → 16 kHz. */
    public static short[] runter(short[] s) {
        short[] z = new short[s.length / 3];
        for (int i = 0; i < z.length; i++) {
            z[i] = (short) ((s[i * 3] + s[i * 3 + 1] + s[i * 3 + 2]) / 3);
        }
        return z;
    }
}
