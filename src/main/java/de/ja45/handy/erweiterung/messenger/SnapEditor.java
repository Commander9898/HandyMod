package de.ja45.handy.erweiterung.messenger;

import de.ja45.handy.erweiterung.integration.HandyIntegration;
import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Nach dem Auslösen (wie bei Snapchat): Sticker, Text, Uhrzeit und Koordinaten aufs Foto setzen. Alles lässt sich
 * antippen, verschieben, größer/kleiner ziehen (Griff unten rechts oder Mausrad) und löschen (× am Element, auf den
 * Mülleimer ziehen oder ↶). Erst beim Senden/Speichern wird alles ins Bild eingerechnet.
 */
public final class SnapEditor implements Seite {
    enum Werkzeug { KEINS, STICKER, INFO }

    private enum Zug { KEINER, VERSCHIEBEN, GROESSE }

    private final Path roh;
    private final String ausChat;
    final List<SnapKamera.Element> elemente = new ArrayList<>();
    private SnapKamera.Element auswahl;
    private SnapKamera.Element bearbeitet;
    private Werkzeug werkzeug = Werkzeug.KEINS;
    private final Eingabe text = new Eingabe(40, "Text …");
    private EmpfaengerWahl wahl;
    private String meldung;
    private long meldungBis;
    private boolean speichert;

    // Ziehen
    private Zug zug = Zug.KEINER;
    private SnapKamera.Element zugElement;
    private int startMx;
    private int startMy;
    private float startX;
    private float startY;
    private float startG;
    private float startAbstand;
    private boolean bewegt;
    private boolean warAusgewaehlt;
    private boolean ueberMuell;

    // Bildbereich vom letzten Bild
    private int px;
    private int py;
    private int pw = 1;
    private int ph = 1;
    private int muellX;
    private int muellY;

