package de.ja45.handy.erweiterung.messenger.ton;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.function.Consumer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/**
 * Mikrofon und Lautsprecher für Anrufe und Sprachnachrichten (16 kHz, Mono, 16 Bit), über javax.sound.
 * Blöcke à 60 ms (960 Abtastwerte). Für Tests lassen sich Mikrofon und Lautsprecher ersetzen.
 */
public final class Ton {
    public static final int RATE = 16000;
    public static final int BLOCK = 960;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    /**
     * Nicht jede Soundkarte kann 16 kHz mono direkt. Dann nehmen wir das nächste Format, das sie kann,
     * und rechnen selbst um (Sprachnachrichten und Anrufe bleiben intern 16 kHz mono).
     */
    private static final AudioFormat[] FORMATE = {
        FORMAT,
        new AudioFormat(48000, 16, 1, true, false),
        new AudioFormat(48000, 16, 2, true, false),
        new AudioFormat(44100, 16, 1, true, false),
        new AudioFormat(44100, 16, 2, true, false),
        new AudioFormat(32000, 16, 1, true, false),
        new AudioFormat(22050, 16, 1, true, false),
    };

    /** Test-Ersatz: liefert statt des Mikrofons diese Quelle (ein Block pro Aufruf). */
    public static volatile java.util.function.Supplier<short[]> testMikrofon;
    /** Test-Ersatz: bekommt alles, was abgespielt würde. */
    public static volatile Consumer<short[]> testLautsprecher;

    private Ton() {
    }

    // ------------------------------------------------------------------ Aufnahme

    /** Laufende Aufnahme; {@link #stopp()} beendet sie. */
    public static final class Aufnahme {
        private volatile boolean laeuft = true;
        private volatile String fehler;
        private TargetDataLine leitung;

        public boolean laeuft() {
            return laeuft;
        }

        public String fehler() {
            return fehler;
        }

        public void stopp() {
            laeuft = false;
            if (leitung != null) {
                leitung.stop();
                leitung.close();
            }
        }
    }

    /** Startet das Mikrofon; {@code block} bekommt alle 60 ms einen Block (im eigenen Thread). */
    public static Aufnahme aufnehmen(Consumer<short[]> block) {
        Aufnahme a = new Aufnahme();
        Thread t = new Thread(() -> {
            try {
                if (testMikrofon != null) {
                    long naechster = System.nanoTime();
                    while (a.laeuft) {
                        block.accept(TonEinstellungen.verstaerken(testMikrofon.get(), TonEinstellungen.mikrofonFaktor()));
                        naechster += 60_000_000L;
                        long warte = naechster - System.nanoTime();
                        if (warte > 0) {
                            Thread.sleep(warte / 1_000_000, (int) (warte % 1_000_000));
                        }
                    }
                    return;
                }
                AudioFormat fmt = null;
                TargetDataLine l = null;
                Exception letzter = null;
                javax.sound.sampled.Mixer gewaehlt = TonEinstellungen.mixer(TonEinstellungen.daten().mikrofon);
                for (int versuch = 0; versuch < 2 && l == null; versuch++) {
                    javax.sound.sampled.Mixer m = versuch == 0 ? gewaehlt : null;
                    if (versuch == 0 && m == null) {
                        continue;
                    }
                for (AudioFormat f : FORMATE) {
                    try {
                        DataLine.Info info = new DataLine.Info(TargetDataLine.class, f);
                        l = (TargetDataLine) (m != null ? m.getLine(info) : AudioSystem.getLine(info));
                        l.open(f, Umrechnen.bytesProBlock(f) * 4);
                        fmt = f;
                        break;
                    } catch (Exception e) {
                        letzter = e;
                        l = null;
                    }
                }
                }
                if (l == null) {
                    throw letzter != null ? letzter : new IllegalStateException("kein Format");
                }
                a.leitung = l;
                l.start();
                byte[] puffer = new byte[Umrechnen.bytesProBlock(fmt)];
                while (a.laeuft) {
                    int n = 0;
                    while (n < puffer.length && a.laeuft) {
                        int r = l.read(puffer, n, puffer.length - n);
                        if (r <= 0) {
                            break;
                        }
                        n += r;
                    }
                    if (n < puffer.length) {
                        break;
                    }
                    block.accept(TonEinstellungen.verstaerken(Umrechnen.zuBlock(puffer, Math.round(fmt.getSampleRate()), fmt.getChannels()),
                            TonEinstellungen.mikrofonFaktor()));
                }
            } catch (Exception e) {
                a.fehler = "Kein Mikrofon gefunden oder Zugriff verweigert.";
                HandyErweiterung.LOG.warn("[HandyErweiterung] Mikrofon: {}", e.toString());
            } finally {
                a.laeuft = false;
            }
        }, "HandyMod-Mikrofon");
        t.setDaemon(true);
        t.start();
        return a;
    }

    // ------------------------------------------------------------------ Wiedergabe

