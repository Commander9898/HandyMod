package de.ja45.handy.erweiterung.ui;

import de.ja45.handy.erweiterung.mixin.HandyAnzeigeZugriff;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Zuletzt benutzte Apps (wie die App-Übersicht beim echten Handy): Wer eine App verlässt (Home, andere App,
 * App-Übersicht), dessen Seiten werden mit ihrem Zustand gemerkt und lassen sich wieder genau so öffnen.
 */
public final class AppWechsel {
    public static final int MAX = 8;

    /** Eine geöffnete App: ihre Seiten von unten nach oben (ohne Startbildschirm). */
    public static final class Eintrag {
        public final String symbol;
        public final String name;
        final List<Seite> stapel;

        Eintrag(String symbol, String name, List<Seite> stapel) {
            this.symbol = symbol;
            this.name = name;
            this.stapel = stapel;
        }

        public Seite oben() {
            return stapel.get(stapel.size() - 1);
        }

        public Seite wurzel() {
            return stapel.get(0);
        }
    }

    private static final List<Eintrag> LISTE = new ArrayList<>();
    /** Welche App gehört zu welcher Start-Seite (gelernt beim Öffnen vom Startbildschirm). */
    private static final Map<Seite, StartSeite.App> WURZELN = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Class<?>, StartSeite.App> KLASSEN = new java.util.concurrent.ConcurrentHashMap<>();

    private AppWechsel() {
    }

    public static List<Eintrag> liste() {
        return Collections.unmodifiableList(LISTE);
    }

    public static void appGeoeffnet(StartSeite.App app, Seite seite) {
        if (app != null && seite != null) {
            WURZELN.put(seite, app);
            KLASSEN.put(seite.getClass(), app);
        }
    }

    @SuppressWarnings("unchecked")
    private static Deque<Seite> stapel(HandyAnzeige a) {
        return ((HandyAnzeigeZugriff) (Object) a).handyErweiterung$stapel();
    }

    /** Die gerade offene App merken (vor Home, App-Wechsel oder der App-Übersicht). */
    public static void merken(HandyAnzeige a) {
        try {
            Deque<Seite> d = stapel(a);
            if (d == null || d.isEmpty()) {
                return;
            }
            List<Seite> unten = new ArrayList<>(d);
            Collections.reverse(unten); // Deque.push legt oben an – wir wollen unten zuerst
            while (!unten.isEmpty() && (unten.get(0) instanceof StartSeite || unten.get(0) instanceof SuchSeite)) {
                unten.remove(0);
            }
            if (unten.isEmpty() || unten.get(0) instanceof AppWechslerSeite || unten.get(unten.size() - 1) instanceof AppWechslerSeite) {
                return;
            }
            Seite wurzel = unten.get(0);
            StartSeite.App app = WURZELN.get(wurzel);
            if (app == null) {
                app = KLASSEN.get(wurzel.getClass());
            }
            if (app == null) {
                app = nachPaket(wurzel.getClass());
            }
            String symbol = app == null ? null : app.symbol();
            String name = app == null ? "App" : app.name();
            LISTE.removeIf(e -> e.wurzel() == wurzel || (symbol != null && symbol.equals(e.symbol)));
            LISTE.add(0, new Eintrag(symbol, name, unten));
            while (LISTE.size() > MAX) {
                LISTE.remove(LISTE.size() - 1);
            }
        } catch (RuntimeException e) {
            // die App-Übersicht darf nie das Handy stören
        }
    }

    /** Direkt geöffnete Seite (Mitteilung, Suche): Zu welcher App sie gehört, verrät ihr Paket, z. B. werkzeuge.karte → Karte. */
    private static StartSeite.App nachPaket(Class<?> seite) {
        String symbol = symbolVon(seite.getName());
        return symbol == null ? null : NeueStartSeite.sortiert().stream().filter(a -> a.symbol().equals(symbol)).findFirst().orElse(null);
    }

    static String symbolVon(String klasse) {
        String basis = "de.ja45.handy.erweiterung.";
        if (!klasse.startsWith(basis)) {
            return null;
        }
        String[] p = klasse.substring(basis.length()).split("\\.");
        return switch (p[0]) {
            case "werkzeuge", "spiele" -> p.length < 3 ? null : switch (p[1]) {
                case "zeit" -> "app_wetter";
                case "fuchs" -> "app_fuchszaehler";
                case "zwei048" -> "app_2048";
                default -> "app_" + p[1];
            };
            case "update" -> "app_appstore";
            case "mitteilungen" -> "app_einstellungen";
            default -> p.length < 2 ? null : "app_" + p[0];
        };
    }

    /** App-Übersicht öffnen (die aktuelle App wird vorher gemerkt). */
    public static void uebersicht(HandyAnzeige a) {
        merken(a);
        a.oeffnen(new AppWechslerSeite());
    }

    /** Eine gemerkte App wieder genau so öffnen, wie sie verlassen wurde. */
    public static void wiederherstellen(HandyAnzeige a, Eintrag e) {
        LISTE.remove(e);
        Deque<Seite> d = stapel(a);
        d.clear();
        d.push(new StartSeite());
        for (Seite s : e.stapel) {
            d.push(s);
        }
    }

    /** App wurde deinstalliert: auch aus der App-Übersicht nehmen. */
    public static void vergessen(String symbol) {
        LISTE.removeIf(e -> symbol.equals(e.symbol));
        beenden(symbol);
    }

    public static void schliessen(Eintrag e) {
        LISTE.remove(e);
        beenden(e.symbol);
    }

    public static void alleSchliessen() {
        LISTE.forEach(e -> beenden(e.symbol));
        LISTE.clear();
    }

    /** Weggewischt heißt beendet: Apps mit einer Webseite schließen ihren Tab, das Video hört auf. */
    private static void beenden(String symbol) {
        if (symbol == null) {
            return;
        }
        de.ja45.handy.erweiterung.webapp.WebApps.beenden(symbol);
        if (symbol.equals(de.ja45.handy.erweiterung.tiktok.TikTok.SYMBOL)) {
            de.ja45.handy.erweiterung.tiktok.TikTok.schliessen();
        }
    }
}