    public SnapEditor(Path roh, String ausChat) {
        this.roh = roh;
        this.ausChat = ausChat;
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        Bilder.Textur t = Bilder.foto(roh);
        if (t != null) {
            float s = Math.min(z.b / (float) t.breite(), z.h / (float) t.hoehe());
            pw = Math.round(t.breite() * s);
            ph = Math.round(t.hoehe() * s);
            px = z.x + (z.b - pw) / 2;
            py = z.y + (z.h - ph) / 2;
            Bilder.zeichnen(z, t, px, py, pw, ph, false);
        } else {
            px = z.x;
            py = z.y;
            pw = z.b;
            ph = z.h;
        }
        muellX = z.x + z.b / 2;
        muellY = py + ph - 52;
        ziehenVerfolgen(z);

        // Tippen ins leere Bild: Auswahl aufheben, Text fertig, Felder zu
        z.klickbar(px, py, pw, ph, this::leerGetippt);

        // Elemente (die oberen zuletzt, damit sie beim Tippen gewinnen)
        for (SnapKamera.Element e : elemente) {
            if (e == bearbeitet) {
                continue;
            }
            SnapKamera.zeichneElement(z, e, px, py, pw, ph);
            float[] r = rahmen(e);
            z.klickbar(Math.round(r[0]), Math.round(r[1]), Math.max(8, Math.round(r[2])), Math.max(8, Math.round(r[3])),
                    () -> greifen(e, z.mausX, z.mausY, Zug.VERSCHIEBEN));
        }
        if (bearbeitet != null) {
            int ty = Math.round(py + bearbeitet.y * ph) - 9;
            text.zeichnen(z, z.x + 6, ty, z.b - 34, 18);
            bearbeitet.inhalt = text.text();
        }
        // Auswahlrahmen mit Griffen
        if (auswahl != null && auswahl != bearbeitet && elemente.contains(auswahl) && zug != Zug.VERSCHIEBEN) {
            float[] r = rahmen(auswahl);
            rahmenZeichnen(z, r);
            float lx = r[0];
            float ly = r[1];
            z.kreis(lx, ly, 6f, 0xF0FFFFFF);
            z.textMitte("×", Math.round(lx), Math.round(ly) - 4, 0xFF000000);
            SnapKamera.Element sel = auswahl;
            z.klickbar(Math.round(lx - 7), Math.round(ly - 7), 14, 14, () -> entfernen(sel));
            float rx = r[0] + r[2];
            float ry = r[1] + r[3];
            z.kreis(rx, ry, 6f, 0xF0FFFFFF);
            z.textMitte("⤡", Math.round(rx), Math.round(ry) - 4, 0xFF000000);
            z.klickbar(Math.round(rx - 7), Math.round(ry - 7), 14, 14, () -> greifen(sel, z.mausX, z.mausY, Zug.GROESSE));
        }
        // Mülleimer beim Verschieben
        if (zug == Zug.VERSCHIEBEN && bewegt) {
            z.kreis(muellX, muellY, ueberMuell ? 15f : 12f, ueberMuell ? 0xF0FF3B30 : 0xA0000000);
            muelleimer(z, muellX, muellY, Farben.WEISS);
            if (wahl == null) {
                return; // beim Ziehen keine Knöpfe
            }
        }
        if (wahl != null) {
            wahl.zeichnen(z, () -> wahl = null, this::senden, this::alsPost);
            return;
        }
        // Schließen
        z.kreis(z.x + 14, z.y + 22, 8f, 0x90000000);
        z.textMitte("×", z.x + 14, z.y + 18, Farben.WEISS);
        z.klickbar(z.x + 4, z.y + 12, 20, 20, this::verwerfen);
        // Werkzeuge rechts
        int wx = z.x + z.b - 22;
        int wy = z.y + 18;
        knopf(z, wx, wy, "T", bearbeitet != null, this::neuerText);
        wy += 22;
        knopf(z, wx, wy, "☺", werkzeug == Werkzeug.STICKER, () -> umschalten(Werkzeug.STICKER));
        wy += 22;
        knopf(z, wx, wy, "⌚", werkzeug == Werkzeug.INFO, () -> umschalten(Werkzeug.INFO));
        wy += 22;
        if (!elemente.isEmpty()) {
            knopf(z, wx, wy, "↶", false, () -> entfernen(auswahl != null && elemente.contains(auswahl) ? auswahl : elemente.get(elemente.size() - 1)));
        }
        switch (werkzeug) {
            case STICKER -> stickerAuswahl(z);
            case INFO -> infoAuswahl(z);
            default -> {
            }
        }
        // Meldung
        if (meldung != null && System.currentTimeMillis() < meldungBis) {
            int mb = z.font.width(meldung) + 14;
            z.rund(z.x + (z.b - mb) / 2f, z.y + z.h - 52, mb, 13, 6.5f, 0xD0000000);
            z.textMitte(meldung, z.x + z.b / 2, z.y + z.h - 49, MessengerSeite.GELB);
        }
        // unten: Speichern | Senden an
        int y = z.y + z.h - 30;
        int x = z.x + 8;
        int b = z.b - 16;
        int lb = 52;
        z.rund(x, y, lb, 20, 10f, 0xC0303034);
        if (speichert) {
            SnapVersand.kreisel(z, x + lb / 2f, y + 10, 4f, Farben.WEISS);
        } else {
            z.textKleinMitte("Speichern", x + lb / 2, y + 7, 0.8f, Farben.WEISS);
            z.klickbar(x, y, lb, 20, this::speichern);
        }
        int rx = x + lb + 6;
        z.rund(rx, y, x + b - rx, 20, 10f, MessengerSeite.BLAU);
        if (MessengerSeite.POST_MODUS.equals(ausChat)) {
            // aus Pixelgram: gleich weiter zum Bildtext
            if (speichert) {
                SnapVersand.kreisel(z, rx + (x + b - rx) / 2f, y + 10, 4f, Farben.WEISS);
            } else {
                z.textMitte("Weiter ➤", rx + (x + b - rx) / 2, y + 6, Farben.WEISS);
                z.klickbar(rx, y, x + b - rx, 20, this::alsPost);
            }
            return;
        }
        z.textMitte("Senden an ➤", rx + (x + b - rx) / 2, y + 6, Farben.WEISS);
        z.klickbar(rx, y, x + b - rx, 20, () -> {
            textFertig();
            werkzeug = Werkzeug.KEINS;
            wahl = new EmpfaengerWahl(ausChat);
        });
    }

    /** Foto fertigstellen (Sticker, Text … einrechnen) und weiter zur „Neuer Beitrag“-Seite von Pixelgram. */
    private void alsPost() {
        if (speichert) {
            return;
        }
        textFertig();
        werkzeug = Werkzeug.KEINS;
        wahl = null;
        speichert = true;
        SnapKamera.fertigstellen(roh, new ArrayList<>(elemente), p -> {
            speichert = false;
            if (p == null) {
                meldung = "Foto konnte nicht erstellt werden";
                meldungBis = System.currentTimeMillis() + 2000;
                return;
            }
            rohLoeschen(roh);
            HandyIntegration.oeffnen(new de.ja45.handy.erweiterung.pixelgram.NeuerPostSeite(p));
        });
    }

