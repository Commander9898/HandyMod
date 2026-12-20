package de.ja45.handy.erweiterung.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StartseitenAufteilungTest {
    private static List<List<String>> seiten(List<?>... s) {
        List<List<String>> l = new ArrayList<>();
        for (List<?> x : s) {
            List<String> p = new ArrayList<>();
            for (Object o : x) {
                p.add((String) o);
            }
            l.add(p);
        }
        return l;
    }

    @Test
    void neueAppsHintenUndUeberlauf() {
        var r = StartseitenAufteilung.aufteilen(seiten(List.of("a", "b")), List.of("a", "b", "c", "d", "e"), 3, 4, false);
        assertEquals(List.of(List.of("a", "b", "c"), List.of("d", "e")), r);
    }

    @Test
    void entfernteAppsUndDoppelteFallenWeg() {
        var r = StartseitenAufteilung.aufteilen(seiten(List.of("a", "x", "b"), List.of("b", "c")), List.of("a", "b", "c"), 9, 9, false);
        assertEquals(List.of(List.of("a", "b"), List.of("c")), r);
    }

    @Test
    void leereSeitenNurBeimBearbeiten() {
        var gespeichert = seiten(List.of("a"), List.of(), List.of("b"), List.of());
        assertEquals(List.of(List.of("a"), List.of("b")), StartseitenAufteilung.aufteilen(gespeichert, List.of("a", "b"), 9, 9, false));
        assertEquals(4, StartseitenAufteilung.aufteilen(gespeichert, List.of("a", "b"), 9, 9, true).size());
    }

    @Test
    void verschiebenAufAndereSeite() {
        var s = seiten(List.of("a", "b", "c"), List.of("d"));
        StartseitenAufteilung.verschieben(s, "a", 1, 99);
        assertEquals(List.of(List.of("b", "c"), List.of("d", "a")), s);
        StartseitenAufteilung.verschieben(s, "a", 0, 0);
        assertEquals(List.of(List.of("a", "b", "c"), List.of("d")), s);
        StartseitenAufteilung.verschieben(s, "a", 0, 2); // innerhalb der Seite nach hinten
        assertEquals(List.of("b", "a", "c"), s.get(0));
        StartseitenAufteilung.verschieben(s, "b", 3, 0); // auf neue Seite
        assertEquals(4, s.size());
        assertArrayEquals(new int[] {3, 0}, StartseitenAufteilung.finden(s, "b"));
    }

    @Test
    void ersteSeiteBleibtAuchLeer() {
        assertEquals(List.of(List.of()), StartseitenAufteilung.aufteilen(new ArrayList<>(), List.of(), 3, 3, false));
    }
}