    /** Lautsprecher mit kleinem Puffer gegen Ruckler; Blöcke werden der Reihe nach abgespielt. */
    public static final class Wiedergabe {
        private final LinkedBlockingDeque<short[]> warteschlange = new LinkedBlockingDeque<>(50);
        private final java.util.concurrent.ConcurrentLinkedQueue<short[]> warteschlangeUnbegrenzt = new java.util.concurrent.ConcurrentLinkedQueue<>();
        private volatile boolean laeuft = true;
        private volatile String fehler;
        private final boolean puffern;

        Wiedergabe(boolean puffern) {
            this.puffern = puffern;
        }

        public void einreihen(short[] block) {
            if (!warteschlange.offerLast(block)) {
                warteschlange.pollFirst(); // zu viel Verzug: ältesten Block verwerfen
                warteschlange.offerLast(block);
            }
        }

        public void stopp() {
            laeuft = false;
        }

        /** Für Sprachnachrichten: alles einreihen, nichts verwerfen. */
        public void einreihenWartend(short[] block) {
            warteschlangeUnbegrenzt.add(block);
        }

        /** Ende markieren: abspielen, was noch da ist, dann aufhören. */
        public void fertig() {
            warteschlangeUnbegrenzt.add(new short[0]);
        }

        public boolean laeuft() {
            return laeuft;
        }

        public String fehler() {
            return fehler;
        }

        int puffer() {
            return warteschlange.size();
        }
    }

    public static Wiedergabe abspielen(boolean puffern) {
        Wiedergabe w = new Wiedergabe(puffern);
        Thread t = new Thread(() -> {
            SourceDataLine l = null;
            try {
                AudioFormat fmt = FORMAT;
                if (testLautsprecher == null) {
                    Exception letzter = null;
                    javax.sound.sampled.Mixer gewaehlt = TonEinstellungen.mixer(TonEinstellungen.daten().ausgabe);
                    for (int versuch = 0; versuch < 2 && l == null; versuch++) {
                        javax.sound.sampled.Mixer m = versuch == 0 ? gewaehlt : null;
                        if (versuch == 0 && m == null) {
                            continue;
                        }
                        for (AudioFormat f : FORMATE) {
                            try {
                                DataLine.Info info = new DataLine.Info(SourceDataLine.class, f);
                                l = (SourceDataLine) (m != null ? m.getLine(info) : AudioSystem.getLine(info));
                                l.open(f, Umrechnen.bytesProBlock(f) * 6);
                                fmt = f;
                                break;
                            } catch (Exception e) {
                                letzter = e;
                                l = null;
                            }
                        }
                    }
                    if (l == null) {
                        throw letzter != null ? letzter : new IllegalStateException("kein Format");
                    }
                    l.start();
                }
                final int zielRate = Math.round(fmt.getSampleRate());
                final int kanaele = fmt.getChannels();
                boolean gestartet = !puffern;
                while (w.laeuft) {
                    if (!gestartet) {
                        if (w.puffer() < 3) {
                            Thread.sleep(10);
                            continue;
                        }
                        gestartet = true;
                    }
                    short[] s = w.warteschlangeUnbegrenzt.poll();
                    if (s == null) {
                        s = w.warteschlange.pollFirst(200, java.util.concurrent.TimeUnit.MILLISECONDS);
                    }
                    if (s == null) {
                        if (puffern) {
                            gestartet = false; // Lücke: neu puffern
                        }
                        continue;
                    }
                    if (s.length == 0) {
                        break;
                    }
                    float lautstaerke = lautstaerke();
                    if (testLautsprecher != null) {
                        testLautsprecher.accept(s);
                        Thread.sleep(60);
                        continue;
                    }
                    byte[] aus = Umrechnen.vonBlock(s, lautstaerke, zielRate, kanaele);
                    l.write(aus, 0, aus.length);
                }
                if (l != null) {
                    l.drain();
                }
            } catch (Exception e) {
                w.fehler = "Kein Lautsprecher gefunden.";
                HandyErweiterung.LOG.warn("[HandyErweiterung] Lautsprecher: {}", e.toString());
            } finally {
                if (l != null) {
                    l.close();
                }
                w.laeuft = false;
            }
        }, "HandyMod-Lautsprecher");
        t.setDaemon(true);
        t.start();
        return w;
    }

    /** Lautstärke aus den Minecraft-Einstellungen (Gesamt × „Sprache/Stimme“). */
    static float lautstaerke() {
        try {
            var o = Minecraft.getInstance().options;
            return (float) (o.getSoundSourceVolume(SoundSource.MASTER) * o.getSoundSourceVolume(SoundSource.VOICE));
        } catch (Exception e) {
            return 1f;
        }
    }

    /** Pegel 0..1 eines Blocks (für die Anzeige). */
    public static float pegel(short[] s) {
        long summe = 0;
        for (short v : s) {
            summe += (long) v * v;
        }
        return s.length == 0 ? 0 : (float) Math.min(1.0, Math.sqrt(summe / (double) s.length) / 8000.0);
    }
}
