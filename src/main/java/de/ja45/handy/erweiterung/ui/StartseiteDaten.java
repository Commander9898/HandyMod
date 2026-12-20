package de.ja45.handy.erweiterung.ui;

import java.util.ArrayList;
import java.util.List;

/** startseite.json: Seiten des Startbildschirms mit ihren Apps und ob die Widgets angezeigt werden. */
public final class StartseiteDaten {
    public int version = 2;
    /** Alte Reihenfolge (bis 0.9.3) – wird beim ersten Start in {@link #seiten} übernommen. */
    public List<String> reihenfolge = new ArrayList<>();
    /** Seiten von links nach rechts, je eine Liste von App-Symbolen in Reihenfolge. */
    public List<List<String>> seiten = new ArrayList<>();
    public boolean widgets = true;

    public StartseiteDaten pruefen() {
        if (reihenfolge == null) {
            reihenfolge = new ArrayList<>();
        }
        if (seiten == null) {
            seiten = new ArrayList<>();
        }
        seiten.removeIf(java.util.Objects::isNull);
        if (seiten.isEmpty() && !reihenfolge.isEmpty()) {
            seiten.add(new ArrayList<>(reihenfolge));
        }
        return this;
    }
}
