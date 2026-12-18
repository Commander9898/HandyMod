package de.ja45.handy.erweiterung.spiele.flatterhuhn;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Logik von Flatterhuhn: Ein Huhn fliegt nach rechts, jeder Tipp lässt es nach oben flattern.
 * Es muss durch die Lücken zwischen Säulen kommen. Jede geschaffte Säule gibt einen Punkt.
 *
 * Alle Werte sind in Spieleinheiten (Welt 180 × 280); die Oberfläche skaliert sie auf das Handy.
 * Die Physik läuft in festen Schritten von 1/120 s, damit sie auf jedem Rechner gleich ist.
 */
public final class FlatterhuhnSpiel {
    public static final float BREITE = 180f;
    public static final float HOEHE = 280f;
    public static final float BODEN = HOEHE - 26f;
    public static final float HUHN_X = 52f;
    public static final float HUHN_R = 7f;
    public static final float SCHWERKRAFT = 980f;
    public static final float FLATTERN = -285f;
    public static final float MAX_FALL = 420f;
    public static final float TEMPO = 74f;
    public static final float SAEULE_B = 26f;
    public static final float LUECKE = 82f;
    public static final float ABSTAND = 112f;
    private static final float SCHRITT = 1f / 120f;

    public enum Zustand { BEREIT, LAEUFT, VORBEI }

    /** Eine Säule mit Lücke. x = linke Kante, mitte = Mitte der Lücke. */
    public static final class Saeule {
        public float x;
        public final float mitte;
        public boolean gezaehlt;

        Saeule(float x, float mitte) {
            this.x = x;
            this.mitte = mitte;
        }
    }

    private final Random zufall;
    private final List<Saeule> saeulen = new ArrayList<>();
    private Zustand zustand = Zustand.BEREIT;
    private float y = HOEHE * 0.42f;
    private float vy;
    private float rest;
    private float zeit;
    private float boden;
    private int punkte;
    private int rekord;
    private boolean neuerRekord;

    public FlatterhuhnSpiel(Random zufall) {
        this.zufall = zufall;
    }

    public Zustand zustand() {
        return zustand;
    }

    public float y() {
        return y;
    }

    public float vy() {
        return vy;
    }

    public int punkte() {
        return punkte;
    }

    public int rekord() {
        return rekord;
    }

    public void rekordSetzen(int r) {
        rekord = Math.max(0, r);
    }

    public boolean neuerRekord() {
        return neuerRekord;
    }

    public List<Saeule> saeulen() {
        return saeulen;
    }

    /** Verschiebung des Bodens (für das Scrollen der Grafik). */
    public float boden() {
        return boden;
    }

    public float zeit() {
        return zeit;
    }

    /** Tipp: im Bereit-Zustand startet das Spiel, im Spiel flattert das Huhn, nach dem Ende neues Spiel. */
    public void tippen() {
        switch (zustand) {
            case BEREIT -> {
                zustand = Zustand.LAEUFT;
                vy = FLATTERN;
            }
            case LAEUFT -> vy = FLATTERN;
            case VORBEI -> neuStarten();
        }
    }

    public void neuStarten() {
        saeulen.clear();
        zustand = Zustand.BEREIT;
        y = HOEHE * 0.42f;
        vy = 0;
        punkte = 0;
        neuerRekord = false;
        rest = 0;
    }

    /** Lässt die Zeit laufen (Sekunden). Große Sprünge werden begrenzt, damit nichts durch Säulen tunnelt. */
    public void tick(float sekunden) {
        rest += Math.min(0.25f, Math.max(0f, sekunden));
        while (rest >= SCHRITT) {
            rest -= SCHRITT;
            schritt();
        }
    }

    private void schritt() {
        zeit += SCHRITT;
        if (zustand == Zustand.BEREIT) {
            y = HOEHE * 0.42f + (float) Math.sin(zeit * 4) * 4f; // schwebt auf und ab
            boden = (boden + TEMPO * SCHRITT) % 24f;
            return;
        }
        if (zustand == Zustand.VORBEI) {
            if (y < BODEN - HUHN_R) { // fällt noch zu Boden
                vy = Math.min(MAX_FALL, vy + SCHWERKRAFT * SCHRITT);
                y = Math.min(BODEN - HUHN_R, y + vy * SCHRITT);
            }
            return;
        }
        vy = Math.min(MAX_FALL, vy + SCHWERKRAFT * SCHRITT);
        y += vy * SCHRITT;
        boden = (boden + TEMPO * SCHRITT) % 24f;

        for (Saeule s : saeulen) {
            s.x -= TEMPO * SCHRITT;
        }
        saeulen.removeIf(s -> s.x + SAEULE_B < -4);
        float letzte = saeulen.isEmpty() ? BREITE + 40 - ABSTAND : saeulen.get(saeulen.size() - 1).x;
        if (letzte <= BREITE + 40 - ABSTAND) {
            float minM = 40 + LUECKE / 2;
            float maxM = BODEN - 30 - LUECKE / 2;
            saeulen.add(new Saeule(letzte + ABSTAND, minM + zufall.nextFloat() * (maxM - minM)));
        }

        for (Saeule s : saeulen) {
            if (!s.gezaehlt && s.x + SAEULE_B < HUHN_X - HUHN_R) {
                s.gezaehlt = true;
                punkte++;
            }
        }

        if (y < HUHN_R) {
            y = HUHN_R;
            vy = 0;
        }
        if (y + HUHN_R >= BODEN || trifftSaeule()) {
            beenden();
        }
    }

    private boolean trifftSaeule() {
        for (Saeule s : saeulen) {
            float oben = s.mitte - LUECKE / 2;
            float unten = s.mitte + LUECKE / 2;
            if (kreisInRechteck(HUHN_X, y, HUHN_R * 0.85f, s.x, 0, SAEULE_B, oben)
                    || kreisInRechteck(HUHN_X, y, HUHN_R * 0.85f, s.x, unten, SAEULE_B, BODEN - unten)) {
                return true;
            }
        }
        return false;
    }

    static boolean kreisInRechteck(float cx, float cy, float r, float x, float yy, float b, float h) {
        float nx = Math.max(x, Math.min(cx, x + b));
        float ny = Math.max(yy, Math.min(cy, yy + h));
        float dx = cx - nx;
        float dy = cy - ny;
        return dx * dx + dy * dy < r * r;
    }

    private void beenden() {
        zustand = Zustand.VORBEI;
        vy = Math.max(vy, 0);
        if (punkte > rekord) {
            rekord = punkte;
            neuerRekord = true;
        }
    }

    /** Nur für Tests. */
    void saeuleHinzufuegen(float x, float mitte) {
        saeulen.add(new Saeule(x, mitte));
    }

    /** Nur für Tests. */
    void ySetzen(float neu) {
        y = neu;
    }
}
