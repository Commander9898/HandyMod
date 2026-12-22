package de.ja45.handy.erweiterung.werkzeuge.uhr;

import java.util.ArrayList;
import java.util.List;

/** uhr.json */
public final class UhrDaten {
    public int version = 1;
    public List<Wecker> wecker = new ArrayList<>();

    public UhrDaten pruefen() {
        if (wecker == null) {
            wecker = new ArrayList<>();
        }
        wecker.removeIf(w -> w == null || w.stunde < 0 || w.stunde > 23 || w.minute < 0 || w.minute > 59);
        for (Wecker w : wecker) {
            if (w.name == null) {
                w.name = "";
            }
        }
        return this;
    }
}
