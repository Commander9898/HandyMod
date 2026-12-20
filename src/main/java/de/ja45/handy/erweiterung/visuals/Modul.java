package de.ja45.handy.erweiterung.visuals;

import java.util.List;

/** Ein Visuals-Modul (z. B. Jump Circles) mit seinen Einstellungen. */
public final class Modul {
    public enum Kategorie {
        EFFEKTE("Effekte", 0xFFBF5AF2),
        HUD("HUD", 0xFF0A84FF),
        HAND("Hand & Sicht", 0xFFFF9F0A),
        WELT("Welt", 0xFF30D158),
        SOUNDS("Sounds", 0xFFFF375F);

        public final String name;
        public final int farbe;

        Kategorie(String name, int farbe) {
            this.name = name;
            this.farbe = farbe;
        }
    }

    public final String id;
    public final String name;
    public final String beschreibung;
    public final Kategorie kategorie;
    public final boolean standardAn;
    public final boolean hud;
    public final List<Einstellung> einstellungen;

    public Modul(String id, String name, String beschreibung, Kategorie kategorie, boolean standardAn, boolean hud, Einstellung... e) {
        this.id = id;
        this.name = name;
        this.beschreibung = beschreibung;
        this.kategorie = kategorie;
        this.standardAn = standardAn;
        this.hud = hud;
        this.einstellungen = List.of(e);
    }

    public Einstellung einstellung(String eid) {
        for (Einstellung e : einstellungen) {
            if (e.id.equals(eid)) {
                return e;
            }
        }
        return null;
    }

    public boolean an() {
        return Visuals.an(id);
    }

    public double zahl(String eid) {
        Object v = Visuals.wert(this, eid);
        return v instanceof Number n ? n.doubleValue() : 0;
    }

    public float f(String eid) {
        return (float) zahl(eid);
    }

    public int ganz(String eid) {
        return (int) Math.round(zahl(eid));
    }

    public boolean schalter(String eid) {
        return Boolean.TRUE.equals(Visuals.wert(this, eid));
    }

    public int auswahl(String eid) {
        return ganz(eid);
    }

    public int farbe(String eid) {
        Object v = Visuals.wert(this, eid);
        int c = v instanceof Number n ? (int) n.longValue() : 0xFFFFFFFF;
        return c == Visuals.FARBE_THEMA ? Visuals.thema(0) : c == Visuals.FARBE_THEMA2 ? Visuals.thema(0.5f) : c;
    }
}
