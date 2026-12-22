package de.ja45.handy.erweiterung.werkzeuge.rechner;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Taschenrechner mit Punkt-vor-Strich, Klammern, Prozent und Vorzeichen (ohne Minecraft).
 * Eingabe als Ausdruck, z. B. "12+3×4" → 24. Komma als Dezimaltrennzeichen.
 */
public final class Rechner {
    public static final int STACK = 64;
    public static final int SHULKER = 27 * 64;
    public static final int DOPPELTRUHE = 54 * 64;
    private static final MathContext MC = new MathContext(14, RoundingMode.HALF_UP);
    private static final int MAX_LAENGE = 40;

    private final StringBuilder ausdruck = new StringBuilder();
    private String letztesErgebnis;
    private String letzterAusdruck = "";
    private boolean frischesErgebnis;

    public String ausdruck() {
        return ausdruck.toString();
    }

    /** Was groß angezeigt wird: nach "=" das formatierte Ergebnis, sonst die Eingabe. */
    public String anzeige() {
        return frischesErgebnis && letztesErgebnis != null ? letztesErgebnis : ausdruck.toString();
    }

    /** Ergebnis ohne Tausenderpunkte, damit man damit weiterrechnen kann. */
    private static String roh(String formatiert) {
        String s = formatiert.replace(".", "");
        int e = s.indexOf('e');
        if (e < 0) {
            return s;
        }
        // „1,5e18“ versteht der Rechner nicht als Eingabe – ausschreiben
        return new BigDecimal(s.replace(',', '.').replace('−', '-')).toPlainString().replace('.', ',').replace('-', '−');
    }

    /** true direkt nach "=". */
    public boolean frisch() {
        return frischesErgebnis;
    }

    public String letzterAusdruck() {
        return letzterAusdruck;
    }

