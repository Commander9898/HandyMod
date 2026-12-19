package de.ja45.handy.erweiterung.spotify;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest die Spotify-Desktop-App auf DIESEM Computer aus – je nach Betriebssystem auf dem Weg, den es anbietet.
 * Spotify auf dem Handy oder einem anderen Gerät ist von hier aus nicht sichtbar.
 */
abstract class SpotifyQuelle {
    /** Aktueller Stand oder {@code null}, wenn Spotify nicht läuft. */
    abstract SpotifyStand lesen(SpotifyStand vorher);

    abstract void abspielenPause();

    abstract void weiter();

    abstract void zurueck();

    /** Hinweis, falls auf diesem System etwas fehlt (z. B. playerctl), sonst {@code null}. */
    String fehlt() {
        return null;
    }

    static SpotifyQuelle fuerDiesesSystem() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return new WindowsQuelle();
        }
        if (os.contains("mac")) {
            return new MacQuelle();
        }
        return new LinuxQuelle();
    }

    /** Kurzes Programm ohne Fenster starten und die Ausgabe holen; {@code null} bei Fehler. */
    static String ausfuehren(List<String> befehl) {
        try {
            Process p = new ProcessBuilder(befehl).redirectErrorStream(false).start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String z;
                while ((z = r.readLine()) != null) {
                    sb.append(z).append('\n');
                }
            }
            if (!p.waitFor(2, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return null;
            }
            return p.exitValue() == 0 ? sb.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    static boolean vorhanden(String programm) {
        String pfad = System.getenv("PATH");
        if (pfad == null) {
            return false;
        }
        for (String d : pfad.split(java.io.File.pathSeparator)) {
            if (new java.io.File(d, programm).canExecute()) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ Linux (MPRIS)

    static final class LinuxQuelle extends SpotifyQuelle {
        private static final String FORMAT = "{{status}}\t{{artist}}\t{{title}}\t{{album}}\t{{mpris:length}}\t{{position}}\t{{mpris:artUrl}}";
        private static final String DBUS = "org.mpris.MediaPlayer2.spotify";
        private final boolean playerctl = vorhanden("playerctl");
        private final boolean dbusSend = vorhanden("dbus-send");

        @Override
        String fehlt() {
            return playerctl || dbusSend ? null : "Auf Linux wird „playerctl“ gebraucht (z. B. sudo pacman -S playerctl).";
        }

        @Override
        SpotifyStand lesen(SpotifyStand vorher) {
            long jetzt = System.currentTimeMillis();
            if (playerctl) {
                String aus = ausfuehren(List.of("playerctl", "-p", "spotify", "metadata", "--format", FORMAT));
                return aus == null ? null : SpotifyStand.ausPlayerctl(aus.strip(), jetzt);
            }
            if (dbusSend) {
                String meta = dbusGet("Metadata");
                if (meta == null) {
                    return null;
                }
                String status = dbusGet("PlaybackStatus");
                String pos = dbusGet("Position");
                return ausDbus(meta, status, pos, jetzt);
            }
            return null;
        }

        private static String dbusGet(String eigenschaft) {
            return ausfuehren(List.of("dbus-send", "--print-reply", "--dest=" + DBUS, "/org/mpris/MediaPlayer2",
                    "org.freedesktop.DBus.Properties.Get", "string:org.mpris.MediaPlayer2.Player", "string:" + eigenschaft));
        }

        private void steuern(String playerctlBefehl, String dbusMethode) {
            if (playerctl) {
                ausfuehren(List.of("playerctl", "-p", "spotify", playerctlBefehl));
            } else if (dbusSend) {
                ausfuehren(List.of("dbus-send", "--print-reply", "--dest=" + DBUS, "/org/mpris/MediaPlayer2",
                        "org.mpris.MediaPlayer2.Player." + dbusMethode));
            }
        }

        @Override
        void abspielenPause() {
            steuern("play-pause", "PlayPause");
        }

        @Override
        void weiter() {
            steuern("next", "Next");
        }

        @Override
        void zurueck() {
            steuern("previous", "Previous");
        }
    }

    private static final Pattern TITEL = Pattern.compile("\"xesam:title\"\\s*variant\\s+string \"(.*?)\"\\s*\\)", Pattern.DOTALL);
    private static final Pattern ALBUM = Pattern.compile("\"xesam:album\"\\s*variant\\s+string \"(.*?)\"\\s*\\)", Pattern.DOTALL);
    private static final Pattern KUENSTLER = Pattern.compile("\"xesam:artist\"\\s*variant\\s+array \\[\\s*string \"(.*?)\"", Pattern.DOTALL);
    private static final Pattern COVER = Pattern.compile("\"mpris:artUrl\"\\s*variant\\s+string \"(.*?)\"", Pattern.DOTALL);
    private static final Pattern LAENGE = Pattern.compile("\"mpris:length\"\\s*variant\\s+u?int64 (\\d+)");
    private static final Pattern ZAHL = Pattern.compile("variant\\s+u?int64 (-?\\d+)");
    private static final Pattern WORT = Pattern.compile("variant\\s+string \"(\\w+)\"");

    /** Antwort von dbus-send (MPRIS) auslesen. */
    static SpotifyStand ausDbus(String meta, String status, String pos, long jetzt) {
        String titel = finde(TITEL, meta);
        if (titel == null) {
            return null;
        }
        String st = status == null ? null : finde(WORT, status);
        if ("Stopped".equals(st)) {
            return null;
        }
        String l = finde(LAENGE, meta);
        String p = pos == null ? null : finde(ZAHL, pos);
        return new SpotifyStand(titel, nichtNull(finde(KUENSTLER, meta)), nichtNull(finde(ALBUM, meta)), "Playing".equals(st),
                l == null ? -1 : Long.parseLong(l) / 1000, p == null ? -1 : Long.parseLong(p) / 1000, finde(COVER, meta), jetzt);
    }

    private static String finde(Pattern muster, String text) {
        Matcher m = muster.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private static String nichtNull(String s) {
        return s == null ? "" : s;
    }

    // ------------------------------------------------------------------ macOS (AppleScript)

    static final class MacQuelle extends SpotifyQuelle {
        private static final String SKRIPT = "if application \"Spotify\" is running then tell application \"Spotify\" to "
                + "return (player state as text) & tab & (artist of current track) & tab & (name of current track) & tab & "
                + "(album of current track) & tab & ((duration of current track) * 1000) & tab & "
                + "((player position) * 1000000) & tab & (artwork url of current track)";

        @Override
        SpotifyStand lesen(SpotifyStand vorher) {
            String aus = ausfuehren(List.of("osascript", "-e", SKRIPT));
            if (aus == null || aus.isBlank()) {
                return null;
            }
            String z = aus.strip().replaceFirst("^playing", "Playing").replaceFirst("^paused", "Paused").replaceFirst("^stopped", "Stopped");
            return SpotifyStand.ausPlayerctl(z, System.currentTimeMillis());
        }

        private static void befehl(String b) {
            ausfuehren(List.of("osascript", "-e", "tell application \"Spotify\" to " + b));
        }

        @Override
        void abspielenPause() {
            befehl("playpause");
        }

        @Override
        void weiter() {
            befehl("next track");
        }

        @Override
        void zurueck() {
            befehl("previous track");
        }
    }

    // ------------------------------------------------------------------ Windows (Fenstertitel)

    static final class WindowsQuelle extends SpotifyQuelle {
        private static final int WM_APPCOMMAND = 0x0319;
        private com.sun.jna.platform.win32.WinDef.HWND fenster;
        private final java.util.Map<Integer, Boolean> istSpotify = new java.util.HashMap<>();

        @Override
        SpotifyStand lesen(SpotifyStand vorher) {
            try {
                return SpotifyStand.ausFenstertitel(titelSuchen(), vorher, System.currentTimeMillis());
            } catch (Throwable t) {
                return null;
            }
        }

        private String titelSuchen() {
            var u = com.sun.jna.platform.win32.User32.INSTANCE;
            List<String> titel = new ArrayList<>();
            List<com.sun.jna.platform.win32.WinDef.HWND> fenstern = new ArrayList<>();
            u.EnumWindows((hwnd, data) -> {
                if (!u.IsWindowVisible(hwnd)) {
                    return true;
                }
                int laenge = u.GetWindowTextLength(hwnd);
                if (laenge <= 0) {
                    return true;
                }
                com.sun.jna.ptr.IntByReference pid = new com.sun.jna.ptr.IntByReference();
                u.GetWindowThreadProcessId(hwnd, pid);
                if (!istSpotify.computeIfAbsent(pid.getValue(), WindowsQuelle::pruefeProzess)) {
                    return true;
                }
                char[] buf = new char[laenge + 1];
                u.GetWindowText(hwnd, buf, buf.length);
                titel.add(com.sun.jna.Native.toString(buf));
                fenstern.add(hwnd);
                return true;
            }, null);
            if (istSpotify.size() > 500) {
                istSpotify.clear();
            }
            for (int i = 0; i < titel.size(); i++) {
                String t = titel.get(i);
                if (t.contains(" - ") || t.startsWith("Spotify")) {
                    fenster = fenstern.get(i);
                    return t;
                }
            }
            fenster = titel.isEmpty() ? null : fenstern.get(0);
            return titel.isEmpty() ? null : titel.get(0);
        }

        private static boolean pruefeProzess(int pid) {
            return ProcessHandle.of(pid).flatMap(h -> h.info().command())
                    .map(c -> c.toLowerCase(Locale.ROOT).endsWith("\\spotify.exe")).orElse(false);
        }

        /** Befehl direkt an das Spotify-Fenster – andere Programme bekommen davon nichts mit. */
        private void befehl(int appCommand) {
            try {
                if (fenster == null) {
                    titelSuchen();
                }
                if (fenster != null) {
                    com.sun.jna.platform.win32.User32.INSTANCE.PostMessage(fenster, WM_APPCOMMAND,
                            new com.sun.jna.platform.win32.WinDef.WPARAM(0),
                            new com.sun.jna.platform.win32.WinDef.LPARAM((long) appCommand << 16));
                }
            } catch (Throwable ignored) {
                // ohne Spotify-Fenster passiert nichts
            }
        }

        @Override
        void abspielenPause() {
            befehl(14); // APPCOMMAND_MEDIA_PLAY_PAUSE
        }

        @Override
        void weiter() {
            befehl(11); // APPCOMMAND_MEDIA_NEXTTRACK
        }

        @Override
        void zurueck() {
            befehl(12); // APPCOMMAND_MEDIA_PREVIOUSTRACK
        }
    }
}
