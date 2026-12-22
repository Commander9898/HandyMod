package de.ja45.handy.erweiterung.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Fertige Zeilen für Addon-Seiten, damit ein Addon nicht für jede Einstellung eine eigene Klasse braucht:
 * <pre>
 * AddonBau.gruppe("Anzeige",
 *     AddonBau.schalter("hud", "Im Bild anzeigen", "", () -> hud, an -> hud = an),
 *     AddonBau.zahl("groesse", "Größe", "", () -> groesse, v -> groesse = v, 1, 10).sichtbarWenn(() -> hud));
 * </pre>
 */
public final class AddonBau {
    private AddonBau() {
    }

    /** Eine Zeile, die man noch ergänzen kann. */
    public abstract static class Zeile implements AddonEinstellung {
        private final Art art;
        private final String id;
        private final String name;
        private final String beschreibung;
        private BooleanSupplier sichtbar = () -> true;
        private Runnable standard = () -> {
        };

        protected Zeile(Art art, String id, String name, String beschreibung) {
            this.art = art;
            this.id = id;
            this.name = name;
            this.beschreibung = beschreibung == null ? "" : beschreibung;
        }

        /** Nur anzeigen, solange die Bedingung stimmt. */
        public Zeile sichtbarWenn(BooleanSupplier bedingung) {
            sichtbar = bedingung;
            return this;
        }

        /** Was „Standard“ macht. */
        public Zeile standard(Runnable zuruecksetzen) {
            standard = zuruecksetzen;
            return this;
        }

        @Override
        public Art art() {
            return art;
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
        public boolean sichtbar() {
            return sichtbar.getAsBoolean();
        }

        @Override
        public void zuruecksetzen() {
            standard.run();
        }
    }

    public static AddonGruppe gruppe(String name, AddonEinstellung... zeilen) {
        return gruppe(name, List.of(zeilen));
    }

    public static AddonGruppe gruppe(String name, List<? extends AddonEinstellung> zeilen) {
        List<AddonEinstellung> l = List.copyOf(zeilen);
        return new AddonGruppe() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public List<AddonEinstellung> einstellungen() {
                return l;
            }
        };
    }

    public static Zeile schalter(String id, String name, String beschreibung, BooleanSupplier lesen, Consumer<Boolean> setzen) {
        return new Zeile(AddonEinstellung.Art.SCHALTER, id, name, beschreibung) {
            @Override
            public Object wert() {
                return lesen.getAsBoolean();
            }

            @Override
            public boolean setzen(Object wert) {
                if (!(wert instanceof Boolean an)) {
                    return false;
                }
                setzen.accept(an);
                return true;
            }
        };
    }

    public static Zeile zahl(String id, String name, String beschreibung, IntSupplier lesen, IntConsumer setzen, int min, int max) {
        return zahl(id, name, beschreibung, lesen, setzen, min, max, min, max, false);
    }

    /** Ganze Zahl; der Regler geht von {@code reglerMin} bis {@code reglerMax}, eintippen kann man alles von min bis max. */
    public static Zeile zahl(String id, String name, String beschreibung, IntSupplier lesen, IntConsumer setzen, int min, int max,
            int reglerMin, int reglerMax, boolean erstBeimLoslassen) {
        return new Zeile(AddonEinstellung.Art.ZAHL, id, name, beschreibung) {
            @Override
            public Object wert() {
                return lesen.getAsInt();
            }

            @Override
            public boolean setzen(Object wert) {
                if (!(wert instanceof Number n)) {
                    return false;
                }
                setzen.accept((int) Math.max(min, Math.min(max, n.longValue())));
                return true;
            }

            @Override
            public boolean textSetzen(String text) {
                Double d = zahlLesen(text);
                return d != null && setzen(Math.round(d));
            }

            @Override
            public double min() {
                return min;
            }

            @Override
            public double max() {
                return max;
            }

            @Override
            public double reglerMin() {
                return Math.max(min, reglerMin);
            }

            @Override
            public double reglerMax() {
                return Math.min(max, reglerMax);
            }

            @Override
            public boolean erstBeimLoslassen() {
                return erstBeimLoslassen;
            }
        };
    }

    public static Zeile kommazahl(String id, String name, String beschreibung, DoubleSupplier lesen, DoubleConsumer setzen, double min,
            double max, int nachkomma) {
        return kommazahl(id, name, beschreibung, lesen, setzen, min, max, min, max, nachkomma, false);
    }

