package de.ja45.handy.erweiterung.spotify;

/**
 * Was Spotify gerade spielt. {@code laengeMs}/{@code positionMs} sind -1, wenn das Betriebssystem sie nicht verrät
 * (Windows liefert nur den Fenstertitel).
 */
public record SpotifyStand(String titel, String kuenstler, String album, boolean spielt, long laengeMs, long positionMs,
        String coverUrl, long gemessenMs) {

    public boolean hatLied() {
        return titel != null && !titel.isBlank();
    }

    /** Position jetzt, zwischen zwei Abfragen weitergerechnet. */
    public long positionJetzt(long jetztMs) {
        if (positionMs < 0) {
            return -1;
        }
        long p = positionMs + (spielt ? jetztMs - gemessenMs : 0);
        return laengeMs > 0 ? Math.min(p, laengeMs) : p;
    }

    public SpotifyStand mitSpielt(boolean s) {
        return new SpotifyStand(titel, kuenstler, album, s, laengeMs, positionMs, coverUrl, gemessenMs);
    }

    /** Fenstertitel der Windows-App: „Künstler - Titel“ beim Abspielen, „Spotify“ / „Spotify Premium“ in der Pause. */
    public static SpotifyStand ausFenstertitel(String fenster, SpotifyStand vorher, long jetztMs) {
        if (fenster == null) {
            return null;
        }
        String t = fenster.trim();
        if (t.isEmpty()) {
            return null;
        }
        if (t.equals("Spotify") || t.startsWith("Spotify Premium") || t.startsWith("Spotify Free")) {
            // pausiert: letztes Lied behalten
            return vorher != null && vorher.hatLied() ? vorher.mitSpielt(false)
                    : new SpotifyStand(null, null, null, false, -1, -1, null, jetztMs);
        }
        int i = t.indexOf(" - ");
        if (i <= 0) {
            // Werbung oder Podcast ohne Trennstrich
            return new SpotifyStand(t, "", "", true, -1, -1, null, jetztMs);
        }
        return new SpotifyStand(t.substring(i + 3), t.substring(0, i), "", true, -1, -1, null, jetztMs);
    }

    /** Eine Zeile von playerctl: status, artist, title, album, length(µs), position(µs), artUrl – mit Tab getrennt. */
    public static SpotifyStand ausPlayerctl(String zeile, long jetztMs) {
        if (zeile == null) {
            return null;
        }
        String[] f = zeile.split("\t", -1);
        if (f.length < 7) {
            return null;
        }
        String status = f[0].trim();
        if (status.isEmpty() || status.equals("Stopped")) {
            return null;
        }
        return new SpotifyStand(f[2].trim(), f[1].trim(), f[3].trim(), status.equals("Playing"),
                mikroZuMs(f[4]), mikroZuMs(f[5]), leerZuNull(f[6]), jetztMs);
    }

    static long mikroZuMs(String s) {
        try {
            String t = s.trim().replace(',', '.');
            if (t.isEmpty()) {
                return -1;
            }
            return (long) (Double.parseDouble(t) / 1000);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static String leerZuNull(String s) {
        String t = s == null ? "" : s.trim();
        return t.isEmpty() ? null : t;
    }

    public static String zeit(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }
}
