package de.ja45.handy.erweiterung.test;

import de.ja45.handy.erweiterung.api.AddonAktion;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.AddonBau;
import de.ja45.handy.erweiterung.api.AddonGruppe;
import de.ja45.handy.erweiterung.api.AddonKategorie;
import de.ja45.handy.erweiterung.api.AddonModul;
import de.ja45.handy.erweiterung.api.AddonRegistrierung;
import de.ja45.handy.erweiterung.api.AddonSeite;
import de.ja45.handy.erweiterung.api.AddonTaste;
import de.ja45.handy.erweiterung.api.AddonWahl;
import de.ja45.handy.erweiterung.api.HandyAddon;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

/** Ein Addon mit jeder Art von Zeile, nur für den Test (Umgebungsvariable HANDY_NUR_ADDONS). */
public final class TestAddon implements HandyAddon {
    static final App APP = new App();

    // Werte, die der Test über die Oberfläche ändert
    static boolean schalter;
    static int zahl = 3;
    static double komma = 0.5;
    static String kurz = "Eins";
    static String lang = "Fach 1";
    static int farbe = 0x80FF453A;
    static boolean bunt;
    static AddonTaste taste = AddonTaste.KEINE;
    static String text = "Hallo";
    static Set<String> bloecke = new TreeSet<>(Set.of("minecraft:stone"));
    static int unten;
    static int geloescht;
    static int gedrueckt;

    @Override
    public void registrieren(AddonRegistrierung registrierung) {
        if (System.getenv("HANDY_NUR_ADDONS") != null) {
            registrierung.app(APP);
            registrierung.app(new Kaputt());
        }
    }

    static Modul modul(String id) {
        return APP.module.stream().filter(m -> m.id.equals(id)).findFirst().orElseThrow();
    }

    static final class Modul implements AddonModul {
        private final String id;
        private final String name;
        private final String beschreibung;
        private final Supplier<List<AddonGruppe>> gruppen;
        boolean an;
        boolean favorit;
        AddonTaste taste = AddonTaste.KEINE;
        int zurueckgesetzt;

