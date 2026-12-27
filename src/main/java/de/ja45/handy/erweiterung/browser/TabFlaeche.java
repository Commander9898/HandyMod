package de.ja45.handy.erweiterung.browser;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
import org.lwjgl.glfw.GLFW;

/** Zeichnet einen Chromium-Tab auf den Handy-Bildschirm und gibt Maus und Tastatur an ihn weiter. */
public final class TabFlaeche {
    private int x;
    private int y;
    private int b = 1;
    private int h = 1;
    private int pixelB = 1;
    private int pixelH = 1;

    /** @return false, solange die Seite noch kein Bild geliefert hat */
    public boolean zeichnen(Zeichner z, Browser.Tab t, int x, int y, int b, int h) {
        this.x = x;
        this.y = y;
        this.b = Math.max(1, b);
        this.h = Math.max(1, h);
        this.pixelB = t.breite();
        this.pixelH = t.hoehe();
        var view = t.browser.getTextureView();
        if (view == null) {
            return false;
        }
        z.g.guiRenderState.submitBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED,
                TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                new Matrix3x2f(z.g.pose()), x, y, x + b, y + h, 0f, 1f, 0f, 1f, 0xFFFFFFFF, z.g.scissorStack.peek()));
        return true;
    }

    /**
     * Wie {@link #zeichnen}, aber auf ganze Bildpunkte gelegt: Passt die Skala des Tabs zur Fläche, wird jeder Bildpunkt der
     * Seite zu genau einem auf dem Monitor – sonst wäre Schrift verwaschen.
     */
    public boolean zeichnenScharf(Zeichner z, Browser.Tab t, int x, int y, int b, int h) {
        return zeichnenScharf(z, t, x, y, b, h, 0);
    }

    /** @param radius runde Ecken, in denselben Einheiten wie {@code b} und {@code h} */
    public boolean zeichnenScharf(Zeichner z, Browser.Tab t, int x, int y, int b, int h, float radius) {
        this.x = x;
        this.y = y;
        this.b = Math.max(1, b);
        this.h = Math.max(1, h);
        this.pixelB = t.breite();
        this.pixelH = t.hoehe();
        var view = t.browser.getTextureView();
        if (view == null) {
            return false;
        }
        double s = z.nativ();
        int px = (int) Math.round(x * s);
        int py = (int) Math.round(y * s);
        int pb = (int) Math.round((x + b) * s) - px;
        int ph = (int) Math.round((y + h) * s) - py;
        int tb = view.getWidth(0);
        int th = view.getHeight(0);
        boolean passt = Math.abs(tb - pb) <= 3 && Math.abs(th - ph) <= 3;
        bild(z.g, view, 1 / s, px, py, pb, ph, 0, 0, passt ? pb / (float) tb : 1, passt ? ph / (float) th : 1, (int) Math.round(radius * s));
        return true;
    }

    /** Bildpunkte pro Seiten-Pixel: Unter 0,5 wäre die Schrift nicht mehr lesbar, über 3 bringt es nichts mehr. */
    public static float skala(float s) {
        return Math.max(0.5f, Math.min(3f, s));
    }

    /**
     * Ein Ausschnitt eines Tab-Bildes, Ecken auf Wunsch abgerundet.
     *
     * @param einheit Größe eines Bildpunkts in der aktuellen Lage; {@code px … ph, r} zählen in Bildpunkten
     */
    public static void bild(net.minecraft.client.gui.GuiGraphics g, com.mojang.blaze3d.textures.GpuTextureView view, double einheit, int px, int py,
            int pb, int ph, float u0, float v0, float u1, float v1, int r) {
        if (pb <= 0 || ph <= 0) {
            return;
        }
        g.nextStratum(); // Bilder landen ohne Prüfung auf der aktuellen Ebene: sonst liegen Teile des Hintergrunds darüber
        g.pose().pushMatrix();
        g.pose().scale((float) einheit, (float) einheit);
        TextureSetup textur = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        r = Math.min(r, Math.min(pb, ph) / 2);
        for (int i = 0; i < r; i++) { // Rundung: Zeile für Zeile, wie bei allen runden Flächen des Handys
            int e = de.ja45.handy.erweiterung.ui.RundeEcken.einzug(r, i);
            streifen(g, textur, px, py, pb, ph, i, i + 1, e, u0, v0, u1, v1);
            streifen(g, textur, px, py, pb, ph, ph - 1 - i, ph - i, e, u0, v0, u1, v1);
        }
        streifen(g, textur, px, py, pb, ph, r, ph - r, 0, u0, v0, u1, v1);
        g.pose().popMatrix();
    }

    private static void streifen(net.minecraft.client.gui.GuiGraphics g, TextureSetup textur, int px, int py, int pb, int ph, int von, int bis, int e,
            float u0, float v0, float u1, float v1) {
        if (bis <= von || pb <= 2 * e) {
            return;
        }
        float eu = (u1 - u0) * e / pb;
        g.guiRenderState.submitBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED, textur, new Matrix3x2f(g.pose()),
                px + e, py + von, px + pb - e, py + bis, u0 + eu, u1 - eu, v0 + (v1 - v0) * von / ph, v0 + (v1 - v0) * bis / ph, 0xFFFFFFFF,
                g.scissorStack.peek()));
    }

    public int px(float hx) {
        return Math.round(sx(hx));
    }

    public int py(float hy) {
        return Math.round(sy(hy));
    }

    /** Handy-Koordinate → Seiten-Pixel, ungerundet. */
    public float sx(double hx) {
        return (float) ((hx - x) * pixelB / b);
    }

    public float sy(double hy) {
        return (float) ((hy - y) * pixelH / h);
    }

    /** Seiten-Pixel → Handy-Koordinate. */
    public float hx(float seite) {
        return x + seite * b / pixelB;
    }

    public float hy(float seite) {
        return y + seite * h / pixelH;
    }

    // ------------------------------------------------------------------ Maus (Koordinaten in Seiten-Pixeln)

    public static boolean linksGedrueckt() {
        return de.ja45.handy.erweiterung.ui.MausTaste.links();
    }

    private static MouseButtonEvent links(int px, int py) {
        return new MouseButtonEvent(px, py, new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0));
    }

    public static void druecken(Browser.Tab t, int px, int py) {
        t.browser.onMouseMoved(px, py);
        t.browser.onMouseClicked(links(px, py), false);
    }

    public static void loslassen(Browser.Tab t, int px, int py) {
        t.browser.onMouseReleased(links(px, py));
    }

    /** Loslassen, ohne dass es als Klick zählt: Der Zeiger ist dann nicht mehr auf der Seite. */
    public static void verwerfen(Browser.Tab t) {
        t.browser.onMouseMoved(-10, -10);
        loslassen(t, -10, -10);
    }

    public static void rechtsklick(Browser.Tab t, int px, int py) {
        MouseButtonEvent e = new MouseButtonEvent(px, py, new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_RIGHT, 0));
        t.browser.onMouseMoved(px, py);
        t.browser.onMouseClicked(e, false);
        t.browser.onMouseReleased(e);
    }

    public static void klick(Browser.Tab t, int px, int py) {
        druecken(t, px, py);
        loslassen(t, px, py);
    }

    private double radRest;

    /**
     * Mausrad auf der Seite. MCEF kennt nur ganze Rasten: Trackpads und feine Räder melden Bruchteile, aus denen jeweils ein
     * ganzer Sprung wurde; schnelle Räder melden mehrere auf einmal, von denen nur einer ankam.
     */
    public void rollen(Browser.Tab t, int px, int py, double delta) {
        if (Math.signum(delta) != Math.signum(radRest)) {
            radRest = 0;
        }
        radRest += delta;
        while (Math.abs(radRest) >= 1) {
            t.browser.onMouseScrolled(px, py, radRest);
            radRest -= Math.signum(radRest);
        }
    }

    // ------------------------------------------------------------------ Tastatur

    public static void taste(Browser.Tab t, int taste, int mods) {
        if (Tastatur.moeglich() && Tastatur.taste(t.browser.getCefBrowser(), taste, mods, GLFW.glfwGetKeyName(taste, 0))) {
            return;
        }
        KeyEvent e = new KeyEvent(taste, GLFW.glfwGetKeyScancode(taste), mods);
        t.browser.onKeyPressed(e);
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            // Chromium schickt Formulare erst mit dem Zeichen-Ereignis ab; GLFW liefert für Enter keins
            t.browser.onCharTyped(new CharacterEvent('\r', mods));
        }
        t.browser.onKeyReleased(e);
    }

    public static void zeichen(Browser.Tab t, String zeichen) {
        if (Tastatur.moeglich() && Tastatur.zeichen(t.browser.getCefBrowser(), zeichen)) {
            return;
        }
        zeichen.codePoints().forEach(c -> t.browser.onCharTyped(new CharacterEvent(c, 0)));
    }

    // ------------------------------------------------------------------ Hinweis zu Videos

    /** Kleiner Hinweis oben auf der Seite, z. B. solange ffmpeg geladen wird. */
    static void hinweis(Zeichner z, String text, int farbe, int x, int y, int b) {
        String t = z.gekuerzt(text, b - 20);
        int w = z.font.width(t) + 12;
        z.g.nextStratum();
        z.rund(x + (b - w) / 2f, y, w, 13, 6.5f, farbe);
        z.textMitte(t, x + b / 2, y + 3, Farben.WEISS);
    }

    /** Stand des Video-Umwandlers, wenn er gerade fehlt oder geladen wird. */
    public static void umwandlerHinweis(Zeichner z, int x, int y, int b) {
        switch (Ffmpeg.stand()) {
            case LAEDT -> {
                float p = Ffmpeg.prozent();
                hinweis(z, "Lade Video-Umwandler" + (p >= 0 ? " " + Math.round(p) + " %" : " …"), 0xE0000000, x, y, b);
            }
            case FEHLT -> {
                if (VideoUmwandler.laufend() > 0 || !Ffmpeg.meldung().isEmpty()) {
                    hinweis(z, "Videos: " + Ffmpeg.meldung(), 0xE0402020, x, y, b);
                }
            }
            default -> {
                // alles da
            }
        }
    }
}
