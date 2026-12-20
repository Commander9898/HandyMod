package de.ja45.handy.erweiterung.visuals.hud;

import de.ja45.handy.erweiterung.visuals.Modul;
import de.ja45.handy.erweiterung.visuals.Visuals;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * HUD bearbeiten: Elemente mit der Maus ziehen, mit dem Mausrad vergrößern/verkleinern,
 * Rechtsklick schaltet ein/aus. Ränder und Bildschirmmitte rasten ein.
 */
public final class HudEditor extends Screen {
    private static final int RASTER = 4;
    private final Map<String, int[]> flaechen = new LinkedHashMap<>();
    private String zieht;
    private double greifX;
    private double greifY;
    private boolean fragtReset;

    public HudEditor() {
        super(Component.literal("HUD bearbeiten"));
    }

    /** Öffnet den Editor (das Handy wird dabei geschlossen). */
    public static void oeffnen() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                var a = de.ja45.handy.mod.HandyMod.anzeige();
                if (a != null && a.offen()) {
                    a.schliessen();
                }
            } catch (RuntimeException ignored) {
                // Handy nicht da
            }
            mc.setScreen(new HudEditor());
        });
    }

    /** Alle verschiebbaren Elemente – inklusive Scoreboard und Bossleisten (dort als Versatz). */
    static String[] alle() {
        String[] e = VisualsHud.ELEMENTE;
        String[] l = new String[e.length + 2];
        System.arraycopy(e, 0, l, 0, e.length);
        l[e.length] = "scoreboard";
        l[e.length + 1] = "bossleiste";
        return l;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // kein Weichzeichner: man soll das Spiel-HUD sehen
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, 0x60000000);
        // Hilfslinien
        g.fill(w / 2, 0, w / 2 + 1, h, 0x30FFFFFF);
        g.fill(0, h / 2, w, h / 2 + 1, 0x30FFFFFF);
        flaechen.clear();
        for (String id : alle()) {
            int[] r;
            if (id.equals("scoreboard") || id.equals("bossleiste")) {
                r = versatzFlaeche(id, w, h);
            } else {
                r = VisualsHud.element(g, id, true);
            }
            if (r[2] <= 0) {
                continue;
            }
            flaechen.put(id, r);
            boolean an = Visuals.an(id);
            boolean ueber = !istGezogen() && unter(mx, my) == id || id.equals(zieht);
            int rahmen = id.equals(zieht) ? Visuals.thema(0) : ueber ? 0xFFFFFFFF : an ? 0x90FFFFFF : 0x50FF453A;
            rahmen(g, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, rahmen);
            if (!an) {
                g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0x70000000);
            }
            if (ueber || !an) {
                Modul m = Visuals.modul(id);
                String t = m.name + (an ? "" : " (aus)") + "  " + Math.round(Visuals.hud(id).skala * 100) + "%";
                int ty = r[1] > 12 ? r[1] - 11 : r[1] + r[3] + 3;
                g.drawString(font, t, r[0], ty, an ? 0xFFFFFFFF : 0xFFFF8080, true);
            }
        }
        // Hinweise + Knöpfe
        String hilfe = "Ziehen = verschieben · Mausrad = Größe · Rechtsklick = an/aus";
        VisualsHud.rund(g, w / 2 - font.width(hilfe) / 2 - 6, h - 44, font.width(hilfe) + 12, 14, 0xC0101014);
        g.drawString(font, hilfe, w / 2 - font.width(hilfe) / 2, h - 41, 0xFFE0E0E6, false);
        knopf(g, w / 2 - 92, h - 26, 88, "Fertig", 0xFF0A84FF, mx, my);
        knopf(g, w / 2 + 4, h - 26, 88, fragtReset ? "Wirklich?" : "Zurücksetzen", fragtReset ? 0xFFFF453A : 0xFF3A3A3C, mx, my);
    }

    private boolean istGezogen() {
        return zieht != null;
    }

    private void knopf(GuiGraphics g, int x, int y, int b, String text, int farbe, int mx, int my) {
        boolean ueber = mx >= x && mx < x + b && my >= y && my < y + 18;
        VisualsHud.rund(g, x, y, b, 18, ueber ? Visuals.mischen(farbe, 0xFFFFFFFF, 0.15f) : farbe);
        g.drawString(font, text, x + (b - font.width(text)) / 2, y + 5, 0xFFFFFFFF, false);
    }

    private static void rahmen(GuiGraphics g, int x, int y, int b, int h, int c) {
        g.fill(x, y, x + b, y + 1, c);
        g.fill(x, y + h - 1, x + b, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + b - 1, y, x + b, y + h, c);
    }

    /** Scoreboard (rechts mittig) und Bossleisten (oben mittig) werden als Versatz vom Standardplatz gezeigt. */
    private static int[] versatzFlaeche(String id, int w, int h) {
        Visuals.HudPos p = Visuals.hud(id);
        float s = (float) p.skala;
        int bx;
        int bh;
        int x;
        int y;
        if (id.equals("scoreboard")) {
            bx = Math.round(90 * s);
            bh = Math.round(100 * s);
            x = (int) Math.round(w - bx + p.x * w);
            y = (int) Math.round(h / 2.0 - bh / 2.0 + p.y * h);
        } else {
            bx = Math.round(182 * s);
            bh = Math.round(20 * s);
            x = (int) Math.round(w / 2.0 - bx / 2.0 + p.x * w);
            y = (int) Math.round(12 * s + p.y * h);
        }
        return new int[] {x, y, bx, bh};
    }

    private String unter(double mx, double my) {
        String treffer = null;
        for (Map.Entry<String, int[]> e : flaechen.entrySet()) {
            int[] r = e.getValue();
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                treffer = e.getKey();
            }
        }
        return treffer;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean doppelt) {
        double mx = ev.x();
        double my = ev.y();
        int w = width;
        int h = height;
        if (my >= h - 26 && my < h - 8) {
            if (mx >= w / 2.0 - 92 && mx < w / 2.0 - 4) {
                onClose();
                return true;
            }
            if (mx >= w / 2.0 + 4 && mx < w / 2.0 + 92) {
                if (fragtReset) {
                    Visuals.hudZuruecksetzen();
                    fragtReset = false;
                } else {
                    fragtReset = true;
                }
                return true;
            }
        }
        String id = unter(mx, my);
        if (id == null) {
            return false;
        }
        if (ev.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            Visuals.setzenAn(id, !Visuals.an(id));
            return true;
        }
        int[] r = flaechen.get(id);
        zieht = id;
        greifX = mx - r[0];
        greifY = my - r[1];
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
        if (zieht == null) {
            return false;
        }
        bewegen(zieht, ev.x() - greifX, ev.y() - greifY);
        return true;
    }

    /** Setzt die linke obere Ecke eines Elements auf (x, y) in Bildschirm-Pixeln, mit Einrasten. */
    public void bewegen(String id, double x, double y) {
        int[] r = flaechen.get(id);
        if (r == null) {
            return;
        }
        int w = width;
        int h = height;
        // Einrasten an Rändern und Mitte
        if (Math.abs(x) < RASTER) {
            x = 0;
        }
        if (Math.abs(x + r[2] - w) < RASTER) {
            x = w - r[2];
        }
        if (Math.abs(x + r[2] / 2.0 - w / 2.0) < RASTER) {
            x = w / 2.0 - r[2] / 2.0;
        }
        if (Math.abs(y) < RASTER) {
            y = 0;
        }
        if (Math.abs(y + r[3] - h) < RASTER) {
            y = h - r[3];
        }
        if (Math.abs(y + r[3] / 2.0 - h / 2.0) < RASTER) {
            y = h / 2.0 - r[3] / 2.0;
        }
        Visuals.HudPos p = Visuals.hud(id);
        if (id.equals("scoreboard")) {
            p.x = (x - (w - r[2])) / w;
            p.y = (y - (h / 2.0 - r[3] / 2.0)) / h;
        } else if (id.equals("bossleiste")) {
            p.x = (x - (w / 2.0 - r[2] / 2.0)) / w;
            p.y = (y - 12 * p.skala) / h;
        } else {
            p.x = x / w;
            p.y = y / h;
        }
        r[0] = (int) x;
        r[1] = (int) y;
        Visuals.spaeterSpeichern();
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent ev) {
        if (zieht != null) {
            zieht = null;
            Visuals.speichern();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        String id = zieht != null ? zieht : unter(mx, my);
        if (id == null) {
            return false;
        }
        skalieren(id, sy > 0 ? 0.05 : -0.05);
        return true;
    }

    public void skalieren(String id, double delta) {
        Visuals.HudPos p = Visuals.hud(id);
        p.skala = Math.max(0.4, Math.min(2.5, Math.round((p.skala + delta) * 100) / 100.0));
        Visuals.spaeterSpeichern();
    }

    @Override
    public boolean keyPressed(KeyEvent ev) {
        if (ev.key() == GLFW.GLFW_KEY_R) {
            Visuals.hudZuruecksetzen();
            return true;
        }
        return super.keyPressed(ev);
    }

    @Override
    public void onClose() {
        Visuals.speichern();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Für Tests. */
    public Map<String, int[]> flaechen() {
        return flaechen;
    }
}
