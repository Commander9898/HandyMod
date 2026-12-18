package de.ja45.handy.erweiterung.ui;

import java.util.ArrayList;
import java.util.List;

/** startseite.json: Reihenfolge der Apps und ob die Widgets angezeigt werden. */
public final class StartseiteDaten {
    public int version = 1;
    public List<String> reihenfolge = new ArrayList<>();
    public boolean widgets = true;

    public StartseiteDaten pruefen() {
        if (reihenfolge == null) {
            reihenfolge = new ArrayList<>();
        }
        return this;
    }
}
