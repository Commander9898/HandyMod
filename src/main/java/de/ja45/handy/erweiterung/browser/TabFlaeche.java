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

    public int px(float hx) {
        return Math.round((hx - x) * pixelB / b);
    }

    public int py(float hy) {
        return Math.round((hy - y) * pixelH / h);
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

    public static void klick(Browser.Tab t, int px, int py) {
        druecken(t, px, py);
        loslassen(t, px, py);
    }

    // ------------------------------------------------------------------ Tastatur

    public static void taste(Browser.Tab t, int taste, int mods) {
        KeyEvent e = new KeyEvent(taste, GLFW.glfwGetKeyScancode(taste), mods);
        t.browser.onKeyPressed(e);
        if (taste == GLFW.GLFW_KEY_ENTER || taste == GLFW.GLFW_KEY_KP_ENTER) {
            // Chromium schickt Formulare erst mit dem Zeichen-Ereignis ab; GLFW liefert für Enter keins
            t.browser.onCharTyped(new CharacterEvent('\r', mods));
        }
        t.browser.onKeyReleased(e);
    }

    public static void zeichen(Browser.Tab t, String zeichen) {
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