    // ------------------------------------------------------------------ Elemente

    /** {links, oben, breite, höhe} auf dem Bildschirm. */
    private float[] rahmen(SnapKamera.Element e) {
        var font = Minecraft.getInstance().font;
        float[] m = SnapKamera.masse(e, ph, font::width);
        float cx = px + e.x * pw;
        float cy = py + e.y * ph;
        return new float[] {cx - m[0] / 2 - 2, cy - m[1] / 2 - 2, m[0] + 4, m[1] + 4};
    }

    private static void rahmenZeichnen(Zeichner z, float[] r) {
        int x0 = Math.round(r[0]);
        int y0 = Math.round(r[1]);
        int w = Math.round(r[2]);
        int h = Math.round(r[3]);
        for (int i = 0; i < w; i += 4) {
            z.rechteck(x0 + i, y0, Math.min(2, w - i), 1, 0xE0FFFFFF);
            z.rechteck(x0 + i, y0 + h - 1, Math.min(2, w - i), 1, 0xE0FFFFFF);
        }
        for (int i = 0; i < h; i += 4) {
            z.rechteck(x0, y0 + i, 1, Math.min(2, h - i), 0xE0FFFFFF);
            z.rechteck(x0 + w - 1, y0 + i, 1, Math.min(2, h - i), 0xE0FFFFFF);
        }
    }

    private static void muelleimer(Zeichner z, int cx, int cy, int f) {
        z.rechteck(cx - 5, cy - 5, 10, 1, f);
        z.rechteck(cx - 2, cy - 7, 4, 2, f);
        z.rechteck(cx - 4, cy - 3, 8, 9, f);
        z.rechteck(cx - 2, cy - 1, 1, 6, 0xFF000000);
        z.rechteck(cx + 1, cy - 1, 1, 6, 0xFF000000);
    }

    private void greifen(SnapKamera.Element e, int mx, int my, Zug art) {
        if (wahl != null) {
            return;
        }
        textFertig();
        werkzeug = Werkzeug.KEINS;
        warAusgewaehlt = auswahl == e;
        auswahl = e;
        zug = art;
        zugElement = e;
        startMx = mx;
        startMy = my;
        startX = e.x;
        startY = e.y;
        startG = e.groesse;
        float cx = px + e.x * pw;
        float cy = py + e.y * ph;
        startAbstand = Math.max(4f, (float) Math.hypot(mx - cx, my - cy));
        bewegt = false;
        ueberMuell = false;
        // nach oben holen
        elemente.remove(e);
        elemente.add(e);
    }

    /** Folgt der gedrückten Maustaste (Verschieben/Größe) und wertet das Loslassen aus. */
    private void ziehenVerfolgen(Zeichner z) {
        if (zug == Zug.KEINER) {
            return;
        }
        boolean unten = de.ja45.handy.erweiterung.ui.MausTaste.links();
        SnapKamera.Element e = zugElement;
        if (unten && z.mausX >= 0 && e != null) {
            int dx = z.mausX - startMx;
            int dy = z.mausY - startMy;
            if (Math.abs(dx) + Math.abs(dy) > 2) {
                bewegt = true;
            }
            if (zug == Zug.VERSCHIEBEN) {
                e.x = klemmen(startX + dx / (float) pw, 0f, 1f);
                e.y = klemmen(startY + dy / (float) ph, 0f, 1f);
                ueberMuell = bewegt && Math.hypot(z.mausX - muellX, z.mausY - muellY) < 18;
            } else {
                float cx = px + e.x * pw;
                float cy = py + e.y * ph;
                float d = (float) Math.hypot(z.mausX - cx, z.mausY - cy);
                e.groesse = klemmen(startG * d / startAbstand, SnapKamera.MIN_GROESSE, SnapKamera.MAX_GROESSE);
            }
            return;
        }
        // losgelassen
        if (zug == Zug.VERSCHIEBEN && e != null) {
            if (ueberMuell) {
                entfernen(e);
            } else if (!bewegt && warAusgewaehlt && e.art == SnapKamera.Art.TEXT) {
                textBearbeiten(e);
            }
        }
        zug = Zug.KEINER;
        zugElement = null;
        ueberMuell = false;
        bewegt = false;
    }

