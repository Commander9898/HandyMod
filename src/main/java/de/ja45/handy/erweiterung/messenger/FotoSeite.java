package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Ein Foto groß. Aus der Galerie: an Freunde senden, als Story posten oder löschen.
 * Empfangene Snaps werden nur angezeigt.
 */
public final class FotoSeite implements Seite {
    private final Path pfad;
    private final boolean eigenes;
    private final String ausChat;
    private EmpfaengerWahl wahl;
    private boolean loeschenFrage;
    private String meldung;
    /** Empfangener Snap: Name des Absenders bzw. „#id“ der Gruppe, um direkt zu antworten. */
    private String antwortAn;

    /** Empfangener Snap aus einem Chat: ansehen, speichern, mit einem Snap antworten. */
    public static FotoSeite empfangen(Path pfad, String antwortAn) {
        FotoSeite f = new FotoSeite(pfad, false, null);
        f.antwortAn = antwortAn;
        return f;
    }

    public FotoSeite(Path pfad, boolean eigenes, String an) {
        this.pfad = pfad;
        this.eigenes = eigenes;
        this.ausChat = an;
        if (an != null) {
            wahl = new EmpfaengerWahl(an);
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
            empfangenKnoepfe(z, t != null);
            return;
        }
        if (wahl != null) {
            wahl.zeichnen(z, () -> wahl = null, this::senden, () -> {
                wahl = null;
                HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.NeuerPostSeite(pfad));
            });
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
            wahl = new EmpfaengerWahl(null);
            wahl.story = true;
        });
        int rx = x + lb + sb + 8;
        z.rund(rx, y, x + b - rx, 20, 10f, MessengerSeite.BLAU);
        z.textMitte("Senden an ➤", rx + (x + b - rx) / 2, y + 6, Farben.WEISS);
        z.klickbar(rx, y, x + b - rx, 20, () -> wahl = new EmpfaengerWahl(ausChat));
    }

    private void empfangenKnoepfe(Zeichner z, boolean da) {
        int y = z.y + z.h - 30;
        int x = z.x + 8;
        int b = z.b - 16;
        if (meldung != null) {
            int mb = z.font.width(meldung) + 14;
            z.rund(z.x + (z.b - mb) / 2f, y - 20, mb, 13, 6.5f, 0xD0000000);
            z.textMitte(meldung, z.x + z.b / 2, y - 17, MessengerSeite.GELB);
        }
        int hb = antwortAn == null ? b : (b - 4) / 2;
        if (da) {
            z.rund(x, y, hb, 20, 10f, 0xC0303034);
            z.textMitte("Speichern", x + hb / 2, y + 6, Farben.WEISS);
            z.klickbar(x, y, hb, 20, this::inGalerie);
        }
        if (antwortAn != null) {
            z.rund(x + hb + 4, y, hb, 20, 10f, MessengerSeite.BLAU);
            z.textMitte("Antworten", x + hb + 4 + hb / 2, y + 6, Farben.WEISS);
            z.klickbar(x + hb + 4, y, hb, 20, () -> HandyIntegration.oeffnen(MessengerSeite.kameraFuer(antwortAn)));
        }
    }

    /** Snap in die eigene Galerie kopieren. */
    private void inGalerie() {
        try {
            Path ordner = Relay.ordner().resolve("galerie");
            Files.createDirectories(ordner);
            Path ziel = ordner.resolve("snap_" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                    + "_" + pfad.getFileName());
            Files.copy(pfad, ziel, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            meldung = "In der Galerie gespeichert";
        } catch (Exception e) {
            meldung = "Speichern hat nicht geklappt";
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return wahl != null && wahl.rad(delta);
    }

    private void senden(Set<String> an, boolean alsStory) {
        int anzahl = an.size();
        meldung = (anzahl > 0 ? "An " + anzahl + (anzahl == 1 ? " Freund" : " Freunde") : "") + (alsStory ? (anzahl > 0 ? " + " : "") + "Story" : "")
                + " gesendet";
        wahl = null;
        SnapVersand.senden(pfad, null, an, alsStory);
        SnapVersand.wegnavigieren(ausChat, an, alsStory);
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
        senden(an == null ? Set.of() : Set.of(an), alsStory);
    }

    public String meldung() {
        return meldung;
    }
}