        Modul(String id, String name, String beschreibung, Supplier<List<AddonGruppe>> gruppen) {
            this.id = id;
            this.name = name;
            this.beschreibung = beschreibung;
            this.gruppen = gruppen;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String beschreibung() {
            return beschreibung;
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
        public String status() {
            return an && id.equals("eins") ? "Läuft · 12 von 64" : "";
        }

        @Override
        public List<AddonGruppe> gruppen() {
            return gruppen.get();
        }

        @Override
        public void zuruecksetzen() {
            zurueckgesetzt++;
        }

        @Override
        public boolean hatTaste() {
            return id.equals("eins");
        }

        @Override
        public String taste() {
            return taste.keine() ? "" : (taste.maus() ? "Maus " : "Taste ") + taste.code();
        }

        @Override
        public void tasteSetzen(AddonTaste t) {
            taste = t;
        }

        @Override
        public boolean hatFavorit() {
            return id.equals("eins");
        }

        @Override
        public boolean favorit() {
            return favorit;
        }

        @Override
        public void favoritSetzen(boolean an) {
            favorit = an;
        }
    }

    static final class App implements AddonApp {
        String sperre = "";
        int profil;
        int gespeichert;
        final List<Modul> module = new ArrayList<>();

        App() {
            List<String> faecher = new ArrayList<>();
            for (int i = 1; i <= 12; i++) {
                faecher.add("Fach " + i);
            }
            module.add(new Modul("eins", "Regler und Wahl", "Zahlen, Schalter und Auswahl.", () -> List.of(AddonBau.gruppe("Werte",
                    AddonBau.schalter("schalter", "Schalter", "Eine Erklärung zum Schalter, die über mehrere Zeilen geht.", () -> schalter,
                            an -> schalter = an),
                    AddonBau.zahl("zahl", "Zahl", "", () -> zahl, v -> zahl = v, 0, 1000, 0, 10, false).standard(() -> zahl = 3),
                    AddonBau.kommazahl("komma", "Erst am Ende", "", () -> komma, v -> komma = v, 0, 1, 0, 1, 2, true),
                    AddonBau.auswahl("kurz", "Wenige", "", () -> List.of("Eins", "Zwei", "Drei"), () -> kurz, w -> kurz = w),
                    AddonBau.auswahl("lang", "Viele", "", () -> faecher, () -> lang, w -> lang = w)))));
            module.add(new Modul("zwei", "Farbe und Text", "", () -> List.of(AddonBau.gruppe("Mehr",
                    AddonBau.farbe("farbe", "Farbe", "", () -> farbe, f -> farbe = f, () -> bunt, an -> bunt = an).standard(() -> farbe = 0xFFFFFFFF),
                    AddonBau.taste("taste", "Kurztaste", "", () -> taste.keine() ? "" : "Taste " + taste.code(), t -> taste = t),
                    AddonBau.text("text", "Kein x erlaubt", "", "Alles außer x", () -> text, t -> {
                        boolean ok = !t.contains("x");
                        text = ok ? t : text;
                        return ok;
                    }),
                    AddonBau.liste("liste", "Blöcke", "", false, () -> bloecke.size() + " Blöcke", () -> List.of(
                            new AddonWahl("minecraft:stone", "Stein", "minecraft:stone"), new AddonWahl("minecraft:chest", "Truhe", "minecraft:chest"),
                            new AddonWahl("minecraft:oak_log", "Eichenstamm", "minecraft:oak_log"), new AddonWahl("minecraft:tnt", "TNT", "minecraft:tnt"),
                            new AddonWahl("minecraft:glass", "Glas", "minecraft:glass"), new AddonWahl("minecraft:furnace", "Ofen", "minecraft:furnace"),
                            new AddonWahl("minecraft:zombie", "Zombie", "minecraft:zombie_spawn_egg"), new AddonWahl("minecraft:air", "Luft", "gibts:nicht"),
                            new AddonWahl("minecraft:ladder", "Leiter", "minecraft:ladder"), new AddonWahl("minecraft:torch", "Fackel", "minecraft:torch")),
                            () -> bloecke, ids -> bloecke = new TreeSet<>(ids)).standard(() -> bloecke = new TreeSet<>(Set.of("minecraft:stone")))))));
            module.add(new Modul("drei", "Unterseite und Knopf", "", () -> List.of(AddonBau.gruppe("",
                    AddonBau.seite("seite", "Unterseite", "Steht oben auf der Unterseite.", () -> String.valueOf(unten), () -> List.of(AddonBau.gruppe("Darunter",
                            AddonBau.zahl("unten", "Tiefer Wert", "", () -> unten, v -> unten = v, 0, 9),
                            AddonBau.aktion("weg", "Löschen", "", true, true, () -> {
                                geloescht++;
                                return "Gelöscht.";
                            })))),
                    AddonBau.aktion("knopf", "Knopf", "", () -> "Gedrückt: " + ++gedrueckt),
                    AddonBau.aktion("kaputt", "Kaputter Knopf", "", () -> {
                        throw new IllegalStateException("Absicht");
                    }),
                    AddonBau.info("info", "Stand", () -> "gut"),
                    AddonBau.info("lang", "Langer Stand", () -> "Dieser Text passt nicht in eine Zeile und bricht deshalb um.")))));
            for (int i = 1; i <= 12; i++) {
                module.add(new Modul("viel" + i, "Modul " + i, "Nummer " + i, List::of));
            }
        }

        @Override
        public String id() {
            return "testaddon";
        }

        @Override
        public String name() {
            return "Testaddon";
        }

        @Override
        public String kurzbeschreibung() {
            return "Jede Art von Zeile";
        }

        @Override
        public String beschreibung() {
            return "Nur für den Test.";
        }

        @Override
        public String symbol() {
            return "app_testaddon";
        }

        @Override
        public String version() {
            return "1.0";
        }

        @Override
        public int farbe() {
            return 0xFFBF5AF2;
        }

        @Override
        public String sperre() {
            return sperre;
        }

        @Override
        public AddonAktion entsperren() {
            return AddonBau.knopf("Anmelden", false, () -> {
                sperre = "";
                return null;
            });
        }

        @Override
        public List<AddonKategorie> kategorien() {
            return List.of(kategorie("Arten", module.subList(0, 3)), kategorie("Viele", module.subList(3, module.size())));
        }

        private static AddonKategorie kategorie(String name, List<Modul> l) {
            return new AddonKategorie() {
                @Override
                public String name() {
                    return name;
                }

                @Override
                public List<AddonModul> module() {
                    return List.copyOf(l);
                }
            };
        }

        @Override
        public List<AddonAktion> aktionen() {
            return List.of(AddonBau.knopf("Zählen", false, () -> "Gedrückt: " + ++gedrueckt), AddonBau.knopf("Alles aus", true, () -> {
                module.forEach(m -> m.an = false);
                return "Alles ist aus.";
            }));
        }

        @Override
        public List<AddonSeite> seiten() {
            return List.of(new AddonSeite() {
                @Override
                public String name() {
                    return "Freunde";
                }

                @Override
                public String wert() {
                    return "2";
                }

                @Override
                public List<AddonGruppe> gruppen() {
                    return List.of(AddonBau.gruppe("Liste", AddonBau.info("a", "Alex", () -> "da"), AddonBau.info("b", "Steve", () -> "weg")));
                }
            });
        }

        @Override
        public List<String> profile() {
            return List.of("Standard", "PvP");
        }

        @Override
        public int aktivesProfil() {
            return profil;
        }

        @Override
        public void profilWechseln(int nummer) {
            profil = nummer;
        }

        @Override
        public void speichern() {
            gespeichert++;
        }
    }

    /** Wirft überall Fehler: Darf das Handy nicht abstürzen lassen. */
    private static final class Kaputt implements AddonApp {
        @Override
        public String id() {
            return "kaputt";
        }

        @Override
        public String name() {
            return "Kaputt";
        }

        @Override
        public String kurzbeschreibung() {
            return "Wirft Fehler";
        }

        @Override
        public String beschreibung() {
            return "Nur für den Test.";
        }

        @Override
        public String symbol() {
            return "app_kaputt"; // ohne Bild
        }

        @Override
        public String version() {
            return "1.0";
        }

        @Override
        public List<AddonKategorie> kategorien() {
            throw new NoClassDefFoundError("gibts/nicht");
        }
    }
}
