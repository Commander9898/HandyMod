package de.ja45.handy.erweiterung.appstore;

public enum AppStatus {
    NICHT_INSTALLIERT("Laden"),
    WIRD_GELADEN("Lädt …"),
    INSTALLIERT("Öffnen");

    private final String knopf;

    AppStatus(String knopf) {
        this.knopf = knopf;
    }

    /** Beschriftung des Hauptknopfes im AppStore. */
    public String knopf() {
        return knopf;
    }
}
