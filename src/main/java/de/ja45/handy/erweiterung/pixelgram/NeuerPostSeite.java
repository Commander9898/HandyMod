package de.ja45.handy.erweiterung.pixelgram;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Bilder;
import de.ja45.handy.erweiterung.messenger.FotoSeite;
import de.ja45.handy.erweiterung.messenger.GalerieSeite;
import de.ja45.handy.erweiterung.messenger.MessengerSeite;
import de.ja45.handy.erweiterung.messenger.SnapEditor;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Textfeld;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import org.lwjgl.glfw.GLFW;

/** Letzter Schritt vor dem Posten: Vorschau, Bildtext, „Teilen“. */
public final class NeuerPostSeite implements Seite {
    private final Path bild;
    private final Textfeld text = new Textfeld(Pixelgram.MAX_TEXT, "Bildunterschrift schreiben …");
    private String meldung;

    public NeuerPostSeite(Path bild) {
        this.bild = bild;
    }

    @Override
    public boolean dunkleStatusleiste() {
        return true;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        z.rechteck(z.x, z.y, z.b, z.h, Farben.HINTERGRUND);
        int y = z.y + z.kopf("Neuer Beitrag", HandyIntegration::zurueck) + 2;
        int x = z.x + 8;
        int b = z.b - 16;
        // Vorschau
        Bilder.Textur t = Bilder.foto(bild);
        int vh = Math.min(Math.round(b * 1.1f), Math.round(z.h * 0.42f));
        if (t != null) {
            Bilder.zeichnen(z, t, x, y, b, vh, false);
        } else {
            z.rund(x, y, b, vh, 6f, Farben.FLAECHE);
            z.textMitte("Foto fehlt", x + b / 2, y + vh / 2 - 4, Farben.TEXT_GRAU);
        }
        y += vh + 6;
        text.zeichnen(z, x, y, b, 44);
        z.klickbar(x, y, b, 44, () -> text.fokus(true));
        y += 46;
        Bausteine.textSkaliert(z, text.text().length() + "/" + Pixelgram.MAX_TEXT, x + 2, y, 0.7f, Farben.TEXT_GRAU);
        Bausteine.textSkaliert(z, "Sichtbar für alle mit der HandyMod", x + b - Math.round(z.font.width("Sichtbar für alle mit der HandyMod") * 0.7f),
                y, 0.7f, Farben.TEXT_GRAU);
        y += 10;
        String hinweis = PixelgramSeite.hinweis();
        if (hinweis != null) {
            Bausteine.absatz(z, hinweis, x, y, b, 0xFFFF9F0A);
        } else if (meldung != null) {
            z.text(meldung, x, y, 0xFFFF9F0A);
        }
        int by = z.y + z.h - 30;
        boolean bereit = hinweis == null && t != null;
        z.rund(x, by, b, 20, 10f, bereit ? Farben.BLAU : 0xFF3A5F7F);
        z.textMitte("§lTeilen", x + b / 2, by + 6, Farben.WEISS);
        if (bereit) {
            z.klickbar(x, by, b, 20, this::teilen);
        }
    }

    private void teilen() {
        if (!Pixelgram.posten(bild, text.text())) {
            meldung = "Das Foto konnte nicht gelesen werden.";
            return;
        }
        nachDemPosten();
    }

    /** Kamera, Editor und Vorschau schließen und den Feed zeigen (wie bei Instagram). */
    static void nachDemPosten() {
        for (int i = 0; i < 6; i++) {
            Seite s = HandyMod.anzeige() == null ? null : HandyMod.anzeige().aktuelle();
            boolean weg = s instanceof NeuerPostSeite || s instanceof SnapEditor || s instanceof FotoSeite || s instanceof GalerieSeite
                    || (s instanceof MessengerSeite && MessengerSeite.postModus());
            if (!weg) {
                break;
            }
            HandyIntegration.zurueck();
        }
        MessengerSeite.postModusBeenden();
        PixelgramSeite.tab = 0;
        Seite s = HandyMod.anzeige() == null ? null : HandyMod.anzeige().aktuelle();
        if (!(s instanceof PixelgramSeite)) {
            HandyIntegration.oeffnen(new PixelgramSeite());
        }
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return text.fokus() && text.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (!text.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            text.fokus(false);
            return true;
        }
        return text.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return text.fokus() && text.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return text.fokus();
    }

    @Override
    public void fokusLoesen() {
        text.fokus(false);
    }
}
