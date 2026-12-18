package de.ja45.handy.erweiterung.appstore;

/**
 * Kurzform für eine App ohne eigenes Verhalten bei Installation/Deinstallation, z. B. ein Spiel.
 *
 * @param aktion was beim Öffnen passiert (meist {@code () -> ErweiterungsApps.oeffnen(id)})
 */
public record EinfacheApp(String id, String name, String kurzbeschreibung, String beschreibung, String symbol,
                          String version, String groesse, String kategorie, long downloadDauerMs, Runnable aktion)
        implements HandyApp {
    @Override
    public void oeffnen() {
        aktion.run();
    }
}