    public static Zeile kommazahl(String id, String name, String beschreibung, DoubleSupplier lesen, DoubleConsumer setzen, double min,
            double max, double reglerMin, double reglerMax, int nachkomma, boolean erstBeimLoslassen) {
        return new Zeile(AddonEinstellung.Art.KOMMAZAHL, id, name, beschreibung) {
            @Override
            public Object wert() {
                return lesen.getAsDouble();
            }

            @Override
            public boolean setzen(Object wert) {
                if (!(wert instanceof Number n) || Double.isNaN(n.doubleValue())) {
                    return false;
                }
                setzen.accept(Math.max(min, Math.min(max, n.doubleValue())));
                return true;
            }

            @Override
            public boolean textSetzen(String text) {
                Double d = zahlLesen(text);
                return d != null && setzen(d);
            }

            @Override
            public double min() {
                return min;
            }

            @Override
            public double max() {
                return max;
            }

            @Override
            public double reglerMin() {
                return Math.max(min, reglerMin);
            }

            @Override
            public double reglerMax() {
                return Math.min(max, reglerMax);
            }

            @Override
            public int nachkomma() {
                return nachkomma;
            }

            @Override
            public boolean erstBeimLoslassen() {
                return erstBeimLoslassen;
            }
        };
    }

    public static Zeile auswahl(String id, String name, String beschreibung, Supplier<List<String>> optionen, Supplier<String> lesen,
            Consumer<String> setzen) {
        return new Zeile(AddonEinstellung.Art.AUSWAHL, id, name, beschreibung) {
            @Override
            public Object wert() {
                return lesen.get();
            }

            @Override
            public boolean setzen(Object wert) {
                if (!(wert instanceof String s) || !optionen().contains(s)) {
                    return false;
                }
                setzen.accept(s);
                return true;
            }

            @Override
            public boolean textSetzen(String text) {
                return setzen(text);
            }

            @Override
            public List<String> optionen() {
                return optionen.get();
            }
        };
    }

    public static Zeile farbe(String id, String name, String beschreibung, IntSupplier lesen, IntConsumer setzen) {
        return farbe(id, name, beschreibung, lesen, setzen, null, null);
    }

    /** Farbe, die auf Wunsch auch durch alle Farbtöne läuft ({@code regenbogen}). */
    public static Zeile farbe(String id, String name, String beschreibung, IntSupplier lesen, IntConsumer setzen,
            BooleanSupplier regenbogen, Consumer<Boolean> regenbogenSetzen) {
        return new Zeile(AddonEinstellung.Art.FARBE, id, name, beschreibung) {
            @Override
            public Object wert() {
                return lesen.getAsInt();
            }

            @Override
            public boolean setzen(Object wert) {
                if (!(wert instanceof Number n)) {
                    return false;
                }
                setzen.accept(n.intValue());
                return true;
            }

            @Override
            public String text() {
                return farbText(lesen.getAsInt());
            }

            @Override
            public boolean textSetzen(String text) {
                Integer f = farbeLesen(text);
                return f != null && setzen(f);
            }

            @Override
            public String textHinweis() {
                return "#RRGGBB oder #RRGGBBAA";
            }

            @Override
            public boolean hatRegenbogen() {
                return regenbogen != null;
            }

            @Override
            public boolean regenbogen() {
                return regenbogen != null && regenbogen.getAsBoolean();
            }

            @Override
            public void regenbogenSetzen(boolean an) {
                if (regenbogenSetzen != null) {
                    regenbogenSetzen.accept(an);
                }
            }
        };
    }

    public static Zeile taste(String id, String name, String beschreibung, Supplier<String> anzeige, Consumer<AddonTaste> setzen) {
        return new Zeile(AddonEinstellung.Art.TASTE, id, name, beschreibung) {
            @Override
            public String text() {
                return anzeige.get();
            }

            @Override
            public boolean setzen(Object wert) {
                if (!(wert instanceof AddonTaste t)) {
                    return false;
                }
                setzen.accept(t);
                return true;
            }
        };
    }

    /** Freier Text. {@code setzen} liefert false, wenn der Text nicht passt; {@code hinweis} erklärt dann, wie er aussehen muss. */
    public static Zeile text(String id, String name, String beschreibung, String hinweis, Supplier<String> lesen, Predicate<String> setzen) {
        return new Zeile(AddonEinstellung.Art.TEXT, id, name, beschreibung) {
            @Override
            public String text() {
                return lesen.get();
            }

            @Override
            public boolean textSetzen(String text) {
                return setzen.test(text);
            }

            @Override
            public String textHinweis() {
                return hinweis == null ? "" : hinweis;
            }
        };
    }

    /** Feld, das immer leer anfängt, um etwas hinzuzufügen (z. B. einen Namen). */
    public static Zeile eingabe(String id, String name, String beschreibung, String hinweis, Predicate<String> hinzufuegen) {
        return new Zeile(AddonEinstellung.Art.TEXT, id, name, beschreibung) {
            @Override
            public String text() {
                return "";
            }

            @Override
            public String leer() {
                return "+";
            }

            @Override
            public boolean textSetzen(String text) {
                return !text.isBlank() && hinzufuegen.test(text.strip());
            }

            @Override
            public String textHinweis() {
                return hinweis == null ? "" : hinweis;
            }
        };
    }

