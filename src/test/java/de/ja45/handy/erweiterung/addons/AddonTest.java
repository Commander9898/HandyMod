package de.ja45.handy.erweiterung.addons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonBau;
import de.ja45.handy.erweiterung.api.AddonEinstellung;
import de.ja45.handy.erweiterung.api.AddonGruppe;
import de.ja45.handy.erweiterung.api.AddonKategorie;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.api.AddonTaste;
import de.ja45.handy.erweiterung.api.AddonWahl;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AddonTest {
    private static final class Modul implements AddonModul {
        final String name;
        final String text;
        boolean an;
        boolean favorit;

        Modul(String name, String text) {
            this.name = name;
            this.text = text;
        }

        @Override
        public String id() {
            return name.toLowerCase().replace(' ', '-');
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String beschreibung() {
            return text;
        }

        @Override
        public boolean an() {
            return an;
        }

        @Override
        public void umschalten() {
            an = !an;
        }

        @Override
        public List<AddonGruppe> gruppen() {
            return List.of();
        }

        @Override
        public void zuruecksetzen() {
        }

        @Override
        public boolean hatFavorit() {
            return true;
        }

        @Override
        public boolean favorit() {
            return favorit;
        }
    }

    private static class App implements AddonApp {
        final String id;
        final List<AddonModul> module;
        int gespeichert;
        String sperre = "";

        App(String id, AddonModul... module) {
            this.id = id;
            this.module = List.of(module);
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String name() {
            return "Test";
        }

        @Override
        public String kurzbeschreibung() {
            return "";
        }

        @Override
        public String beschreibung() {
            return "";
        }

        @Override
        public String symbol() {
            return "app_test";
        }

        @Override
        public String version() {
            return "1";
        }

        @Override
        public String sperre() {
            return sperre;
        }

        @Override
        public List<AddonKategorie> kategorien() {
            return List.of(new AddonKategorie() {
                @Override
                public String name() {
                    return "Alle";
                }

                @Override
                public List<AddonModul> module() {
                    return module;
                }
            });
        }

        @Override
        public void speichern() {
            gespeichert++;
        }
    }

    @Test
    void aktiveUndFavoriten() {
        Modul b = new Modul("Beta", "");
        Modul a = new Modul("Alpha", "");
        Modul c = new Modul("Gamma", "");
        App app = new App("test", b, a, c);
        b.an = true;
        a.an = true;
        b.favorit = true;
        c.favorit = true;
        assertEquals(List.of(a, b), AddonLogik.aktive(app), "nach Namen sortiert");
        assertEquals(List.of(b, c), AddonLogik.favoriten(app));
        assertEquals(c, AddonLogik.modul(app, "gamma"));
        assertNull(AddonLogik.modul(app, "nix"));
    }

    @Test
    void suche() {
        Modul fb = new Modul("Full Bright", "Macht alles hell");
        Modul zoom = new Modul("Zoom", "Vergrößert das Bild");
        App app = new App("test", fb, zoom);
        assertEquals(List.of(fb), AddonLogik.suchen(app, "fullbright", false, 5));
        assertEquals(List.of(fb), AddonLogik.suchen(app, "full-br", false, 5));
        assertEquals(List.of(zoom), AddonLogik.suchen(app, "vergrossert", true, 5));
        assertTrue(AddonLogik.suchen(app, "vergrossert", false, 5).isEmpty());
    }

    @Test
    void sperre() {
        App app = new App("test");
        assertFalse(AddonLogik.gesperrt(app));
        app.sperre = "Bitte anmelden";
        assertTrue(AddonLogik.gesperrt(app));
        app.sperre = null;
        assertFalse(AddonLogik.gesperrt(app));
    }

    @Test
    void listeFiltern() {
        AddonWahl stein = new AddonWahl("minecraft:stone", "Stein", "minecraft:stone");
        AddonWahl truhe = new AddonWahl("minecraft:chest", "Truhe", "minecraft:chest");
        List<AddonWahl> alle = List.of(stein, truhe);
        assertEquals(alle, AddonLogik.filtern(alle, "", Set.of(), false));
        assertEquals(List.of(stein), AddonLogik.filtern(alle, "STEI", Set.of(), false));
        assertEquals(List.of(truhe), AddonLogik.filtern(alle, "chest", Set.of(), false));
        List<AddonWahl> g = AddonLogik.filtern(alle, "", Set.of("minecraft:chest", "andere:weg"), true);
        assertEquals(List.of("minecraft:chest", "andere:weg"), g.stream().map(AddonWahl::id).toList(), "Unbekanntes bleibt abwählbar");
        assertEquals(List.of(truhe), AddonLogik.filtern(alle, "tru", Set.of("minecraft:chest", "andere:weg"), true));
    }

    @Test
    void antippen() {
        assertEquals(Set.of("a", "b"), AddonLogik.getippt(Set.of("a"), "b", false));
        assertEquals(Set.of(), AddonLogik.getippt(Set.of("a"), "a", false));
        assertEquals(Set.of("b"), AddonLogik.getippt(Set.of("a"), "b", true));
        assertEquals(Set.of("a"), AddonLogik.getippt(Set.of("a"), "a", true));
    }

    @Test
    void regler() {
        int[] z = {5};
        double[] d = {1};
        AddonEinstellung ganz = AddonBau.zahl("z", "Zahl", "", () -> z[0], v -> z[0] = v, 0, 1000, 0, 10, false);
        assertEquals(5, AddonLogik.reglerWert(ganz, 0.5));
        assertEquals(10, AddonLogik.reglerWert(ganz, 7));
        assertTrue(ganz.textSetzen("250"));
        assertEquals(250, z[0], "eintippen geht über den Regler hinaus");
        assertTrue(ganz.setzen(5000));
        assertEquals(1000, z[0], "aber nicht über die Grenze");
        assertFalse(ganz.textSetzen("viel"));
        assertFalse(ganz.setzen("5"));
        AddonEinstellung komma = AddonBau.kommazahl("d", "Zahl", "", () -> d[0], v -> d[0] = v, 0, 1, 2);
        assertEquals(0.33, AddonLogik.reglerWert(komma, 0.3333));
        assertTrue(komma.textSetzen("0,5"));
        assertEquals("0,5", AddonLogik.zahlText(komma, komma.wert()));
        assertEquals("0", AddonLogik.zahlText(komma, 0.0));
        assertEquals("10", AddonLogik.zahlText(komma, 10.0));
        assertEquals("100", AddonLogik.zahlText(ganz, 100));
        assertFalse(komma.textSetzen("NaN"));
        assertFalse(komma.setzen(Double.NaN));
    }

    @Test
    void farben() {
        assertEquals("#FF8000", AddonBau.farbText(0xFFFF8000));
        assertEquals("#FF800080", AddonBau.farbText(0x80FF8000));
        assertEquals(0xFFFF8000, AddonBau.farbeLesen("ff8000"));
        assertEquals(0x80FF8000, AddonBau.farbeLesen(" #FF800080 "));
        assertEquals(0xFF0A141E, AddonBau.farbeLesen("10 20 30"));
        assertEquals(0x280A141E, AddonBau.farbeLesen("10, 20, 30, 40"));
        for (String falsch : new String[] {"", "#12", "300 0 0", "1 2", "1 2 3 4 5", "rot", null}) {
            assertNull(AddonBau.farbeLesen(falsch), "„" + falsch + "“");
        }
    }

    @Test
    void zeilen() {
        List<String> gesetzt = new ArrayList<>();
        AddonEinstellung wahl = AddonBau.auswahl("w", "Wahl", "", () -> List.of("A", "B"), () -> "A", gesetzt::add);
        assertTrue(wahl.setzen("B"));
        assertFalse(wahl.setzen("C"));
        assertEquals(List.of("B"), gesetzt);
        AddonTaste[] t = new AddonTaste[1];
        AddonEinstellung taste = AddonBau.taste("t", "Taste", "", () -> "", x -> t[0] = x);
        assertTrue(taste.setzen(new AddonTaste(true, 3, 0)));
        assertEquals(3, t[0].code());
        assertFalse(taste.setzen(75));
        assertTrue(AddonTaste.KEINE.keine());
        boolean[] sichtbar = {false};
        AddonEinstellung s = AddonBau.schalter("s", "Schalter", null, () -> true, an -> {
        }).sichtbarWenn(() -> sichtbar[0]);
        assertFalse(s.sichtbar());
        sichtbar[0] = true;
        assertTrue(s.sichtbar());
        assertEquals("", s.beschreibung());
        AddonGruppe g = AddonBau.gruppe("G", s, taste);
        assertEquals(List.of(s, taste), g.einstellungen());
    }

    @Test
    void eintragenUndSpeichern() {
        App app = new App("gut");
        List<String> ids = new ArrayList<>();
        AddonApps.registrieren("Mod", r -> r.app(app), (a, seite) -> {
            ids.add(a.id());
            assertEquals(AddonApps.KATEGORIE, a.kategorie());
            assertTrue(a.einmalInstallieren());
            assertTrue(a.beschreibung().contains("Mod „Mod“"));
        });
        assertEquals(List.of("gut"), ids);
        assertTrue(AddonApps.apps().contains(app));
        assertThrows(IllegalArgumentException.class, () -> AddonApps.registrieren("Mod", r -> r.app(new App("Nicht Gut")), (a, seite) -> { }));

        AddonApps.geaendert(app);
        AddonApps.speichern(System.currentTimeMillis() - 1000);
        assertEquals(0, app.gespeichert, "noch keine Sekunde her");
        AddonApps.speichern(Long.MAX_VALUE);
        AddonApps.speichern(Long.MAX_VALUE);
        assertEquals(1, app.gespeichert, "nur einmal je Änderung");
    }
}
