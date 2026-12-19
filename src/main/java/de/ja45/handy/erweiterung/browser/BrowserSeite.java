package de.ja45.handy.erweiterung.browser;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import de.ja45.handy.erweiterung.musik.Symbole;
import de.ja45.handy.erweiterung.ui.KlickOrt;
import de.ja45.handy.mod.ui.Eingabe;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
import org.lwjgl.glfw.GLFW;

/**
 * Browser-App im Safari-Stil: oben die Webseite, unten Adressleiste und Knöpfe.
 * <p>
 * Tippen auf die Seite klickt in Chromium, Ziehen scrollt (wie auf einem Handy), das Mausrad scrollt auch.
 * Nach dem Antippen der Seite gehen Tastatureingaben an die Webseite; Esc gibt die Tastatur wieder frei.
 */
public final class BrowserSeite implements Seite {
    private static final int OBEN = 16;
    private static final int UNTEN = 44;
    /** Breite der Webseite in CSS-Pixeln: Handy- oder Desktop-Ansicht. */
    private static final int BREITE_HANDY = 390;
    private static final int BREITE_DESKTOP = 1024;

    public static final List<Browser.Lesezeichen> FAVORITEN = List.of(
            new Browser.Lesezeichen("DuckDuckGo", "https://duckduckgo.com/"),
            new Browser.Lesezeichen("YouTube", "https://m.youtube.com/"),
            new Browser.Lesezeichen("TikTok", "https://www.tiktok.com/"),
            new Browser.Lesezeichen("Wikipedia", "https://de.m.wikipedia.org/"),
            new Browser.Lesezeichen("Minecraft Wiki", "https://de.minecraft.wiki/"),
            new Browser.Lesezeichen("Twitch", "https://m.twitch.tv/"));

    private final Eingabe adressleiste = new Eingabe(300, "Suchen oder Adresse");
    private boolean seitenFokus;
    // Ziehen/Tippen auf der Webseite
    private boolean druck;
    private boolean gezogen;
    private float druckX;
    private float druckY;
    private float letztesY;
    private float scrollRest;
    private boolean warUnten;
    // Abbildung Handy-Koordinaten → Browser-Pixel (vom letzten Bild)
    private int bx;
    private int by;
    private int bb;
    private int bh;
    private int pixelB = 1;
    private int pixelH = 1;
    private int hoverX = -1;
    private int hoverY = -1;

    public BrowserSeite() {
    }

    public BrowserSeite(String url) {
        Browser.oeffnen(url);
    }

    @Override
    public boolean dunkleStatusleiste() {
        return false;
    }

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        bx = z.x;
        by = z.y + OBEN;
        bb = z.b;
        bh = z.h - OBEN - UNTEN;

