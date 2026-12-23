package de.ja45.handy.erweiterung.browser;

/**
 * Liest beim Durchreichen eines WebM-Stroms mit, bis zu welcher Zeit er schon geht. Damit weiß die Live-Umwandlung, wie weit
 * ffmpeg hinterherhängt. Und es zieht kleine Rücksprünge glatt: Opus-Ton schreibt ffmpeg immer ein paar Millisekunden später
 * hin, als es ihn einsortiert hat. Steht das nächste Bild dann vor dem Ton davor, nimmt Chromium den ganzen Strom nicht an.
 */
final class WebmZeit {
    private static final long SEGMENT = 0x18538067L;
    private static final long CLUSTER = 0x1F43B675L;
    private static final long ZEIT = 0xE7;
    private static final long EINFACHER_BLOCK = 0xA3;
    /** Den letzten Ton schreibt ffmpeg so, mit der Angabe, wie viel davon wegfällt. */
    private static final long BLOCK_GRUPPE = 0xA0;
    private static final long BLOCK = 0xA1;
    /** Weiter (in ms) wird nichts verschoben, das wäre zu sehen. */
    private static final int GLATT = 50;

    private long ueberspringen;
    private long cluster;
    private double bis = Double.NaN;
    private long letzter = Long.MIN_VALUE;
    private int rueckwaerts;
    private int clusterAnzahl;

    /** Zeit des letzten Bildes oder Tons in Sekunden, {@code NaN}, solange noch keins kam. */
    double bis() {
        return bis;
    }

    int cluster() {
        return clusterAnzahl;
    }

    /** Wie oft innerhalb eines Clusters ein Bild oder Ton zu weit vor dem davor lag. */
    int rueckwaerts() {
        return rueckwaerts;
    }

    /**
     * Liest die nächsten Bytes und ändert dabei Zeiten, die zurückspringen.
     *
     * @return so viele Bytes sind fertig. Der Rest ist ein angefangener Kopf und muss beim nächsten Mal wieder vorne stehen
     */
    int dazu(byte[] b, int anzahl) {
        int p = 0;
        while (p < anzahl) {
            if (ueberspringen > 0) {
                long k = Math.min(ueberspringen, anzahl - p);
                ueberspringen -= k;
                p += (int) k;
                continue;
            }
            int k = element(b, p, anzahl);
            if (k == 0) {
                return p;
            }
            p += k;
        }
        return p;
    }

    /** Liest den Kopf eines Elements. @return wie lang er ist, 0 = noch nicht ganz da */
    private int element(byte[] b, int p, int ende) {
        int idLaenge = laenge(b[p]);
        if (idLaenge > 4) {
            return 1; // kein gültiger Anfang: Byte für Byte weitersuchen
        }
        if (p + idLaenge >= ende) {
            return 0;
        }
        int gLaenge = laenge(b[p + idLaenge]);
        if (gLaenge > 8) {
            return 1;
        }
        int k = idLaenge + gLaenge;
        if (p + k > ende) {
            return 0;
        }
        long id = 0;
        for (int i = 0; i < idLaenge; i++) {
            id = id << 8 | b[p + i] & 0xFF;
        }
        long g = b[p + idLaenge] & (0xFF >> gLaenge);
        boolean offen = g == (0xFF >> gLaenge);
        for (int i = 1; i < gLaenge; i++) {
            int w = b[p + idLaenge + i] & 0xFF;
            offen &= w == 0xFF;
            g = g << 8 | w;
        }
        if (id == SEGMENT || id == CLUSTER || id == BLOCK_GRUPPE) {
            clusterAnzahl += id == CLUSTER ? 1 : 0;
            return k; // hineinschauen
        }
        if (id == ZEIT && g <= 8) {
            if (p + k + g > ende) {
                return 0;
            }
            cluster = 0;
            for (int i = 0; i < g; i++) {
                cluster = cluster << 8 | b[p + k + i] & 0xFF;
            }
            letzter = cluster; // auch vor den Anfang des Clusters darf nichts zurück
            merken(cluster);
            return k + (int) g;
        }
        if ((id == EINFACHER_BLOCK || id == BLOCK) && g >= 4 && !offen) {
            // Spurnummer (1 Byte), Abstand zur Cluster-Zeit (2 Bytes, mit Vorzeichen), Flaggen
            if (p + k + 4 > ende) {
                return 0;
            }
            zeitLesen(b, p + k + 1);
            ueberspringen = g - 4;
            return k + 4;
        }
        ueberspringen = offen ? 0 : g;
        return k;
    }

    private void zeitLesen(byte[] b, int i) {
        long t = cluster + (short) ((b[i] & 0xFF) << 8 | b[i + 1] & 0xFF);
        if (t < letzter) {
            long abstand = letzter - cluster;
            if (letzter - t <= GLATT && abstand <= Short.MAX_VALUE) {
                t = letzter;
                b[i] = (byte) (abstand >> 8);
                b[i + 1] = (byte) abstand;
            } else {
                rueckwaerts++;
            }
        }
        letzter = t;
        merken(t);
    }

    private void merken(long ms) {
        double s = ms / 1000.0;
        if (Double.isNaN(bis) || s > bis) {
            bis = s;
        }
    }

    /** Länge einer EBML-Zahl aus ihrem ersten Byte (1–8), 9 = ungültig. */
    private static int laenge(byte b) {
        return Integer.numberOfLeadingZeros(b & 0xFF) - 24 + 1;
    }
}
