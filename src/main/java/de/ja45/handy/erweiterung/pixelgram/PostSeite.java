package de.ja45.handy.erweiterung.pixelgram;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.messenger.Bitmoji;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.List;
import org.lwjgl.glfw.GLFW;

/** Ein Beitrag mit allen Kommentaren und einem Feld zum Kommentieren. */
public final class PostSeite implements Seite {
    private static final int EINGABE = 24;
    private final String id;
    private final Rollbereich rolle = new Rollbereich();
    private final Eingabe eingabe = new Eingabe(Pixelgram.MAX_TEXT, "Kommentieren …");
    private long geoeffnet;

    public PostSeite(String id) {
        this.id = id;
    }

    /** Ist dieser Beitrag gerade offen (z. B. nach Löschen oder Melden), zurück. */
    static void zurueckWennOffen(String id) {
        Seite s = HandyMod.anzeige() == null ? null : HandyMod.anzeige().aktuelle();
        if (s instanceof PostSeite ps && ps.id.equals(id)) {
            HandyIntegration.zurueck();
        }
    }

    @Override
    public boolean dunkleStatusleiste() {
        return true;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        Bausteine.frame();
        z.rechteck(z.x, z.y, z.b, z.h, Farben.HINTERGRUND);
        int oben = z.y + z.kopf("Beitrag", HandyIntegration::zurueck);
        if (geoeffnet == 0 && Pixelgram.verfuegbar()) {
            geoeffnet = System.currentTimeMillis();
            Pixelgram.kommentareLaden(id); // schickt auch den Beitrag selbst mit
        }
        if (geoeffnet != 0 && Pixelgram.kommentareVeraltet(id)) {
            Pixelgram.kommentareLaden(id);
        }
        Pixelgram.Post p = Pixelgram.post(id);
        String hinweis = PixelgramSeite.hinweis();
        if (p == null || Pixelgram.gemeldet(id)) {
            boolean weg = Pixelgram.gemeldet(id) || (geoeffnet != 0 && System.currentTimeMillis() - geoeffnet > 4000);
            Bausteine.absatz(z, hinweis != null ? hinweis : weg ? "Diesen Beitrag gibt es nicht mehr." : "Lädt …", z.x + 10, oben + 20,
                    z.b - 20, Farben.TEXT_GRAU);
            return;
        }
        int unten = z.y + z.h - EINGABE - 10;
        int y = rolle.beginnen(z, oben, unten);
        y += PostKarte.zeichnen(z, rolle, p, z.x, y, z.b, false);
        z.rechteck(z.x, y, z.b, 1, Farben.LINIE);
        y += 4;
        List<Pixelgram.Kommentar> l = Pixelgram.kommentare(id);
        if (l == null) {
            Bausteine.laden(z, z.x + z.b / 2, y + 10, Farben.TEXT_GRAU);
            y += 24;
        } else if (l.isEmpty()) {
            z.textMitte("Noch keine Kommentare.", z.x + z.b / 2, y + 6, Farben.TEXT_GRAU);
            y += 22;
        } else {
            for (Pixelgram.Kommentar k : l) {
                y = kommentar(z, p, k, y);
            }
        }
        rolle.beenden(z, y + 4);
        // Eingabe unten
        int ey = z.y + z.h - EINGABE - 8;
        z.rechteck(z.x, ey - 2, z.b, 1, Farben.LINIE);
        int eb = z.b - 54;
        eingabe.zeichnen(z, z.x + 6, ey + 2, eb, 18);
        z.klickbar(z.x + 6, ey + 2, eb, 18, () -> eingabe.fokus(true));
        boolean leer = eingabe.text().isBlank();
        z.text("§lPosten", z.x + z.b - 42, ey + 7, leer ? 0xFF3A5F7F : Farben.BLAU);
        if (!leer) {
            z.klickbar(z.x + z.b - 46, ey, 44, 22, this::senden);
        }
        PixelgramSeite.fehlerZeigen(z);
        PostKarte.menueZeichnen(z);
    }

    private int kommentar(Zeichner z, Pixelgram.Post p, Pixelgram.Kommentar k, int y) {
        int x = z.x + 6;
        int tb = z.b - 44;
        var zeilen = z.umbrechen("§l" + k.von() + "§r " + k.text(), tb);
        int h = Math.max(16, zeilen.size() * 10 + 10);
        if (rolle.sichtbar(y, h)) {
            Bitmoji.kopf(z, k.uuid(), k.skin(), x, y + 1, 12, 0);
            rolle.klickbar(z, x, y, 14, 14, () -> HandyIntegration.oeffnen(new ProfilSeite(k.von())));
            for (int i = 0; i < zeilen.size(); i++) {
                z.zeile(zeilen.get(i), x + 17, y + 1 + i * 10, Farben.TEXT);
            }
            Bausteine.textSkaliert(z, Mitteilungen.vor(k.zeit()), x + 17, y + zeilen.size() * 10 + 1, 0.7f, PostKarte.GRAU);
            boolean darf = Pixelgram.eigener(p) || (k.von() != null && k.von().equalsIgnoreCase(de.ja45.handy.erweiterung.messenger.Relay.ich()));
            if (darf) {
                z.text("×", z.x + z.b - 16, y + 1, PostKarte.GRAU);
                rolle.klickbar(z, z.x + z.b - 20, y - 2, 16, 14, () -> Pixelgram.kommentarLoeschen(id, k.id()));
            }
        }
        return y + h + 3;
    }

    private void senden() {
        String t = eingabe.text();
        if (t.isBlank()) {
            return;
        }
        Pixelgram.kommentieren(id, t);
        eingabe.leeren();
        rolle.nachUnten();
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (!eingabe.fokus()) {
            return false;
        }
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            senden();
            return true;
        }
        if (taste == GLFW.GLFW_KEY_ESCAPE) {
            eingabe.fokus(false);
            return true;
        }
        return eingabe.taste(taste, mods);
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return eingabe.fokus() && eingabe.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return eingabe.fokus();
    }

    @Override
    public void fokusLoesen() {
        eingabe.fokus(false);
    }
}
