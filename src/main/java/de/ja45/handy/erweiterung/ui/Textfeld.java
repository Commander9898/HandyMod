package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.Zeichner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import org.lwjgl.glfw.GLFW;

/** Mehrzeiliges Textfeld mit Zeilenumbruch, Cursor, Pfeiltasten und Einfügen (Strg+V). */
public final class Textfeld {
    private final StringBuilder text = new StringBuilder();
    private final int max;
    private final String hinweis;
    private int cursor;
    private boolean fokus;
    private int scroll;
    /** Cursor und Text beim letzten Zeichnen: nur wenn sich etwas ändert, springt die Ansicht zum Cursor. */
    private int gezeichneterCursor = -1;
    private int gezeichneteLaenge = -1;
    private int breite = 100;
    private List<int[]> zeilen = new ArrayList<>();

    public Textfeld(int max, String hinweis) {
        this.max = max;
        this.hinweis = hinweis;
    }

    public String text() {
        return text.toString();
    }

    public void setzen(String t) {
        text.setLength(0);
        text.append(t == null ? "" : t.length() > max ? t.substring(0, max) : t);
        cursor = text.length();
    }

    public void anhaengen(String t) {
        if (text.length() > 0 && text.charAt(text.length() - 1) != '\n') {
            text.append('\n');
        }
        text.append(t);
        if (text.length() > max) {
            text.setLength(max);
        }
        cursor = text.length();
    }

    public boolean fokus() {
        return fokus;
    }

    public void fokus(boolean f) {
        fokus = f;
    }

    /** Teilt den Text in sichtbare Zeilen {start, ende}. */
    static List<int[]> umbrechen(Font font, String t, int breite) {
        List<int[]> l = new ArrayList<>();
        int start = 0;
        while (true) {
            int nl = t.indexOf('\n', start);
            int absatzEnde = nl < 0 ? t.length() : nl;
            int s = start;
            if (s == absatzEnde) {
                l.add(new int[] {s, s});
            }
            while (s < absatzEnde) {
                int e = s;
                while (e < absatzEnde && font.width(t.substring(s, e + 1)) <= breite) {
                    e++;
                }
                if (e == s) {
                    e = s + 1;
                }
                if (e < absatzEnde) {
                    int leer = t.lastIndexOf(' ', e - 1);
                    if (leer >= s + 1) {
                        e = leer + 1;
                    }
                }
                l.add(new int[] {s, e});
                s = e;
            }
            if (nl < 0) {
                break;
            }
            start = nl + 1;
        }
        return l;
    }

    public void zeichnen(Zeichner z, int x, int y, int b, int h) {
        z.rund(x, y, b, h, 6f, Farben.FLAECHE);
        breite = b - 12;
        String t = text.toString();
        zeilen = umbrechen(z.font, t, breite);
        int zh = 10;
        int sichtbar = Math.max(1, (h - 8) / zh);
        int cz = cursorZeile();
        if (cursor != gezeichneterCursor || t.length() != gezeichneteLaenge) {
            gezeichneterCursor = cursor;
            gezeichneteLaenge = t.length();
            if (cz < scroll) {
                scroll = cz;
            }
            if (cz >= scroll + sichtbar) {
                scroll = cz - sichtbar + 1;
            }
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, zeilen.size() - sichtbar)));
        if (t.isEmpty() && !fokus) {
            z.text(hinweis, x + 6, y + 5, Farben.TEXT_GRAU);
        }
        z.schere(x, y + 2, x + b, y + h - 2);
        for (int i = scroll; i < zeilen.size() && i < scroll + sichtbar; i++) {
            int[] s = zeilen.get(i);
            int ty = y + 5 + (i - scroll) * zh;
            z.text(t.substring(s[0], s[1]), x + 6, ty, Farben.TEXT);
            if (fokus && i == cz && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = x + 6 + z.font.width(t.substring(s[0], Math.min(cursor, s[1])));
                z.rechteck(cx, ty - 1, 1, 10, Farben.BLAU);
            }
        }
        z.schereAus();
        if (zeilen.size() > sichtbar) {
            int lh = Math.max(8, (h - 4) * sichtbar / zeilen.size());
            int ly = y + 2 + (h - 4 - lh) * scroll / Math.max(1, zeilen.size() - sichtbar);
            z.rund(x + b - 3, ly, 2, lh, 1f, Farben.TEXT_GRAU);
        }
    }

    private int cursorZeile() {
        for (int i = 0; i < zeilen.size(); i++) {
            int[] s = zeilen.get(i);
            boolean letzte = i == zeilen.size() - 1 || zeilen.get(i + 1)[0] != s[1];
            if (cursor >= s[0] && (cursor < s[1] || (cursor == s[1] && letzte))) {
                return i;
            }
        }
        return Math.max(0, zeilen.size() - 1);
    }

    public boolean rad(double delta) {
        if (zeilen.size() <= 1) {
            return false;
        }
        scroll = Math.max(0, scroll - (int) Math.signum(delta) * 2);
        return true;
    }

    public boolean zeichen(String z) {
        if (!fokus) {
            return false;
        }
        einfuegen(z);
        return true;
    }

    private void einfuegen(String s) {
        s = s.replace("\r", "");
        int platz = max - text.length();
        if (platz <= 0) {
            return;
        }
        if (s.length() > platz) {
            s = s.substring(0, platz);
        }
        text.insert(cursor, s);
        cursor += s.length();
    }

    public boolean taste(int taste, int mods) {
        if (!fokus) {
            return false;
        }
        boolean strg = (mods & GLFW.GLFW_MOD_CONTROL) != 0 || (mods & GLFW.GLFW_MOD_SUPER) != 0;
        switch (taste) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> einfuegen("\n");
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (cursor > 0) {
                    text.deleteCharAt(cursor - 1);
                    cursor--;
                }
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (cursor < text.length()) {
                    text.deleteCharAt(cursor);
                }
            }
            case GLFW.GLFW_KEY_LEFT -> cursor = Math.max(0, cursor - 1);
            case GLFW.GLFW_KEY_RIGHT -> cursor = Math.min(text.length(), cursor + 1);
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN -> zeileWechseln(taste == GLFW.GLFW_KEY_UP ? -1 : 1);
            case GLFW.GLFW_KEY_HOME -> {
                if (!zeilen.isEmpty()) {
                    cursor = zeilen.get(cursorZeile())[0];
                }
            }
            case GLFW.GLFW_KEY_END -> {
                if (!zeilen.isEmpty()) {
                    int[] s = zeilen.get(cursorZeile());
                    cursor = s[1] > s[0] && s[1] <= text.length() && s[1] > 0 && text.charAt(s[1] - 1) == ' ' ? s[1] - 1 : s[1];
                }
            }
            case GLFW.GLFW_KEY_V -> {
                if (!strg) {
                    return false;
                }
                einfuegen(Minecraft.getInstance().keyboardHandler.getClipboard());
            }
            case GLFW.GLFW_KEY_ESCAPE -> {
                return false;
            }
            default -> {
                return true; // andere Tasten nicht ans Spiel weitergeben
            }
        }
        return true;
    }

    private void zeileWechseln(int r) {
        if (zeilen.isEmpty()) {
            return;
        }
        int cz = cursorZeile();
        int nz = Math.max(0, Math.min(zeilen.size() - 1, cz + r));
        if (nz == cz) {
            cursor = r < 0 ? 0 : text.length();
            return;
        }
        int spalte = cursor - zeilen.get(cz)[0];
        int[] s = zeilen.get(nz);
        cursor = Math.min(s[0] + spalte, s[1]);
    }
}