    /** Vorschau des Ergebnisses während der Eingabe (oder null, wenn noch unvollständig). */
    public String vorschau() {
        try {
            BigDecimal b = berechnen(ausdruck.toString());
            return b == null ? null : format(b);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Taste drücken: Ziffern, ",", "+", "−", "×", "÷", "(", ")", "%". */
    public void taste(char c) {
        if (c == '-') {
            c = '−';
        }
        if (c == '*') {
            c = '×';
        }
        if (c == '/') {
            c = '÷';
        }
        if (c == '.') {
            c = ',';
        }
        boolean ziffer = Character.isDigit(c) || c == ',';
        if (frischesErgebnis) {
            frischesErgebnis = false;
            if (ziffer || c == '(') {
                ausdruck.setLength(0);
            }
        }
        if (ausdruck.length() >= MAX_LAENGE) {
            return;
        }
        if (istOperator(c)) {
            if (ausdruck.length() == 0) {
                if (c != '−') {
                    if (letztesErgebnis != null) {
                        ausdruck.append(roh(letztesErgebnis));
                    } else {
                        ausdruck.append('0');
                    }
                }
            } else if (istOperator(letztes())) {
                ausdruck.setLength(ausdruck.length() - 1); // Operator ersetzen
                if (ausdruck.length() == 0 && c != '−') {
                    ausdruck.append('0');
                }
            }
            ausdruck.append(c);
            return;
        }
        if (c == ',') {
            // nur ein Komma pro Zahl
            for (int i = ausdruck.length() - 1; i >= 0; i--) {
                char d = ausdruck.charAt(i);
                if (d == ',') {
                    return;
                }
                if (!Character.isDigit(d)) {
                    break;
                }
            }
            if (ausdruck.length() == 0 || !Character.isDigit(letztes())) {
                ausdruck.append('0');
            }
        }
        if (Character.isDigit(c) || c == ',' || c == '(' || c == ')' || c == '%') {
            ausdruck.append(c);
        }
    }

    public void eingeben(String text) {
        for (char c : text.toCharArray()) {
            taste(c);
        }
    }

    public void zurueck() {
        frischesErgebnis = false;
        if (ausdruck.length() > 0) {
            ausdruck.setLength(ausdruck.length() - 1);
        }
    }

    public void allesLoeschen() {
        ausdruck.setLength(0);
        letzterAusdruck = "";
        frischesErgebnis = false;
    }

    /** Vorzeichen der letzten Zahl umdrehen. */
    public void vorzeichen() {
        int i = ausdruck.length();
        while (i > 0 && (Character.isDigit(ausdruck.charAt(i - 1)) || ausdruck.charAt(i - 1) == ',')) {
            i--;
        }
        if (i > 0 && ausdruck.charAt(i - 1) == '−' && (i == 1 || istOperator(ausdruck.charAt(i - 2)) || ausdruck.charAt(i - 2) == '(')) {
            ausdruck.deleteCharAt(i - 1);
        } else {
            ausdruck.insert(i, '−');
        }
        frischesErgebnis = false;
    }

    /** "=" drücken. Liefert das Ergebnis als Text oder "Fehler". */
    public String gleich() {
        String a = ausdruck.toString();
        if (a.isEmpty()) {
            return letztesErgebnis == null ? "0" : letztesErgebnis;
        }
        try {
            BigDecimal b = berechnen(a);
            if (b == null) {
                return "Fehler";
            }
            letzterAusdruck = a + " =";
            letztesErgebnis = format(b);
            ausdruck.setLength(0);
            ausdruck.append(roh(letztesErgebnis));
            frischesErgebnis = true;
            return letztesErgebnis;
        } catch (ArithmeticException e) {
            letzterAusdruck = a + " =";
            ausdruck.setLength(0);
            frischesErgebnis = true;
            letztesErgebnis = null;
            return "Fehler";
        } catch (RuntimeException e) {
            return "Fehler";
        }
    }

    // ------------------------------------------------------------------ Auswerten

    /** Wertet einen Ausdruck aus; null wenn unvollständig. Division durch 0 wirft ArithmeticException. */
    public static BigDecimal berechnen(String text) {
        Leser l = new Leser(text.replace(" ", ""));
        if (l.text.isEmpty()) {
            return null;
        }
        BigDecimal v = l.summe();
        if (l.pos != l.text.length()) {
            return null;
        }
        return v;
    }

    private static final class Leser {
        final String text;
        int pos;

        Leser(String t) {
            // offene Klammern am Ende automatisch schließen
            int auf = 0;
            for (char c : t.toCharArray()) {
                if (c == '(') {
                    auf++;
                } else if (c == ')') {
                    auf--;
                }
            }
            this.text = t + ")".repeat(Math.max(0, auf));
        }

        char sieht() {
            return pos < text.length() ? text.charAt(pos) : 0;
        }

        BigDecimal summe() {
            BigDecimal v = produkt();
            while (v != null && (sieht() == '+' || sieht() == '−')) {
                char op = text.charAt(pos++);
                BigDecimal r = produkt();
                if (r == null) {
                    return null;
                }
                v = op == '+' ? v.add(r, MC) : v.subtract(r, MC);
            }
            return v;
        }

        BigDecimal produkt() {
            BigDecimal v = faktor();
            while (v != null && (sieht() == '×' || sieht() == '÷' || sieht() == '(')) {
                char op = sieht() == '(' ? '×' : text.charAt(pos++); // 2(3) = 2×3
                BigDecimal r = faktor();
                if (r == null) {
                    return null;
                }
                if (op == '÷') {
                    if (r.signum() == 0) {
                        throw new ArithmeticException("Division durch 0");
                    }
                    v = v.divide(r, MC);
                } else {
                    v = v.multiply(r, MC);
                }
            }
            return v;
        }

        BigDecimal faktor() {
            BigDecimal v;
            if (sieht() == '−') {
                pos++;
                v = faktor();
                return v == null ? null : v.negate();
            }
            if (sieht() == '(') {
                pos++;
                v = summe();
                if (v == null || sieht() != ')') {
                    return null;
                }
                pos++;
            } else {
                int start = pos;
                while (Character.isDigit(sieht()) || sieht() == ',') {
                    pos++;
                }
                if (start == pos) {
                    return null;
                }
                String zahl = text.substring(start, pos).replace(',', '.');
                if (zahl.equals(".")) {
                    return null;
                }
                v = new BigDecimal(zahl);
            }
            while (sieht() == '%') {
                pos++;
                v = v.divide(BigDecimal.valueOf(100), MC);
            }
            return v;
        }
    }

    // ------------------------------------------------------------------ Formatieren

    public static String format(BigDecimal b) {
        BigDecimal r = b.round(new MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros();
        if (r.abs().compareTo(new BigDecimal("1e15")) >= 0 || (r.signum() != 0 && r.abs().compareTo(new BigDecimal("1e-9")) < 0)) {
            return r.toString().replace('.', ',').replace("E+", "e").replace("E", "e");
        }
        String s = r.toPlainString().replace('.', ',');
        // Tausenderpunkte im ganzzahligen Teil
        boolean neg = s.startsWith("-");
        if (neg) {
            s = s.substring(1);
        }
        int komma = s.indexOf(',');
        String ganz = komma >= 0 ? s.substring(0, komma) : s;
        String rest = komma >= 0 ? s.substring(komma) : "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ganz.length(); i++) {
            if (i > 0 && (ganz.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(ganz.charAt(i));
        }
        return (neg ? "−" : "") + sb + rest;
    }

    /** Für Minecraft: "15 Stacks + 40" oder null, wenn der Wert keine positive ganze Zahl ist. */
    public static String stacks(BigDecimal wert) {
        if (wert == null || wert.signum() <= 0 || wert.stripTrailingZeros().scale() > 0 || wert.compareTo(BigDecimal.valueOf(1_000_000_000)) > 0) {
            return null;
        }
        long n = wert.longValueExact();
        long st = n / STACK;
        long rest = n % STACK;
        StringBuilder sb = new StringBuilder();
        if (st > 0) {
            sb.append(st).append(st == 1 ? " Stack" : " Stacks");
        }
        if (rest > 0) {
            if (sb.length() > 0) {
                sb.append(" + ");
            }
            sb.append(rest);
        }
        return sb.toString();
    }

    /** "2,3 Shulker · 1,2 Doppeltruhen" für große Mengen, sonst null. */
    public static String kisten(BigDecimal wert) {
        if (wert == null || wert.signum() <= 0 || wert.compareTo(BigDecimal.valueOf(SHULKER / 2)) < 0) {
            return null;
        }
        double n = wert.doubleValue();
        return String.format(java.util.Locale.GERMANY, "%.1f Shulker · %.1f Doppeltruhen", n / SHULKER, n / DOPPELTRUHE);
    }

    private char letztes() {
        return ausdruck.charAt(ausdruck.length() - 1);
    }

    private static boolean istOperator(char c) {
        return c == '+' || c == '−' || c == '×' || c == '÷';
    }
}
