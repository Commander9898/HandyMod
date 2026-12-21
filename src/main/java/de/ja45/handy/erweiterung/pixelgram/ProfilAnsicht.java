package de.ja45.handy.erweiterung.pixelgram;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Bilder;
import de.ja45.handy.erweiterung.messenger.Bitmoji;
import de.ja45.handy.erweiterung.messenger.Relay;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.erweiterung.ui.Textfeld;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Path;
import org.lwjgl.glfw.GLFW;

/** Profil wie bei Instagram: Bitmoji, Zahlen, Beschreibung (das eigene bearbeitbar) und Raster der Beiträge. */
final class ProfilAnsicht {
    private final String fester;
    private final Rollbereich rolle = new Rollbereich();
    private final Textfeld feld = new Textfeld(Pixelgram.MAX_BESCHREIBUNG, "Erzähl etwas über dich …");
    private boolean bearbeiten;
    private String angefragt;

    /** {@code name} null = das eigene Profil. */
    ProfilAnsicht(String name) {
        this.fester = name;
    }

    String name() {
        return fester != null ? fester : Relay.ich();
    }

    boolean eigenes() {
        String n = name();
        return n != null && n.equalsIgnoreCase(Relay.ich());
    }

    /** Beim (erneuten) Öffnen frisch vom Relay holen. */
    void neuLaden() {
        angefragt = null;
    }

    void zeichnen(Zeichner z, int oben, int unten) {
        String name = name();
        if (name == null) {
            z.textMitte("Nicht angemeldet.", z.x + z.b / 2, oben + 20, Farben.TEXT_GRAU);
            return;
        }
        if (!name.equalsIgnoreCase(angefragt) && Pixelgram.verfuegbar()) {
            angefragt = name;
            Pixelgram.profilLaden(name);
        }
        Pixelgram.Profil pr = Pixelgram.profil(name);
        int x = z.x + 6;
        int b = z.b - 12;
        int y = rolle.beginnen(z, oben, unten);
        // Kopf: Bitmoji links, Zahlen rechts
        Bitmoji.kopf(z, pr == null ? null : pr.uuid(), pr == null ? (eigenes() ? Relay.ichSkin() : null) : pr.skin(), x + 2, y + 2, 30, 0);
        int sx = x + 40;
        int sb = (b - 40) / 2;
        zahl(z, sx, y + 6, sb, pr == null ? "–" : String.valueOf(pr.posts().size()), pr != null && pr.posts().size() == 1 ? "Beitrag" : "Beiträge");
        zahl(z, sx + sb, y + 6, sb, pr == null ? "–" : String.valueOf(pr.likes()), pr != null && pr.likes() == 1 ? "Like" : "Likes");
        y += 36;
        z.text("§l" + name, x + 2, y, Farben.TEXT);
        y += 11;
        if (bearbeiten) {
            feld.zeichnen(z, x, y, b, 44);
            rolle.klickbar(z, x, y, b, 44, () -> feld.fokus(true));
            y += 46;
            Bausteine.textSkaliert(z, feld.text().length() + "/" + Pixelgram.MAX_BESCHREIBUNG, x + 2, y + 1, 0.7f, Farben.TEXT_GRAU);
            int kb = (b - 4) / 2;
            y += 9;
            z.rund(x, y, kb, 16, 8f, Farben.FLAECHE);
            z.textMitte("Abbrechen", x + kb / 2, y + 4, Farben.TEXT);
            rolle.klickbar(z, x, y, kb, 16, () -> bearbeiten = false);
            z.rund(x + kb + 4, y, kb, 16, 8f, Farben.BLAU);
            z.textMitte("Speichern", x + kb + 4 + kb / 2, y + 4, Farben.WEISS);
            rolle.klickbar(z, x + kb + 4, y, kb, 16, this::speichern);
            y += 22;
        } else {
            String text = pr == null ? (Pixelgram.verfuegbar() ? "Lädt …" : "") : pr.beschreibung();
            if (text.isEmpty() && eigenes() && pr != null) {
                y = Bausteine.absatz(z, "Noch keine Beschreibung.", x + 2, y, b - 4, Farben.TEXT_GRAU);
            } else if (!text.isEmpty()) {
                y = Bausteine.absatz(z, text, x + 2, y, b - 4, Farben.TEXT);
            }
            y += 3;
            if (eigenes() && pr != null) {
                z.rund(x, y, b, 16, 8f, Farben.FLAECHE);
                z.textMitte("Profil bearbeiten", x + b / 2, y + 4, Farben.TEXT);
                rolle.klickbar(z, x, y, b, 16, () -> {
                    feld.setzen(pr.beschreibung());
                    feld.fokus(true);
                    bearbeiten = true;
                });
                y += 21;
            }
        }
        // Raster der Beiträge
        z.rechteck(z.x, y, z.b, 1, Farben.LINIE);
        y += 2;
        if (pr != null && pr.posts().isEmpty()) {
            z.textMitte(eigenes() ? "Noch keine Beiträge – tippe auf ＋" : "Noch keine Beiträge", z.x + z.b / 2, y + 14, Farben.TEXT_GRAU);
            y += 34;
        } else if (pr != null) {
            int c = (z.b - 2) / 3;
            for (int i = 0; i < pr.posts().size(); i++) {
                String id = pr.posts().get(i);
                int cx = z.x + (i % 3) * (c + 1);
                int cy = y + (i / 3) * (c + 1);
                if (rolle.sichtbar(cy, c)) {
                    Path p = Pixelgram.bild(id);
                    Bilder.Textur t = p == null ? null : Bilder.foto(p);
                    if (t != null) {
                        Bilder.zeichnen(z, t, cx, cy, c, c, true);
                    } else {
                        z.rechteck(cx, cy, c, c, Farben.FLAECHE);
                    }
                    Pixelgram.Post post = Pixelgram.post(id);
                    if (post != null && post.versteckt()) {
                        z.rechteck(cx, cy, c, c, 0xA0000000);
                        z.textMitte("⚠", cx + c / 2, cy + c / 2 - 4, Farben.WEISS);
                    }
                    rolle.klickbar(z, cx, cy, c, c, () -> HandyIntegration.oeffnen(new PostSeite(id)));
                }
            }
            y += ((pr.posts().size() + 2) / 3) * (c + 1) + 4;
        }
        rolle.beenden(z, y);
    }

    private static void zahl(Zeichner z, int x, int y, int b, String wert, String text) {
        z.textMitte("§l" + wert, x + b / 2, y, Farben.TEXT);
        Bausteine.textSkaliert(z, text, x + b / 2 - Math.round(z.font.width(text) * 0.75f / 2), y + 11, 0.75f, Farben.TEXT_GRAU);
    }

    private void speichern() {
        Pixelgram.beschreibungSetzen(feld.text());
        feld.fokus(false);
        bearbeiten = false;
    }

    boolean rad(double delta) {
        return bearbeiten && feld.fokus() && feld.rad(delta) || rolle.rad(delta);
    }

    boolean taste(int taste, int mods) {
        if (!bearbeiten || !feld.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            feld.fokus(false);
            return true;
        }
        return feld.taste(taste, mods);
    }

    boolean zeichen(String zeichen) {
        return bearbeiten && feld.fokus() && feld.zeichen(zeichen);
    }

    boolean textAktiv() {
        return bearbeiten && feld.fokus();
    }

    void fokusLoesen() {
        feld.fokus(false);
    }
}
