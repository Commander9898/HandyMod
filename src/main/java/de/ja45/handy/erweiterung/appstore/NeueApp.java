package de.ja45.handy.erweiterung.appstore;

/** Wie {@link EinfacheApp}, wird aber nach dem Update einmal von selbst installiert ({@link #einmalInstallieren()}). */
public record NeueApp(String id, String name, String kurzbeschreibung, String beschreibung, String symbol,
                      String version, String groesse, String kategorie, long downloadDauerMs, Runnable aktion)
        implements HandyApp {
    @Override
    public boolean einmalInstallieren() {
        return true;
    }

    @Override
    public void oeffnen() {
        aktion.run();
    }
}
