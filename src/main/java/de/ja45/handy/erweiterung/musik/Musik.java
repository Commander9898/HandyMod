package de.ja45.handy.erweiterung.musik;

import de.ja45.handy.erweiterung.mixin.SoundEngineZugriff;
import de.ja45.handy.erweiterung.mixin.SoundManagerZugriff;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;

/**
 * Musik-Player: spielt die Lieder der Schallplatten nur für dich ab (Lautstärke = Regler „Plattenspieler“).
 * Solange etwas läuft, pausiert die normale Hintergrundmusik.
 */
public final class Musik {
    /** Ein Lied mit Schallplatte als Cover. */
    public record Lied(String id, String titel, String kuenstler, float laengeSek, ItemStack platte, Holder<JukeboxSong> song) {
    }

    private static List<Lied> bibliothek = List.of();
    private static List<Lied> warteschlange = new ArrayList<>();
    private static int index = -1;
    private static SoundInstance klang;
    private static boolean pausiert;
    private static long gestartetMs;
    private static long pausiertSeitMs;
    private static long pausenMs;
    private static int wartetTicks;
    private static boolean warHoerbar;
    private static boolean zufall;
    private static boolean wiederholen;
    private static int pauseTicks;

    private Musik() {
    }

    /** Alle Schallplatten-Lieder, die das Spiel kennt (braucht eine Welt). */
    public static List<Lied> bibliothek() {
        Minecraft mc = Minecraft.getInstance();
        if (bibliothek.isEmpty() && mc.level != null) {
            List<Lied> l = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                JukeboxPlayable jp = item.components().get(DataComponents.JUKEBOX_PLAYABLE);
                if (jp == null) {
                    continue;
                }
                Optional<Holder<JukeboxSong>> h = jp.song().unwrap(mc.level.registryAccess());
                if (h.isEmpty()) {
                    continue;
                }
                JukeboxSong s = h.get().value();
                String text = s.description().getString();
                String kuenstler = "Minecraft";
                String titel = text;
                int trenn = text.indexOf(" - ");
                if (trenn > 0) {
                    kuenstler = text.substring(0, trenn);
                    titel = text.substring(trenn + 3);
                }
                l.add(new Lied(BuiltInRegistries.ITEM.getKey(item).getPath(), titel, kuenstler, s.lengthInSeconds(), new ItemStack(item), h.get()));
            }
            l.sort((a, b) -> a.titel().compareToIgnoreCase(b.titel()));
            bibliothek = List.copyOf(l);
        }
        return bibliothek;
    }

    public static Lied aktuell() {
        return index >= 0 && index < warteschlange.size() ? warteschlange.get(index) : null;
    }

    public static boolean spielt() {
        return klang != null && !pausiert;
    }

    public static boolean aktiv() {
        return klang != null;
    }

    public static boolean zufall() {
        return zufall;
    }

    public static boolean wiederholen() {
        return wiederholen;
    }

    public static void zufallUmschalten() {
        zufall = !zufall;
        Lied jetzt = aktuell();
        warteschlange = new ArrayList<>(bibliothek());
        if (zufall) {
            Collections.shuffle(warteschlange);
        }
        index = jetzt == null ? -1 : warteschlange.indexOf(jetzt);
    }

    public static void wiederholenUmschalten() {
        wiederholen = !wiederholen;
    }

    /** Spielt ein Lied aus der Bibliothek; danach geht es in der Reihenfolge weiter. */
    public static void spielen(Lied lied) {
        warteschlange = new ArrayList<>(bibliothek());
        if (zufall) {
            Collections.shuffle(warteschlange);
            warteschlange.remove(lied);
            warteschlange.add(0, lied);
        }
        index = warteschlange.indexOf(lied);
        starten();
    }

    private static void starten() {
        stoppenIntern();
        Lied l = aktuell();
        if (l == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        klang = new SimpleSoundInstance(l.song().value().soundEvent().value().location(), SoundSource.RECORDS, 1f, 1f,
                RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(klang);
        pausiert = false;
        gestartetMs = System.currentTimeMillis();
        pausenMs = 0;
        wartetTicks = 20;
        warHoerbar = false;
    }

    public static void abspielenPause() {
        if (klang == null) {
            if (aktuell() != null) {
                starten();
            } else if (!bibliothek().isEmpty()) {
                spielen(bibliothek().get(0));
            }
            return;
        }
        kanal(!pausiert);
        if (pausiert) {
            pausenMs += System.currentTimeMillis() - pausiertSeitMs;
        } else {
            pausiertSeitMs = System.currentTimeMillis();
        }
        pausiert = !pausiert;
    }

    public static void weiter() {
        if (warteschlange.isEmpty()) {
            return;
        }
        index = (index + 1) % warteschlange.size();
        starten();
    }

    /** Wie beim iPhone: nach 3 Sekunden springt „Zurück“ an den Liedanfang. */
    public static void zurueck() {
        if (warteschlange.isEmpty()) {
            return;
        }
        if (sekunden() < 3) {
            index = (index - 1 + warteschlange.size()) % warteschlange.size();
        }
        starten();
    }

    public static void stoppen() {
        stoppenIntern();
        index = -1;
    }

    private static void stoppenIntern() {
        if (klang != null) {
            Minecraft.getInstance().getSoundManager().stop(klang);
        }
        klang = null;
        pausiert = false;
    }

    /** Gespielte Sekunden des aktuellen Lieds. */
    public static float sekunden() {
        if (klang == null) {
            return 0;
        }
        long ende = pausiert ? pausiertSeitMs : System.currentTimeMillis();
        return Math.max(0, (ende - gestartetMs - pausenMs) / 1000f);
    }

    public static float lautstaerke() {
        return (float) (double) Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.RECORDS).get();
    }

    public static void lautstaerke(float wert) {
        Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.RECORDS).set((double) Math.max(0f, Math.min(1f, wert)));
    }

    /** Jeden Client-Tick: Ende des Lieds erkennen. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (klang == null) {
            return;
        }
        if (mc.level == null) {
            stoppen();
            return;
        }
        if (pausiert) {
            // Sicherheitsnetz: falls etwas anderes den Kanal fortgesetzt hat, wieder anhalten
            if (++pauseTicks % 10 == 0) {
                pauseErzwingen();
            }
            return;
        }
        if (wartetTicks > 0) {
            wartetTicks--;
            return;
        }
        boolean hoerbar = mc.getSoundManager().isActive(klang);
        if (hoerbar) {
            warHoerbar = true;
            return;
        }
        if (!warHoerbar) {
            // Lied lädt noch (Streaming) – oder es gibt kein Tongerät: dann nach 10 s aufhören statt endlos weiterzuspringen
            if (sekunden() > 10) {
                stoppen();
            }
            return;
        }
        {
            if (wiederholen) {
                starten();
            } else if (index + 1 < warteschlange.size() || zufall) {
                weiter();
            } else {
                stoppen();
            }
        }
    }

    /** Hält ein pausiertes Lied an, falls Minecraft es eigenmächtig fortgesetzt hat. */
    public static void pauseErzwingen() {
        if (klang == null || !pausiert) {
            return;
        }
        try {
            var engine = ((SoundManagerZugriff) Minecraft.getInstance().getSoundManager()).handyErweiterung$engine();
            var handle = ((SoundEngineZugriff) engine).handyErweiterung$kanaele().get(klang);
            if (handle != null) {
                handle.execute(c -> {
                    if (c.playing()) {
                        c.pause();
                    }
                });
            }
        } catch (RuntimeException ignored) {
            // nichts zu tun
        }
    }

    /** Für Tests: spielt der Tonkanal gerade wirklich? {@code null}, wenn es keinen Kanal gibt (z. B. kein Tongerät). */
    public static Boolean kanalSpielt() {
        try {
            var engine = ((SoundManagerZugriff) Minecraft.getInstance().getSoundManager()).handyErweiterung$engine();
            var handle = ((SoundEngineZugriff) engine).handyErweiterung$kanaele().get(klang);
            if (handle == null) {
                return null;
            }
            var f = new java.util.concurrent.CompletableFuture<Boolean>();
            handle.execute(c -> f.complete(c.playing()));
            return f.get(2, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    private static void kanal(boolean pause) {
        try {
            var engine = ((SoundManagerZugriff) Minecraft.getInstance().getSoundManager()).handyErweiterung$engine();
            var handle = ((SoundEngineZugriff) engine).handyErweiterung$kanaele().get(klang);
            if (handle != null) {
                handle.execute(pause ? c -> c.pause() : c -> c.unpause());
            }
        } catch (RuntimeException ignored) {
            // Pausieren ist ein Extra – notfalls läuft das Lied weiter
        }
    }

    public static String zeit(float sek) {
        int s = Math.max(0, Math.round(sek));
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }
}
