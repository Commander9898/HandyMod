package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Ein Foto groß. Aus der Galerie/Kamera: an Freunde senden, als Story posten oder löschen.
 * Empfangene Snaps werden nur angezeigt.
 */
public final class FotoSeite implements Seite {
    private final Path pfad;
    private final boolean eigenes;
    private final Set<String> empfaenger = new LinkedHashSet<>();
    private boolean auswahl;
    private boolean story;
    private boolean loeschenFrage;
    private String meldung;

    public FotoSeite(Path pfad, boolean eigenes, String an) {
        this.pfad = pfad;
        this.eigenes = eigenes;
        if (an != null) {
            empfaenger.add(an);
            auswahl = true;
        }
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        Bilder.Textur t = Bilder.foto(pfad);
        if (t != null) {
            Bilder.zeichnen(z, t, z.x, z.y, z.b, z.h, false);
        }
        // Zurück
        z.kreis(z.x + 14, z.y + 22, 8f, 0x90000000);
        z.textMitte("×", z.x + 14, z.y + 18, Farben.WEISS);
        z.klickbar(z.x + 4, z.y + 12, 20, 20, HandyIntegration::zurueck);
        if (!eigenes) {
            return;
        }
        if (auswahl) {
            empfaengerWahl(z);
            return;
        }
        int y = z.y + z.h - 30;
        int x = z.x + 8;
        int b = z.b - 16;
        if (meldung != null) {
            int mb = z.font.width(meldung) + 14;
            z.rund(z.x + (z.b - mb) / 2f, y - 20, mb, 13, 6.5f, 0xD0000000);
            z.textMitte(meldung, z.x + z.b / 2, y - 17, MessengerSeite.GELB);
        }
        // Löschen | Story | Senden
        int lb = 34;
        z.rund(x, y, lb, 20, 10f, loeschenFrage ? MessengerSeite.ROT : 0xC0303034);
        z.textMitte(loeschenFrage ? "Sicher?" : "Lösch.", x + lb / 2, y + 6, Farben.WEISS);
        z.klickbar(x, y, lb, 20, this::loeschen);
        int sb = 46;
        z.rund(x + lb + 4, y, sb, 20, 10f, 0xC0303034);
        z.textMitte("+ Story", x + lb + 4 + sb / 2, y + 6, Farben.WEISS);
        z.klickbar(x + lb + 4, y, sb, 20, () -> {
            story = true;
            empfaenger.clear();
            auswahl = true;
        });
        int rx = x + lb + sb + 8;
        z.rund(rx, y, x + b - rx, 20, 10f, MessengerSeite.BLAU);
        z.textMitte("Senden an ➤", rx + (x + b - rx) / 2, y + 6, Farben.WEISS);
        z.klickbar(rx, y, x + b - rx, 20, () -> auswahl = true);
    }