    /** Zu breite Texte beim Einfügen so verkleinern, dass sie aufs Bild passen. */
    private void einpassen(SnapKamera.Element e) {
        if (e.art == SnapKamera.Art.STICKER || e.inhalt == null || e.inhalt.isEmpty()) {
            return;
        }
        float[] m = SnapKamera.masse(e, ph, Minecraft.getInstance().font::width);
        float max = pw * 0.92f;
        if (m[0] > max) {
            e.groesse = klemmen(e.groesse * max / m[0], SnapKamera.MIN_GROESSE, SnapKamera.MAX_GROESSE);
        }
    }

    private static float klemmen(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private void leerGetippt() {
        textFertig();
        werkzeug = Werkzeug.KEINS;
        auswahl = null;
    }

    private void umschalten(Werkzeug w) {
        textFertig();
        werkzeug = werkzeug == w ? Werkzeug.KEINS : w;
    }

    private void hinzufuegen(SnapKamera.Element e) {
        textFertig();
        einpassen(e);
        elemente.add(e);
        auswahl = e;
        werkzeug = Werkzeug.KEINS;
    }

    private void entfernen(SnapKamera.Element e) {
        if (e == null) {
            return;
        }
        if (e == bearbeitet) {
            bearbeitet = null;
            text.fokus(false);
        }
        elemente.remove(e);
        if (auswahl == e) {
            auswahl = null;
        }
    }

    private void neuerText() {
        if (bearbeitet != null) {
            textFertig();
            return;
        }
        werkzeug = Werkzeug.KEINS;
        SnapKamera.Element e = new SnapKamera.Element(SnapKamera.Art.TEXT, "", 0.5f, 0.68f);
        elemente.add(e);
        textBearbeiten(e);
    }

    private void textBearbeiten(SnapKamera.Element e) {
        bearbeitet = e;
        auswahl = e;
        text.setzen(e.inhalt);
        text.fokus(true);
    }

    private void textFertig() {
        if (bearbeitet == null) {
            return;
        }
        bearbeitet.inhalt = text.text().strip();
        einpassen(bearbeitet);
        if (bearbeitet.inhalt.isEmpty()) {
            elemente.remove(bearbeitet);
            if (auswahl == bearbeitet) {
                auswahl = null;
            }
        }
        bearbeitet = null;
        text.fokus(false);
    }

    // ------------------------------------------------------------------ Auswahlfelder

    private void stickerAuswahl(Zeichner z) {
        int n = SnapKamera.STICKER.length;
        int g = 22;
        int pb = Math.min(z.b - 40, n * (g + 4) + 6);
        int spalten = Math.max(1, (pb - 6) / (g + 4));
        int zeilen = (n + spalten - 1) / spalten;
        int x0 = z.x + 8;
        int y0 = z.y + 40;
        z.rund(x0, y0, pb, zeilen * (g + 4) + 6, 8f, 0xD0101012);
        for (int i = 0; i < n; i++) {
            int sx = x0 + 5 + (i % spalten) * (g + 4);
            int sy = y0 + 5 + (i / spalten) * (g + 4);
            String st = SnapKamera.STICKER[i];
            Bilder.Pixel p = Bilder.sprite(st);
            int w = Math.round(g * Math.min(1f, p.breite() / (float) p.hoehe()));
            int h = Math.round(g * Math.min(1f, p.hoehe() / (float) p.breite()));
            z.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Bilder.spriteId(st), sx + (g - w) / 2, sy + (g - h) / 2,
                    0f, 0f, w, h, p.breite(), p.hoehe(), p.breite(), p.hoehe());
            z.klickbar(sx, sy, g, g, () -> hinzufuegen(new SnapKamera.Element(SnapKamera.Art.STICKER, st, 0.5f, 0.45f)));
        }
    }

    private void infoAuswahl(Zeichner z) {
        int x0 = z.x + 8;
        int y0 = z.y + 40;
        int pb = z.b - 42;
        z.rund(x0, y0, pb, 42, 8f, 0xD0101012);
        String uhr = SnapKamera.uhrzeitText();
        z.text("Uhrzeit", x0 + 8, y0 + 8, Farben.WEISS);
        z.textRechts(uhr, x0 + pb - 8, y0 + 8, 0xFF8E8E93);
        z.klickbar(x0, y0, pb, 20, () -> hinzufuegen(new SnapKamera.Element(SnapKamera.Art.UHR, uhr, 0.25f, 0.12f)));
        String koord = SnapKamera.koordinatenText();
        z.text("Koordinaten", x0 + 8, y0 + 27, Farben.WEISS);
        z.klickbar(x0, y0 + 20, pb, 20, () -> {
            if (!koord.isEmpty()) {
                hinzufuegen(new SnapKamera.Element(SnapKamera.Art.KOORD, koord, 0.5f, 0.22f));
            }
        });
    }