    /** Auswahl aus einer langen Liste. {@code anzeige} ist der Text rechts in der Zeile (z. B. „3 Blöcke“). */
    public static Zeile liste(String id, String name, String beschreibung, boolean einzeln, Supplier<String> anzeige,
            Supplier<List<AddonWahl>> moegliche, Supplier<Set<String>> lesen, Consumer<Set<String>> setzen) {
        return new Zeile(AddonEinstellung.Art.LISTE, id, name, beschreibung) {
            @Override
            public String text() {
                return anzeige.get();
            }

            @Override
            public boolean einzeln() {
                return einzeln;
            }

            @Override
            public List<AddonWahl> moegliche() {
                return moegliche.get();
            }

            @Override
            public Set<String> gewaehlte() {
                return lesen.get();
            }

            @Override
            public void waehlen(Set<String> ids) {
                setzen.accept(ids);
            }
        };
    }

    /** Öffnet eine eigene Seite. {@code anzeige} ist der Text rechts in der Zeile. */
    public static Zeile seite(String id, String name, String beschreibung, Supplier<String> anzeige, Supplier<List<AddonGruppe>> inhalt) {
        return new Zeile(AddonEinstellung.Art.SEITE, id, name, beschreibung) {
            @Override
            public String text() {
                return anzeige.get();
            }

            @Override
            public List<AddonGruppe> inhalt() {
                return inhalt.get();
            }
        };
    }

    /** Knopf. {@code aktion} liefert eine kurze Meldung oder null. */
    public static Zeile aktion(String id, String name, String beschreibung, Supplier<String> aktion) {
        return aktion(id, name, beschreibung, false, false, aktion);
    }

    /** Knopf, der auf Wunsch nachfragt und danach die Seite schließt (z. B. „Löschen“). */
    public static Zeile aktion(String id, String name, String beschreibung, boolean nachfragen, boolean schliesst, Supplier<String> aktion) {
        return new Zeile(AddonEinstellung.Art.AKTION, id, name, beschreibung) {
            @Override
            public boolean nachfragen() {
                return nachfragen;
            }

            @Override
            public boolean schliesst() {
                return schliesst;
            }

            @Override
            public String ausfuehren() {
                return aktion.get();
            }
        };
    }

    public static Zeile info(String id, String name, Supplier<String> text) {
        return new Zeile(AddonEinstellung.Art.INFO, id, name, "") {
            @Override
            public String text() {
                return text.get();
            }
        };
    }

    /** Knopf für die Startseite ({@link AddonApp#aktionen()}). */
    public static AddonAktion knopf(String name, boolean nachfragen, Supplier<String> aktion) {
        return new AddonAktion() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public boolean nachfragen() {
                return nachfragen;
            }

            @Override
            public String ausfuehren() {
                return aktion.get();
            }
        };
    }

    // ---------------------------------------------------------------- Texte lesen und schreiben

    /** „3“, „2,5“ oder „2.5“; null, wenn es keine Zahl ist. */
    public static Double zahlLesen(String text) {
        try {
            double d = Double.parseDouble(text.strip().replace(',', '.'));
            return Double.isNaN(d) || Double.isInfinite(d) ? null : d;
        } catch (NumberFormatException | NullPointerException e) {
            return null;
        }
    }

    /** ARGB als „#RRGGBB“, mit Deckkraft als „#RRGGBBAA“. */
    public static String farbText(int argb) {
        int a = argb >>> 24;
        String rgb = String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
        return a == 255 ? rgb : rgb + String.format(Locale.ROOT, "%02X", a);
    }

    /** Liest „#RRGGBB“, „#RRGGBBAA“ (das # darf fehlen) oder „R G B“ bzw. „R G B A“; null, wenn es keine Farbe ist. */
    public static Integer farbeLesen(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        String h = t.startsWith("#") ? t.substring(1) : t;
        if (h.matches("[0-9A-Fa-f]{6}")) {
            return 0xFF000000 | Integer.parseInt(h, 16);
        }
        if (h.matches("[0-9A-Fa-f]{8}")) {
            long v = Long.parseLong(h, 16);
            return (int) ((v & 0xFF) << 24 | v >> 8);
        }
        List<Integer> teile = new ArrayList<>();
        for (String s : t.split("[\\s,;]+")) {
            if (!s.matches("[0-9]{1,3}") || Integer.parseInt(s) > 255) {
                return null;
            }
            teile.add(Integer.parseInt(s));
        }
        if (teile.size() != 3 && teile.size() != 4) {
            return null;
        }
        int a = teile.size() == 4 ? teile.get(3) : 255;
        return a << 24 | teile.get(0) << 16 | teile.get(1) << 8 | teile.get(2);
    }
}
