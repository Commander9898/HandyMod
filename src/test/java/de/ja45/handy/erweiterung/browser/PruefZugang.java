package de.ja45.handy.erweiterung.browser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Öffnet für den Browser-Prüfstand, was sonst nur in diesem Paket sichtbar ist. */
public final class PruefZugang {
    private PruefZugang() {
    }

    public static void installieren(org.cef.CefClient c) {
        VideoUmwandler.installieren(c);
        Browser.Tab.ohneMenues(c);
    }

    /** Legt ein fertiges, aber kaputtes Video in den Zwischenspeicher: Der Ton stimmt, das Bild fehlt bis zum zweiten Schlüsselbild. */
    public static void kaputtesVideo(Path ordner, String seite, String url, byte[] mp4) throws IOException, InterruptedException {
        Path o = Files.createDirectories(ordner.resolve("browser-videos"));
        Path ein = Files.write(o.resolve("kaputt.mp4"), mp4);
        VideoUmwandler.Auftrag a = new VideoUmwandler.Auftrag(VideoUmwandler.schluessel(url), o.resolve(VideoUmwandler.schluessel(url) + "-kaputt.webm"));
        // so wie es Version 0.20 gemacht hat: ohne die Bilder vor dem zweiten Schlüsselbild
        Process p = new ProcessBuilder(Ffmpeg.pfad().toString(), "-y", "-loglevel", "error", "-i", ein.toString(), "-vf", "select='gte(t,8.3)'",
                "-fps_mode", "passthrough", "-c:v", "libvpx", "-deadline", "realtime", "-cpu-used", "8", "-b:v", "1M", "-c:a", "libopus", a.datei.toString())
                .inheritIO().start();
        if (p.waitFor() != 0) {
            throw new IOException("ffmpeg: " + p.exitValue());
        }
        Files.delete(ein);
        a.freigabe = seite + " mit";
        VideoUmwandler.speichern(a);
    }
}