    private static void knopf(Zeichner z, int x, int y, String zeichen, boolean an, Runnable aktion) {
        z.kreis(x + 9, y + 9, 9f, an ? 0xF0FFFFFF : 0x80000000);
        z.textMitte(zeichen, x + 9, y + 5, an ? 0xFF000000 : Farben.WEISS);
        z.klickbar(x - 1, y - 1, 20, 20, aktion);
    }

    // ------------------------------------------------------------------ Speichern, Senden, Verwerfen

    private void speichern() {
        textFertig();
        speichert = true;
        SnapKamera.fertigstellen(roh, elemente, p -> {
            speichert = false;
            meldung = p == null ? "Speichern fehlgeschlagen" : "In der Galerie gespeichert";
            meldungBis = System.currentTimeMillis() + 2000;
        });
    }

    private void senden(Set<String> an, boolean story) {
        textFertig();
        SnapVersand.senden(roh, new ArrayList<>(elemente), an, story);
        wahl = null;
        rohLoeschen(roh);
        SnapVersand.wegnavigieren(ausChat, an, story);
    }

    private void verwerfen() {
        textFertig();
        Bilder.vergessen(roh);
        rohLoeschen(roh);
        HandyIntegration.zurueck();
    }

    /** Rohbild nach dem Verlassen wegräumen (das fertige Bild liegt dann in der Galerie). */
    static void rohLoeschen(Path p) {
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                Thread.sleep(5000);
                Files.deleteIfExists(p);
                Minecraft.getInstance().execute(() -> Bilder.vergessen(p));
            } catch (Exception ignored) {
                // egal
            }
        });
    }

    // ------------------------------------------------------------------ Eingaben

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        if (wahl != null) {
            return wahl.rad(delta);
        }
        if (auswahl != null && elemente.contains(auswahl) && wahl == null) {
            auswahl.groesse = klemmen((float) (auswahl.groesse * Math.pow(1.12, delta)), SnapKamera.MIN_GROESSE, SnapKamera.MAX_GROESSE);
            return true;
        }
        return false;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (bearbeitet != null && text.fokus()) {
            if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
                textFertig();
                return true;
            }
            return text.taste(taste, mods);
        }
        if (auswahl != null && (taste == GLFW.GLFW_KEY_DELETE || taste == GLFW.GLFW_KEY_BACKSPACE)) {
            entfernen(auswahl);
            return true;
        }
        return false;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        return bearbeitet != null && text.fokus() && text.zeichen(zeichen);
    }

    @Override
    public boolean textAktiv() {
        return bearbeitet != null && text.fokus();
    }

    @Override
    public void fokusLoesen() {
        textFertig();
    }

    // ------------------------------------------------------------------ Für Tests

    public Path roh() {
        return roh;
    }

    public List<SnapKamera.Element> testElemente() {
        return elemente;
    }

    public SnapKamera.Element testAuswahl() {
        return auswahl;
    }

    public void testHinzufuegen(SnapKamera.Element e) {
        hinzufuegen(e);
    }

    public boolean testSendenOffen() {
        return wahl != null;
    }

    public void testSenden(String an, boolean alsStory) {
        senden(an == null ? Set.of() : Set.of(an), alsStory);
    }

    /** Bildbereich auf dem Bildschirm {x, y, b, h} in Handy-Einheiten. */
    public int[] testBild() {
        return new int[] {px, py, pw, ph};
    }

    /** Rahmen eines Elements {links, oben, breite, höhe} in Handy-Einheiten. */
    public float[] testRahmen(SnapKamera.Element e) {
        return rahmen(e);
    }

    /** Mülleimer-Mitte in Handy-Einheiten. */
    public int[] testMuell() {
        return new int[] {muellX, muellY};
    }

    /** Für Tests: führt dieses Foto direkt zu „Neuer Beitrag“ (Pixelgram) statt zu „Senden an“? */
    public boolean testFuerPost() {
        return MessengerSeite.POST_MODUS.equals(ausChat);
    }

    /** Für Tests. */
    public Path testRoh() {
        return roh;
    }
}
