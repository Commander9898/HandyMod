package de.ja45.handy.erweiterung.werkzeuge.uhr;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Wecker, Timer und Stoppuhr – laufen auch, wenn das Handy zu ist. Klingeln = Ton + Hinweis oben rechts + Mitteilung. */
public final class Uhr {
    public static final Timer TIMER = new Timer();
    public static final Stoppuhr STOPPUHR = new Stoppuhr();

    private static JsonDatei<UhrDaten> datei;
    private static UhrDaten daten = new UhrDaten();
    private static long letzterTick = -1;
    private static int letzteEchtMinute = -1;
    private static int klingelnRest;

    private Uhr() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("uhr.json"), UhrDaten.class, UhrDaten::new);
        daten = datei.laden().pruefen();
    }

    public static List<Wecker> wecker() {
        return daten.wecker;
    }

    public static void speichern() {
        if (datei != null) {
            datei.speichern(daten);
        }
    }

    public static void hinzufuegen(Wecker w) {
        daten.wecker.add(w);
        daten.wecker.sort((a, b) -> a.spielzeit != b.spielzeit ? (a.spielzeit ? -1 : 1)
                : Integer.compare(a.stunde * 60 + a.minute, b.stunde * 60 + b.minute));
        speichern();
    }

    public static void entfernen(Wecker w) {
        daten.wecker.remove(w);
        speichern();
    }

    /** Jeden Client-Tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        long jetztMs = System.currentTimeMillis();
        if (TIMER.abgelaufen(jetztMs)) {
            klingeln("Timer", "Der Timer ist abgelaufen.");
        }
        // Spielzeit-Wecker
        if (mc.level != null) {
            long t = mc.level.getDayTime();
            if (letzterTick >= 0) {
                for (Wecker w : daten.wecker) {
                    if (w.an && w.spielzeit && Wecker.ueberschritten(letzterTick, t, w.tick())) {
                        klingeln("Wecker " + w.uhrzeit(), w.name.isEmpty() ? "Spielzeit " + w.uhrzeit() : w.name);
                    }
                }
            }
            letzterTick = t;
        } else {
            letzterTick = -1;
        }
        // Echtzeit-Wecker (einmal pro Minute prüfen)
        LocalTime echt = LocalTime.now();
        int minute = echt.getHour() * 60 + echt.getMinute();
        if (minute != letzteEchtMinute) {
            if (letzteEchtMinute >= 0) {
                for (Wecker w : daten.wecker) {
                    if (w.an && !w.spielzeit && w.stunde * 60 + w.minute == minute) {
                        klingeln("Wecker " + w.uhrzeit(), w.name.isEmpty() ? "Es ist " + w.uhrzeit() + " Uhr." : w.name);
                    }
                }
            }
            letzteEchtMinute = minute;
        }
        // Klingelton: 6 Glocken im Abstand von 10 Ticks
        if (klingelnRest > 0) {
            if (klingelnRest % 10 == 0) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.4f, 1f));
            }
            klingelnRest--;
        }
    }

    public static void klingeln(String titel, String text) {
        Minecraft mc = Minecraft.getInstance();
        klingelnRest = Mitteilungen.nichtStoeren() ? 0 : 60;
        SystemToast.add(mc.getToastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal(titel),
                Component.literal(text));
        Mitteilungen.hinzufuegen("Uhr", "app_uhr", titel, text, () -> HandyIntegration.oeffnen(new UhrSeite()));
    }
}
