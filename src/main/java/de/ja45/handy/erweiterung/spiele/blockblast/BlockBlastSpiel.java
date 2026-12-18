package de.ja45.handy.erweiterung.spiele.blockblast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Spiellogik von Block Blast, ohne Minecraft:
 * <ul>
 *   <li>8×8-Feld. Es gibt immer drei Teile zur Auswahl.</li>
 *   <li>Ein Teil wird an eine freie Stelle gesetzt (nicht drehbar).</li>
 *   <li>Volle Zeilen und Spalten verschwinden gleichzeitig.</li>
 *   <li>Sind alle drei Teile gesetzt, kommen drei neue.</li>
 *   <li>Passt keines der übrigen Teile mehr, ist das Spiel vorbei.</li>
 * </ul>
 *
 * Punkte: 1 pro gesetztem Block, dazu für L geleerte Linien 10·L·L, multipliziert mit der Combo.
 * Die Combo steigt mit jedem Zug, der etwas leert, und fällt auf 0, wenn drei Züge hintereinander nichts leeren.
 * Ein komplett leeres Feld bringt zusätzlich 300 Punkte.
 */
public final class BlockBlastSpiel {
    public static final int GROESSE = 8;
    public static final int FARBEN = 7;
    public static final int BONUS_LEER = 300;

    /** Ein Teil im Angebot. */
    public record Teil(Form form, int farbe) {
    }

    /** Was ein Zug bewirkt hat (für Animationen und Anzeige). */
    public record Zug(int teil, int zeile, int spalte, List<Integer> zeilen, List<Integer> spalten,
                      int[] geleerteFarben, int punkte, int combo, boolean feldLeer, boolean neueRunde, boolean vorbei) {
        public int linien() {
            return zeilen.size() + spalten.size();
        }
    }

    private final Random zufall;
    private final int[] feld = new int[GROESSE * GROESSE];
    private final Teil[] angebot = new Teil[3];
    private int punkte;
    private int rekord;
    private int combo;
    private int zuegeOhneLeeren;
    private boolean vorbei;
    private boolean neuerRekord;

    public BlockBlastSpiel(Random zufall) {
        this.zufall = zufall;
        neuesAngebot();
    }

    // ------------------------------------------------------------------ Lesen

    public int feld(int zeile, int spalte) {
        return feld[zeile * GROESSE + spalte];
    }

    public Teil teil(int i) {
        return angebot[i];
    }

    public int punkte() {
        return punkte;
    }

    public int rekord() {
        return rekord;
    }

    public int combo() {
        return combo;
    }

    public boolean vorbei() {
        return vorbei;
    }

    public boolean neuerRekord() {
        return neuerRekord;
    }

