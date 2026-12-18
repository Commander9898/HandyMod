package de.ja45.handy.erweiterung.familylink;

/**
 * Ein Einladungscode. Er wird nie über das Netzwerk verschickt; nur ein daraus abgeleiteter
 * Schlüssel signiert die Beitrittsanfrage.
 */
public final class Einladung {
    private final String code;
    private final String normalisiert;
    private final byte[] schluessel;
    private final long erstellt;
    private final long ablauf;
    private boolean benutzt;
    private String benutztVon;

    Einladung(String code, String normalisiert, byte[] schluessel, long erstellt, long ablauf) {
        this.code = code;
        this.normalisiert = normalisiert;
        this.schluessel = schluessel;
        this.erstellt = erstellt;
        this.ablauf = ablauf;
    }

    /** Anzeigeform, z. B. "K7M2-QX9P". */
    public String code() {
        return code;
    }

    public String normalisiert() {
        return normalisiert;
    }

    byte[] schluessel() {
        return schluessel;
    }

    public long erstellt() {
        return erstellt;
    }

    public long ablauf() {
        return ablauf;
    }

    public boolean benutzt() {
        return benutzt;
    }

    public String benutztVon() {
        return benutztVon;
    }

    void benutzen(String von) {
        this.benutzt = true;
        this.benutztVon = von;
    }

    public boolean abgelaufen(long jetzt) {
        return jetzt >= ablauf;
    }

    public boolean gueltig(long jetzt) {
        return !benutzt && !abgelaufen(jetzt);
    }

    public long restSekunden(long jetzt) {
        return Math.max(0, (ablauf - jetzt + 999) / 1000);
    }
}
