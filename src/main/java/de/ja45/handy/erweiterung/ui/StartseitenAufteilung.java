package de.ja45.handy.erweiterung.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Verteilt die Apps auf die Seiten des Startbildschirms (ohne Minecraft, damit es sich testen lässt). */
public final class StartseitenAufteilung {
    private StartseitenAufteilung() {
    }

    /**
     * Bringt die gespeicherten Seiten in Ordnung: nur vorhandene Apps, jede genau einmal, neue Apps hinten auf die
     * letzte Seite, volle Seiten laufen auf die nächste über. Leere Seiten fallen weg (die erste bleibt immer),
     * außer {@code leereBehalten} – das braucht der Bearbeiten-Modus, um Apps auf eine neue Seite zu legen.
     */
    public static List<List<String>> aufteilen(List<List<String>> gespeichert, List<String> vorhanden, int kapErste, int kapWeitere,
            boolean leereBehalten) {
        kapErste = Math.max(1, kapErste);
        kapWeitere = Math.max(1, kapWeitere);
        Set<String> da = new HashSet<>(vorhanden);
        Set<String> gesehen = new HashSet<>();
        List<List<String>> seiten = new ArrayList<>();
        for (List<String> s : gespeichert) {
            List<String> neu = new ArrayList<>();
            if (s != null) {
                for (String a : s) {
                    if (a != null && da.contains(a) && gesehen.add(a)) {
                        neu.add(a);
                    }
                }
            }
            seiten.add(neu);
        }
        if (seiten.isEmpty()) {
            seiten.add(new ArrayList<>());
        }
        for (String a : vorhanden) {
            if (gesehen.add(a)) {
                seiten.get(seiten.size() - 1).add(a);
            }
        }
        for (int i = 0; i < seiten.size(); i++) {
            int kap = i == 0 ? kapErste : kapWeitere;
            List<String> s = seiten.get(i);
            if (s.size() > kap) {
                List<String> rest = new ArrayList<>(s.subList(kap, s.size()));
                s.subList(kap, s.size()).clear();
                if (i + 1 >= seiten.size()) {
                    seiten.add(new ArrayList<>());
                }
                seiten.get(i + 1).addAll(0, rest);
            }
        }
        if (!leereBehalten) {
            for (int i = seiten.size() - 1; i >= 1; i--) {
                if (seiten.get(i).isEmpty()) {
                    seiten.remove(i);
                }
            }
        }
        return seiten;
    }

    /** App von ihrer Seite nehmen und auf Seite {@code seite} an Stelle {@code index} einfügen. */
    public static void verschieben(List<List<String>> seiten, String app, int seite, int index) {
        if (seite < 0) {
            return;
        }
        while (seiten.size() <= seite) {
            seiten.add(new ArrayList<>());
        }
        for (int i = 0; i < seiten.size(); i++) {
            int alt = seiten.get(i).indexOf(app);
            if (alt >= 0) {
                seiten.get(i).remove(alt);
                if (i == seite && alt < index) {
                    index--;
                }
            }
        }
        List<String> ziel = seiten.get(seite);
        ziel.add(Math.max(0, Math.min(index, ziel.size())), app);
    }

    /** Wo liegt die App? {seite, index} oder null. */
    public static int[] finden(List<List<String>> seiten, String app) {
        for (int i = 0; i < seiten.size(); i++) {
            int j = seiten.get(i).indexOf(app);
            if (j >= 0) {
                return new int[] {i, j};
            }
        }
        return null;
    }
}
