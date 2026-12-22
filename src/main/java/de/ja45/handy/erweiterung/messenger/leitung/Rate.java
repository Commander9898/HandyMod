package de.ja45.handy.erweiterung.messenger.leitung;

/**
 * Findet heraus, wie viel die Leitung verträgt: Kommen Pakete immer später an oder gehen verloren, wird sofort
 * gebremst; läuft es rund, steigt die Datenrate langsam wieder.
 */
final class Rate {
    private final double min;
    private final double max;
    /** Ab dieser zusätzlichen Verzögerung (ms) gilt die Leitung als voll. */
    private final int stauAb;
    private double kbit;
    private boolean schonVoll;
    private long gebremst = Long.MIN_VALUE / 2;
    private long zuletzt = -1;
    /** Verlust über etwa eine Sekunde gemittelt – einzelne verlorene Pakete (WLAN) sind kein Grund zu bremsen. */
    private double verlustMittel;

    Rate(double start, double min, double max, int stauAb) {
        this.kbit = start;
        this.min = min;
        this.max = max;
        this.stauAb = stauAb;
    }

    /**
     * Bericht vom Empfänger.
     *
     * @param jetzt    Zeit in ms
     * @param verlust  Anteil verlorener Pakete (0–1) seit dem letzten Bericht
     * @param stau     um so viele ms kommen Pakete später als im besten Fall
     * @param ankunft  was wirklich ankommt (kbit/s)
     * @param gesendet was gerade verschickt wird (kbit/s)
     */
    synchronized void bericht(long jetzt, double verlust, int stau, double ankunft, double gesendet) {
        double dt = zuletzt < 0 ? 0.1 : Math.max(0.02, Math.min(0.5, (jetzt - zuletzt) / 1000.0));
        zuletzt = jetzt;
        verlustMittel += (verlust - verlustMittel) * Math.min(1, dt * 1.5);
        verlust = verlustMittel;
        if (stau > stauAb || verlust > 0.1) {
            schonVoll = true;
            if (jetzt - gebremst > 350) {
                gebremst = jetzt;
                double neu = kbit * (stau > stauAb * 3 ? 0.65 : 0.82);
                if (stau > stauAb && ankunft > 0) {
                    neu = Math.min(neu, ankunft * 0.9);
                }
                kbit = Math.max(kbit * 0.4, neu);
            }
        } else if (jetzt - gebremst > 900 && stau < stauAb * 0.6 && verlust < 0.06) {
            // Nur steigern, wenn das bisherige auch genutzt wird – sonst weiß man nicht, ob es hält
            if (gesendet > kbit * 0.55 || kbit < 600) {
                kbit *= 1 + (schonVoll ? 0.10 : 0.45) * dt;
            }
        }
        kbit = Math.max(min, Math.min(max, kbit));
    }

    /** Rückstau auf der eigenen Seite (Router oder Server nimmt nichts mehr an). */
    synchronized void rueckstau(long jetzt) {
        if (jetzt - gebremst > 350) {
            gebremst = jetzt;
            schonVoll = true;
            kbit = Math.max(min, kbit * 0.8);
        }
    }

    synchronized int kbit() {
        return (int) kbit;
    }
}