        String stand = Browser.stand();
        if (Browser.aufStartseite()) {
            startseite(z);
        } else if (stand != null) {
            einrichten(z, stand);
        } else {
            webseite(z);
        }
        leiste(z);
    }

    // ------------------------------------------------------------------ Webseite

    private void webseite(Zeichner z) {
        int cssB = Browser.daten().desktop ? BREITE_DESKTOP : BREITE_HANDY;
        pixelB = cssB;
        pixelH = Math.max(1, Math.round(cssB * bh / (float) bb));
        Object tab = Browser.holen(pixelB, pixelH);
        if (!(tab instanceof Browser.Tab t)) {
            z.textMitte("Seite wird geöffnet …", bx + bb / 2, by + bh / 2 - 4, Farben.TEXT_GRAU);
            return;
        }
        var view = t.browser.getTextureView();
        if (view != null) {
            z.g.guiRenderState.submitBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED,
                    TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                    new Matrix3x2f(z.g.pose()), bx, by, bx + bb, by + bh, 0f, 1f, 0f, 1f, 0xFFFFFFFF, z.g.scissorStack.peek()));
        } else {
            z.rechteck(bx, by, bb, bh, 0xFFFFFFFF);
        }
        if (Browser.Mcef.laedt(t)) {
            long p = (System.currentTimeMillis() / 8) % (bb * 2L);
            z.rechteck(bx, by, bb, 1, 0x40FFFFFF);
            z.rechteck(bx + (int) Math.min(bb, p) - 30, by, 30, 2, 0xFF0A84FF);
        }
        videoHinweis(z);
        // Tippen startet einen Druck; ob es ein Klick oder Ziehen wird, entscheidet sich beim Loslassen
        z.klickbar(bx, by, bb, bh, () -> {
            druck = true;
            gezogen = false;
            druckX = KlickOrt.x();
            druckY = KlickOrt.y();
            letztesY = druckY;
            scrollRest = 0;
            adressleiste.fokus(false);
            seitenFokus = true;
            t.browser.setFocus(true);
        });
        maus(z, t);
    }

    /** Kleiner Hinweis oben, solange ein H.264-Video umgewandelt wird oder ffmpeg geladen wird. */
    private void videoHinweis(Zeichner z) {
        String text = null;
        int farbe = 0xE0000000;
        switch (Ffmpeg.stand()) {
            case LAEDT -> {
                float p = Ffmpeg.prozent();
                text = "Lade Video-Umwandler" + (p >= 0 ? " " + Math.round(p) + " %" : " …");
            }
            case FEHLT -> {
                if (VideoUmwandler.laufend() > 0 || !Ffmpeg.meldung().isEmpty()) {
                    text = "Videos: " + Ffmpeg.meldung();
                    farbe = 0xE0402020;
                }
            }
            default -> {
                if (VideoUmwandler.laufend() > 0) {
                    text = "Video wird umgewandelt …";
                }
            }
        }
        if (text == null) {
            return;
        }
        String t = z.gekuerzt(text, bb - 20);
        int w = z.font.width(t) + 12;
        z.g.nextStratum();
        z.rund(bx + (bb - w) / 2f, by + 4, w, 13, 6.5f, farbe);
        z.textMitte(t, bx + bb / 2, by + 7, Farben.WEISS);
    }

    /** Ziehen, Loslassen und Mausbewegung über die echte Maustaste abfragen (wie beim Wischen im Messenger). */
    private void maus(Zeichner z, Browser.Tab t) {
        long fenster = Minecraft.getInstance().getWindow().handle();
        boolean unten = GLFW.glfwGetMouseButton(fenster, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean mausGueltig = z.mausX >= 0 && z.mausY >= 0;
        if (druck && unten && mausGueltig) {
            float dy = z.mausY - letztesY;
            if (!gezogen && (Math.abs(z.mausY - druckY) > 4 || Math.abs(z.mausX - druckX) > 4)) {
                gezogen = true;
            }
            if (gezogen) {
                // Inhalt folgt dem Finger: nach oben ziehen = nach unten scrollen
                scrollRest += dy * pixelH / (float) bh;
                letztesY = z.mausY;
                while (Math.abs(scrollRest) >= 45) {
                    float s = Math.signum(scrollRest);
                    t.browser.onMouseScrolled(px(druckX), py(druckY), s);
                    scrollRest -= s * 45;
                }
            }
        }
        if (druck && !unten) {
            if (!gezogen) {
                klick(t, px(druckX), py(druckY));
            }
            druck = false;
        }
        warUnten = unten;
        if (mausGueltig && z.ueber(bx, by, bb, bh)) {
            int mx = px(z.mausX);
            int my = py(z.mausY);
            if (mx != hoverX || my != hoverY) {
                hoverX = mx;
                hoverY = my;
                if (!druck) {
                    t.browser.onMouseMoved(mx, my);
                }
            }
        }
    }

    private static void klick(Browser.Tab t, int x, int y) {
        t.browser.onMouseMoved(x, y);
        var info = new net.minecraft.client.input.MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0);
        var ereignis = new net.minecraft.client.input.MouseButtonEvent(x, y, info);
        t.browser.onMouseClicked(ereignis, false);
        t.browser.onMouseReleased(ereignis);
    }

    private int px(float hx) {
        return Math.round((hx - bx) * pixelB / (float) Math.max(1, bb));
    }

    private int py(float hy) {
        return Math.round((hy - by) * pixelH / (float) Math.max(1, bh));
    }

    // ------------------------------------------------------------------ Startseite und Einrichtung

    private void startseite(Zeichner z) {
        z.rechteck(bx, by, bb, bh, 0xFF1C1C1E);
        int x = bx + 8;
        int y = by + 8;
        z.text("Favoriten", x, y, Farben.WEISS);
        y += 14;
        List<Browser.Lesezeichen> alle = new ArrayList<>(FAVORITEN);
        alle.addAll(Browser.daten().lesezeichen);
        int spalten = 3;
        int kb = (bb - 16 - (spalten - 1) * 6) / spalten;
        int i = 0;
        for (Browser.Lesezeichen l : alle) {
            int kx = x + (i % spalten) * (kb + 6);
            int ky = y + (i / spalten) * 34;
            if (ky + 30 > by + bh - 60) {
                break;
            }
            boolean ueber = z.ueber(kx, ky, kb, 30);
            z.rund(kx + kb / 2f - 10, ky, 20, 20, 5f, farbe(l.titel()) | (ueber ? 0 : 0));
            String bst = l.titel().isEmpty() ? "?" : l.titel().substring(0, 1).toUpperCase(java.util.Locale.ROOT);
            z.textMitte(bst, kx + kb / 2, ky + 6, Farben.WEISS);
            z.textKleinMitte(z.gekuerzt(l.titel(), (int) (kb / 0.7f)), kx + kb / 2, ky + 23, 0.7f, ueber ? Farben.WEISS : 0xFFC7C7CC);
            String url = l.url();
            z.klickbar(kx, ky, kb, 30, () -> Browser.oeffnen(url));
            i++;
        }
        y += ((Math.min(i, alle.size()) + spalten - 1) / spalten) * 34 + 4;
        if (!Browser.daten().verlauf.isEmpty() && y < by + bh - 30) {
            z.text("Zuletzt besucht", x, y, Farben.WEISS);
            z.link("Löschen", bx + bb - 8 - z.font.width("Löschen"), y, 0xFF0A84FF, Browser::verlaufLoeschen);
            y += 13;
            for (Browser.Lesezeichen l : Browser.daten().verlauf) {
                if (y + 12 > by + bh - 4) {
                    break;
                }
                z.text(z.gekuerzt(l.titel(), bb - 16), x, y, 0xFFC7C7CC);
                String url = l.url();
                z.klickbar(x - 2, y - 2, bb - 12, 12, () -> Browser.oeffnen(url));
                y += 12;
            }
        }
        if (!Browser.verfuegbar()) {
            z.textMitte("Browser-Teil (MCEF) fehlt", bx + bb / 2, by + bh - 14, 0xFFFF453A);
        }
    }

    private static int farbe(String s) {
        int[] f = {0xFF0A84FF, 0xFFFF375F, 0xFF30D158, 0xFFFF9F0A, 0xFFBF5AF2, 0xFF64D2FF, 0xFFFFD60A};
        return f[Math.floorMod(s.hashCode(), f.length)];
    }

    private void einrichten(Zeichner z, String stand) {
        z.rechteck(bx, by, bb, bh, 0xFF1C1C1E);
        int y = by + bh / 2 - 30;
        boolean fehler = Browser.fehlgeschlagen() || !Browser.verfuegbar();
        z.textMitte(fehler ? "Browser nicht verfügbar" : "Browser wird eingerichtet", bx + bb / 2, y, Farben.WEISS);
        y += 16;
        for (var zeile : z.umbrechen(stand, bb - 20)) {
            z.zeile(zeile, bx + 10, y, fehler ? 0xFFFF9F0A : 0xFFC7C7CC);
            y += 10;
        }
        if (!fehler) {
            y += 6;
            for (var zeile : z.umbrechen("Beim ersten Start lädt der Browser einmalig Chromium (einige hundert MB). "
                    + "Danach startet er sofort.", bb - 20)) {
                z.zeile(zeile, bx + 10, y, 0xFF8E8E93);
                y += 10;
            }
        }
    }

    // ------------------------------------------------------------------ Leiste unten

    private void leiste(Zeichner z) {
        int y0 = z.y + z.h - UNTEN;
        z.rechteck(z.x, y0, z.b, UNTEN, 0xF01C1C1E);
        z.rechteck(z.x, y0, z.b, 1, 0xFF38383A);
        // Adressleiste
        int ax = z.x + 6;
        int ay = y0 + 4;
        int ab = z.b - 12;
        if (adressleiste.fokus()) {
            adressleiste.zeichnen(z, ax, ay, ab, 15);
        } else {
            z.rund(ax, ay, ab, 15, 5f, 0xFF3A3A3C);
            String a = Browser.adresse();
            String anzeige = Browser.aufStartseite() ? "Suchen oder Adresse" : Browser.kurz(a);
            int farbe = Browser.aufStartseite() ? 0xFF8E8E93 : Farben.WEISS;
            int tb = z.font.width(anzeige);
            int tx = ax + Math.max(4, (ab - tb) / 2);
            if (!Browser.aufStartseite() && Browser.sicher(a)) {
                // kleines Schloss: Bügel und Körper
                z.rund(tx - 9, ay + 3, 5, 5, 2f, 0xFF8E8E93);
                z.rund(tx - 8, ay + 4, 3, 4, 1f, 0xFF3A3A3C);
                z.rund(tx - 10, ay + 6, 7, 5, 1f, 0xFF8E8E93);
            }
            z.text(z.gekuerzt(anzeige, ab - 20), tx, ay + 4, farbe);
            z.klickbar(ax, ay, ab, 15, () -> {
                seitenFokus = false;
                adressleiste.setzen(Browser.aufStartseite() ? "" : Browser.adresse());
                adressleiste.fokus(true);
            });
        }
        // Knöpfe
        int ky = y0 + 23;
        int w = z.b / 5;
        Object tab = Browser.instanz();
        boolean seite = tab instanceof Browser.Tab;
        knopf(z, z.x, ky, w, "zurueck", seite && ((Browser.Tab) tab).browser.getCefBrowser().canGoBack(), () -> {
            if (Browser.instanz() instanceof Browser.Tab t) {
                t.browser.getCefBrowser().goBack();
            }
        });
        knopf(z, z.x + w, ky, w, "vor", seite && ((Browser.Tab) tab).browser.getCefBrowser().canGoForward(), () -> {
            if (Browser.instanz() instanceof Browser.Tab t) {
                t.browser.getCefBrowser().goForward();
            }
        });
        boolean laedt = seite && Browser.Mcef.laedt(tab);
        knopf(z, z.x + 2 * w, ky, w, laedt ? "stopp" : "neu", seite, () -> {
            if (Browser.instanz() instanceof Browser.Tab t) {
                if (t.browser.getCefBrowser().isLoading()) {
                    t.browser.getCefBrowser().stopLoad();
                } else {
                    t.browser.getCefBrowser().reload();
                }
            }
        });
        boolean gemerkt = !Browser.aufStartseite() && Browser.istLesezeichen(Browser.adresse());
        knopf(z, z.x + 3 * w, ky, w, gemerkt ? "stern_voll" : "stern", !Browser.aufStartseite(), Browser::lesezeichenUmschalten);
        knopf(z, z.x + 4 * w, ky, w, "haus", true, () -> {
            seitenFokus = false;
            Browser.startseite();
        });
        // Handy-/Desktop-Ansicht: kleiner Schalter rechts in der Adresszeile
        if (!Browser.aufStartseite() && !adressleiste.fokus()) {
            String d = Browser.daten().desktop ? "PC" : "Mobil";
            z.textKleinMitte(d, ax + ab - 11, ay + 5, 0.7f, 0xFF0A84FF);
            z.klickbar(ax + ab - 22, ay, 22, 15, () -> {
                Browser.daten().desktop = !Browser.daten().desktop;
                Browser.speichern();
            });
        }
    }

    private static void knopf(Zeichner z, int x, int y, int w, String symbol, boolean an, Runnable aktion) {
        boolean ueber = an && z.ueber(x, y - 4, w, 16);
        int f = !an ? 0xFF48484A : ueber ? Farben.WEISS : 0xFF0A84FF;
        float cx = x + w / 2f;
        float cy = y + 4;
        switch (symbol) {
            case "zurueck" -> Symbole.dreieck(z, cx, cy, 9f, false, f);
            case "vor" -> Symbole.dreieck(z, cx, cy, 9f, true, f);
            case "neu" -> Symbole.wiederholen(z, cx, cy, 9f, f);
            case "stopp" -> z.textGross("✕", Math.round(cx) - 4, y - 1, 1.2f, f);
            case "stern", "stern_voll" -> z.textGross(symbol.equals("stern") ? "☆" : "★", Math.round(cx) - 5, y - 2, 1.4f, f);
            default -> {
                // Haus: Dach und Körper
                for (int i = 0; i < 5; i++) {
                    z.rechteck(Math.round(cx) - i - 1, y - 1 + i, 2 * i + 2, 1, f);
                }
                z.rechteck(Math.round(cx) - 4, y + 4, 8, 5, f);
                z.rechteck(Math.round(cx) - 1, y + 6, 2, 3, 0xFF1C1C1E);
            }
        }
        if (an) {
            z.klickbar(x, y - 4, w, 16, aktion);
        }
    }

    // ------------------------------------------------------------------ Tastatur und Rad

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        if (Browser.instanz() instanceof Browser.Tab t && hoverX >= 0) {
            t.browser.onMouseScrolled(hoverX, hoverY, delta);
            return true;
        }
        return false;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        if (adressleiste.fokus()) {
            if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
                String text = adressleiste.text();
                adressleiste.fokus(false);
                Browser.oeffnen(text);
                return true;
            }
            if (taste == GLFW.GLFW_KEY_ESCAPE) {
                adressleiste.fokus(false);
                return true;
            }
            return adressleiste.taste(taste, mods);
        }
        if (seitenFokus && Browser.instanz() instanceof Browser.Tab t) {
            if (taste == GLFW.GLFW_KEY_ESCAPE) {
                seitenFokus = false;
                t.browser.setFocus(false);
                return true;
            }
            int scan = GLFW.glfwGetKeyScancode(taste);
            var e = new net.minecraft.client.input.KeyEvent(taste, scan, mods);
            t.browser.onKeyPressed(e);
            if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
                // Chromium schickt Formulare erst mit dem Zeichen-Ereignis ab; GLFW liefert für Enter keins
                t.browser.onCharTyped(new net.minecraft.client.input.CharacterEvent('\r', mods));
            }
            t.browser.onKeyReleased(e);
            return true;
        }
        return false;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        if (adressleiste.fokus()) {
            return adressleiste.zeichen(zeichen);
        }
        if (seitenFokus && Browser.instanz() instanceof Browser.Tab t) {
            zeichen.codePoints().forEach(c -> t.browser.onCharTyped(new net.minecraft.client.input.CharacterEvent(c, 0)));
            return true;
        }
        return false;
    }

    @Override
    public boolean textAktiv() {
        return adressleiste.fokus() || (seitenFokus && Browser.instanz() != null);
    }

    @Override
    public void fokusLoesen() {
        // Ein Klick irgendwo löst die Adressleiste; die Seite bekommt den Fokus erst durch Antippen
        adressleiste.fokus(false);
        seitenFokus = false;
        if (Browser.instanz() instanceof Browser.Tab t) {
            t.browser.setFocus(false);
        }
    }

    /** Für Tests. */
    public void testAdresseEingeben(String text) {
        Browser.oeffnen(text);
    }
}
