package de.ja45.handy.erweiterung.werkzeuge.rechner;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import java.math.BigDecimal;
import org.lwjgl.glfw.GLFW;

/** Taschenrechner im Handy-Stil, mit Minecraft-Umrechnung in Stacks und Shulkerkisten. */
public final class RechnerSeite implements Seite {
    private static final int GRAU = 0xFF505055;
    private static final int DUNKEL = 0xFF2C2C2E;
    private static final int ORANGE = 0xFFFF9F0A;
    private static final String[][] TASTEN = {
            {"AC", "( )", "%", "÷"},
            {"7", "8", "9", "×"},
            {"4", "5", "6", "−"},
            {"1", "2", "3", "+"},
            {"±", "0", ",", "="}};

    private static final Rechner RECHNER = new Rechner();
    private String fehler;
    private String gedrueckt;
    private long gedruecktUm;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        z.rechteck(z.x, z.y, z.b, z.h, 0xFF000000);
        int kopf = z.kopf("", de.ja45.handy.erweiterung.integration.HandyIntegration::zurueck);
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int unten = z.y + z.h - 6;

        int abstand = 5;
        int spalten = 4;
        int taste = Math.min((b - abstand * (spalten - 1)) / spalten, (unten - (z.y + kopf + 70)) / 5 - abstand);
        int feldB = taste * spalten + abstand * (spalten - 1);
        int fx = x + (b - feldB) / 2;
        int feldH = taste * 5 + abstand * 4;
        int fy = unten - feldH;

        // Anzeige
        String text = fehler != null ? fehler : RECHNER.anzeige().isEmpty() ? "0" : RECHNER.anzeige();
        String vorschau = fehler == null ? RECHNER.vorschau() : null;
        int rechts = x + b - 4;
        int ay = fy - 30;
        float skala = 2.4f;
        while (skala > 1f && z.font.width(text) * skala > b - 8) {
            skala -= 0.1f;
        }
        String anzeigeText = text;
        while (z.font.width(anzeigeText) * skala > b - 8 && anzeigeText.length() > 1) {
            anzeigeText = anzeigeText.substring(1);
        }
        int tb = Math.round(z.font.width(anzeigeText) * skala);
        Bausteine.textSkaliert(z, anzeigeText, rechts - tb, ay, skala, Farben.WEISS);
        String oben = RECHNER.letzterAusdruck();
        if (vorschau != null && !vorschau.equals(text)) {
            oben = "= " + vorschau;
        }
        z.textRechts(z.gekuerzt(oben, b - 8), rechts, ay - 14, Farben.TEXT_GRAU);
        // Minecraft-Mengen
        BigDecimal wert = wert();
        String stacks = Rechner.stacks(wert);
        String kisten = Rechner.kisten(wert);
        int my = ay - 26;
        if (kisten != null) {
            z.textRechts(z.gekuerzt(kisten, b - 8), rechts, my, 0xFFFF9F0A);
            my -= 11;
        }
        if (stacks != null && wert.compareTo(BigDecimal.valueOf(64)) >= 0) {
            z.textRechts(z.gekuerzt(stacks, b - 8), rechts, my, 0xFFFF9F0A);
        }

        // Tasten
        long jetzt = System.currentTimeMillis();
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 4; c++) {
                String t = TASTEN[r][c];
                if (r == 0 && c == 0 && !RECHNER.ausdruck().isEmpty() && fehler == null && !RECHNER.frisch()) {
                    t = "C";
                }
                int tx = fx + c * (taste + abstand);
                int ty = fy + r * (taste + abstand);
                int farbe = c == 3 ? ORANGE : r == 0 ? GRAU : DUNKEL;
                if (t.equals(gedrueckt) && jetzt - gedruecktUm < 150) {
                    farbe = Zeichner.heller(Zeichner.heller(farbe));
                } else if (z.ueber(tx, ty, taste, taste)) {
                    farbe = Zeichner.heller(farbe);
                }
                z.kreis(tx + taste / 2f, ty + taste / 2f, taste / 2f, farbe);
                float ts = taste >= 30 ? 1.6f : 1.2f;
                int textB = Math.round(z.font.width(t) * ts);
                Bausteine.textSkaliert(z, t, tx + (taste - textB) / 2 + 1, ty + Math.round((taste - 8 * ts) / 2f) + 1, ts,
                        r == 0 && c < 3 ? 0xFF000000 | 0xF2F2F7 : Farben.WEISS);
                final String tt = t;
                z.klickbar(tx, ty, taste, taste, () -> druecken(tt));
            }
        }
    }

    private BigDecimal wert() {
        try {
            return Rechner.berechnen(RECHNER.ausdruck());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Eine Taste wie auf dem Bildschirm drücken (auch für Tests). */
    public void druecken(String t) {
        gedrueckt = t;
        gedruecktUm = System.currentTimeMillis();
        if (fehler != null && !t.equals("=")) {
            fehler = null;
            RECHNER.allesLoeschen();
        }
        switch (t) {
            case "AC" -> RECHNER.allesLoeschen();
            case "C" -> RECHNER.zurueck();
            case "=" -> {
                String e = RECHNER.gleich();
                fehler = "Fehler".equals(e) ? "Fehler" : null;
            }
            case "±" -> RECHNER.vorzeichen();
            case "( )" -> RECHNER.taste(klammerPasst() ? ')' : '(');
            default -> RECHNER.taste(t.charAt(0));
        }
    }

    /** Schließende Klammer, wenn eine offen ist und zuletzt eine Zahl oder ")" kam. */
    private boolean klammerPasst() {
        String a = RECHNER.ausdruck();
        int offen = 0;
        for (char c : a.toCharArray()) {
            offen += c == '(' ? 1 : c == ')' ? -1 : 0;
        }
        if (offen <= 0 || a.isEmpty()) {
            return false;
        }
        char l = a.charAt(a.length() - 1);
        return Character.isDigit(l) || l == ')' || l == '%';
    }

    public static Rechner rechner() {
        return RECHNER;
    }

    public String fehler() {
        return fehler;
    }

    @Override
    public boolean taste(int taste, int mods, HandyAnzeige anzeige) {
        switch (taste) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> druecken("=");
            case GLFW.GLFW_KEY_BACKSPACE -> druecken("C");
            case GLFW.GLFW_KEY_DELETE -> druecken("AC");
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean zeichen(String zeichen, HandyAnzeige anzeige) {
        for (char c : zeichen.toCharArray()) {
            if (c == '=') {
                druecken("=");
            } else if ("0123456789+-*/x×÷,.%()".indexOf(c) >= 0) {
                if (fehler != null) {
                    fehler = null;
                    RECHNER.allesLoeschen();
                }
                RECHNER.taste(c == 'x' ? '×' : c);
            }
        }
        return true;
    }

    @Override
    public boolean textAktiv() {
        return true;
    }
}