    private void empfaengerWahl(Zeichner z) {
        int x = z.x + 6;
        int b = z.b - 12;
        int h = Math.min(z.h - 70, 40 + Math.max(1, Relay.freunde().size() + Relay.gruppen().size()) * 20 + 30);
        int y = z.y + z.h - h - 4;
        z.rund(x, y, b, h, 12f, 0xF2FFFFFF);
        z.text("Senden an …", x + 10, y + 8, 0xFF16191C);
        int ry = y + 22;
        // Meine Story
        zeile(z, x, ry, b, "Meine Story", story, null, null, () -> story = !story);
        ry += 20;
        for (Relay.Gruppe g : Relay.gruppen()) {
            if (ry + 20 > y + h - 28) {
                break;
            }
            String k = "#" + g.id();
            boolean an = empfaenger.contains(k);
            ChatSeite.gruppenBild(z, g, x + 12, ry + 2, 14);
            z.text(z.gekuerzt(g.name(), b - 70), x + 32, ry + 5, 0xFF16191C);
            z.kreis(x + b - 16, ry + 9, 6f, an ? MessengerSeite.BLAU : 0xFFD8D8DC);
            if (an) {
                z.textMitte("✔", x + b - 16, ry + 5, Farben.WEISS);
            } else {
                z.kreis(x + b - 16, ry + 9, 4.8f, Farben.WEISS);
            }
            z.klickbar(x, ry, b, 20, () -> {
                if (!empfaenger.remove(k)) {
                    empfaenger.add(k);
                }
            });
            ry += 20;
        }
        for (Freund f : Relay.freunde()) {
            if (ry + 20 > y + h - 28) {
                break;
            }
            boolean an = empfaenger.contains(f.name());
            zeile(z, x, ry, b, f.name(), an, f, f.skin(), () -> {
                if (!empfaenger.remove(f.name())) {
                    empfaenger.add(f.name());
                }
            });
            ry += 20;
        }
        if (Relay.freunde().isEmpty()) {
            z.text(Relay.angemeldet() ? "Noch keine Freunde." : "Nicht verbunden.", x + 12, ry + 4, 0xFF8E8E93);
        }
        boolean bereit = story || !empfaenger.isEmpty();
        int by = y + h - 26;
        z.rund(x + 8, by, 50, 20, 10f, 0xFFE5E5EA);
        z.textMitte("Abbr.", x + 33, by + 6, 0xFF16191C);
        z.klickbar(x + 8, by, 50, 20, () -> {
            auswahl = false;
            story = false;
            empfaenger.clear();
        });
        z.rund(x + 62, by, b - 70, 20, 10f, bereit ? MessengerSeite.BLAU : 0xFFB0D8F0);
        z.textMitte("Senden ➤", x + 62 + (b - 70) / 2, by + 6, Farben.WEISS);
        if (bereit) {
            z.klickbar(x + 62, by, b - 70, 20, this::senden);
        }
    }

    private static void zeile(Zeichner z, int x, int y, int b, String name, boolean an, Freund f, String skin, Runnable aktion) {
        if (f != null) {
            Bitmoji.kopf(z, f.uuid(), skin, x + 12, y + 2, 14, 0);
        } else {
            z.kreis(x + 19, y + 9, 7f, MessengerSeite.LILA);
            z.textMitte("+", x + 19, y + 5, Farben.WEISS);
        }
        z.text(z.gekuerzt(name, b - 70), x + 32, y + 5, 0xFF16191C);
        z.kreis(x + b - 16, y + 9, 6f, an ? MessengerSeite.BLAU : 0xFFD8D8DC);
        if (an) {
            z.textMitte("✔", x + b - 16, y + 5, Farben.WEISS);
        } else {
            z.kreis(x + b - 16, y + 9, 4.8f, Farben.WEISS);
        }
        z.klickbar(x, y, b, 20, aktion);
    }

    private void senden() {
        for (String n : empfaenger) {
            Relay.schreiben(n, null, pfad);
        }
        if (story) {
            Relay.storyPosten(pfad, null);
        }
        int anzahl = empfaenger.size();
        meldung = (anzahl > 0 ? "An " + anzahl + (anzahl == 1 ? " Freund" : " Freunde") : "") + (story ? (anzahl > 0 ? " + " : "") + "Story" : "")
                + " gesendet";
        auswahl = false;
        story = false;
        empfaenger.clear();
        MessengerSeite.kameraFuer = null;
    }

    private void loeschen() {
        if (!loeschenFrage) {
            loeschenFrage = true;
            return;
        }
        try {
            Bilder.vergessen(pfad);
            Files.deleteIfExists(pfad);
        } catch (Exception ignored) {
            // egal
        }
        HandyIntegration.zurueck();
    }

    /** Für Tests. */
    public void testSenden(String an, boolean alsStory) {
        empfaenger.clear();
        if (an != null) {
            empfaenger.add(an);
        }
        story = alsStory;
        senden();
    }

    public String meldung() {
        return meldung;
    }
}