    public int belegteFelder() {
        int n = 0;
        for (int f : feld) {
            if (f != 0) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ Regeln

    public boolean passt(Form f, int zeile, int spalte) {
        for (int[] c : f.zellen()) {
            int r = zeile + c[0];
            int s = spalte + c[1];
            if (r < 0 || s < 0 || r >= GROESSE || s >= GROESSE || feld[r * GROESSE + s] != 0) {
                return false;
            }
        }
        return true;
    }

    public boolean passtIrgendwo(Form f) {
        for (int r = 0; r <= GROESSE - f.hoehe(); r++) {
            for (int s = 0; s <= GROESSE - f.breite(); s++) {
                if (passt(f, r, s)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Darf das Teil an Stelle i noch irgendwo hin? */
    public boolean setzbar(int i) {
        return angebot[i] != null && passtIrgendwo(angebot[i].form());
    }

    /** Welche Zeilen und Spalten würden durch diesen Zug voll? (für die Vorschau) */
    public List<List<Integer>> wuerdeLeeren(Form f, int zeile, int spalte) {
        int[] kopie = feld.clone();
        for (int[] c : f.zellen()) {
            kopie[(zeile + c[0]) * GROESSE + spalte + c[1]] = 1;
        }
        return volleLinien(kopie);
    }

    /**
     * Setzt Teil i an (zeile, spalte), gemessen an der linken oberen Ecke der Form.
     *
     * @return der Zug, oder null wenn der Zug nicht erlaubt ist
     */
    public Zug setzen(int i, int zeile, int spalte) {
        if (vorbei || i < 0 || i > 2 || angebot[i] == null) {
            return null;
        }
        Teil t = angebot[i];
        if (!passt(t.form(), zeile, spalte)) {
            return null;
        }
        for (int[] c : t.form().zellen()) {
            feld[(zeile + c[0]) * GROESSE + spalte + c[1]] = t.farbe();
        }
        angebot[i] = null;
        int gewinn = t.form().anzahl();

        List<List<Integer>> voll = volleLinien(feld);
        List<Integer> zeilen = voll.get(0);
        List<Integer> spalten = voll.get(1);
        int linien = zeilen.size() + spalten.size();
        int[] vorher = feld.clone();
        for (int r : zeilen) {
            for (int s = 0; s < GROESSE; s++) {
                feld[r * GROESSE + s] = 0;
            }
        }
        for (int s : spalten) {
            for (int r = 0; r < GROESSE; r++) {
                feld[r * GROESSE + s] = 0;
            }
        }
        int[] geleert = new int[GROESSE * GROESSE];
        for (int k = 0; k < feld.length; k++) {
            if (vorher[k] != 0 && feld[k] == 0) {
                geleert[k] = vorher[k];
            }
        }
        boolean leer = false;
        if (linien > 0) {
            combo++;
            zuegeOhneLeeren = 0;
            gewinn += 10 * linien * linien * combo;
            if (belegteFelder() == 0) {
                leer = true;
                gewinn += BONUS_LEER;
            }
        } else {
            zuegeOhneLeeren++;
            if (zuegeOhneLeeren >= 3) {
                combo = 0;
            }
        }
        punkte += gewinn;

        boolean neueRunde = false;
        if (angebot[0] == null && angebot[1] == null && angebot[2] == null) {
            neuesAngebot();
            neueRunde = true;
        }
        pruefeVorbei();
        return new Zug(i, zeile, spalte, zeilen, spalten, geleert, gewinn, combo, leer, neueRunde, vorbei);
    }

    /** Neues Spiel; der Rekord bleibt. */
    public void neuStarten() {
        if (punkte > rekord) {
            rekord = punkte; // ein abgebrochenes Spiel zählt auch für den Rekord
        }
        Arrays.fill(feld, 0);
        punkte = 0;
        combo = 0;
        zuegeOhneLeeren = 0;
        vorbei = false;
        neuerRekord = false;
        neuesAngebot();
    }

    private void pruefeVorbei() {
        for (int i = 0; i < 3; i++) {
            if (setzbar(i)) {
                return;
            }
        }
        vorbei = true;
        if (punkte > rekord) {
            rekord = punkte;
            neuerRekord = true;
        }
    }

    /**
     * Zieht drei neue Teile. Damit das Spiel fair bleibt, wird so lange neu gezogen (höchstens 30-mal),
     * bis mindestens ein Teil irgendwo passt.
     */
    private void neuesAngebot() {
        for (int versuch = 0; versuch < 30; versuch++) {
            for (int i = 0; i < 3; i++) {
                angebot[i] = new Teil(ziehen(), 1 + zufall.nextInt(FARBEN));
            }
            if (setzbar(0) || setzbar(1) || setzbar(2)) {
                return;
            }
        }
        // Notfall: ein einzelner Block passt fast immer
        Form punkt = Form.nachId("punkt");
        if (passtIrgendwo(punkt)) {
            angebot[0] = new Teil(punkt, 1 + zufall.nextInt(FARBEN));
        }
    }

    private Form ziehen() {
        int summe = 0;
        for (Form f : Form.ALLE) {
            summe += f.gewicht();
        }
        int x = zufall.nextInt(summe);
        for (Form f : Form.ALLE) {
            x -= f.gewicht();
            if (x < 0) {
                return f;
            }
        }
        return Form.ALLE.get(0);
    }

    private static List<List<Integer>> volleLinien(int[] f) {
        List<Integer> zeilen = new ArrayList<>();
        List<Integer> spalten = new ArrayList<>();
        for (int r = 0; r < GROESSE; r++) {
            boolean voll = true;
            for (int s = 0; s < GROESSE && voll; s++) {
                voll = f[r * GROESSE + s] != 0;
            }
            if (voll) {
                zeilen.add(r);
            }
        }
        for (int s = 0; s < GROESSE; s++) {
            boolean voll = true;
            for (int r = 0; r < GROESSE && voll; r++) {
                voll = f[r * GROESSE + s] != 0;
            }
            if (voll) {
                spalten.add(s);
            }
        }
        return List.of(zeilen, spalten);
    }

    // ------------------------------------------------------------------ Speichern

    public BlockBlastDaten speichern(BlockBlastDaten d) {
        d.rekord = Math.max(d.rekord, rekord);
        d.feld = feld.clone();
        d.angebotFormen = new String[3];
        d.angebotFarben = new int[3];
        for (int i = 0; i < 3; i++) {
            d.angebotFormen[i] = angebot[i] == null ? null : angebot[i].form().id();
            d.angebotFarben[i] = angebot[i] == null ? 0 : angebot[i].farbe();
        }
        d.punkte = punkte;
        d.combo = combo;
        d.zuegeOhneLeeren = zuegeOhneLeeren;
        d.vorbei = vorbei;
        return d;
    }

    /** Lädt einen gespeicherten Stand. Ungültige Daten werden ignoriert (neues Spiel). */
    public void laden(BlockBlastDaten d) {
        rekord = Math.max(0, d.rekord);
        if (d.feld == null || d.feld.length != GROESSE * GROESSE || d.angebotFormen == null
                || d.angebotFormen.length != 3 || d.angebotFarben == null || d.angebotFarben.length != 3) {
            neuStarten();
            return;
        }
        for (int k = 0; k < feld.length; k++) {
            int v = d.feld[k];
            feld[k] = v >= 0 && v <= FARBEN ? v : 0;
        }
        for (int i = 0; i < 3; i++) {
            Form f = d.angebotFormen[i] == null ? null : Form.nachId(d.angebotFormen[i]);
            int farbe = Math.max(1, Math.min(FARBEN, d.angebotFarben[i]));
            angebot[i] = f == null ? null : new Teil(f, farbe);
        }
        punkte = Math.max(0, d.punkte);
        combo = Math.max(0, d.combo);
        zuegeOhneLeeren = Math.max(0, d.zuegeOhneLeeren);
        vorbei = false;
        neuerRekord = false;
        if (angebot[0] == null && angebot[1] == null && angebot[2] == null) {
            neuesAngebot();
        }
        pruefeVorbei();
    }

    /** Nur für Tests: Feld direkt setzen. */
    void feldSetzen(int zeile, int spalte, int farbe) {
        feld[zeile * GROESSE + spalte] = farbe;
    }

    /** Nur für Tests: Angebot direkt setzen. */
    void angebotSetzen(int i, Teil t) {
        angebot[i] = t;
    }
}
