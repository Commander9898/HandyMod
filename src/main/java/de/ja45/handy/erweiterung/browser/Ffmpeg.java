package de.ja45.handy.erweiterung.browser;

import de.ja45.handy.erweiterung.HandyErweiterung;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Findet ffmpeg (für das Umwandeln von H.264-Videos, die das eingebaute Chromium nicht abspielen kann) oder lädt es
 * beim ersten Bedarf herunter: Windows und Linux von den FFmpeg-Builds auf GitHub (LGPL-Variante, Prüfsumme wird
 * geprüft), macOS nur ein vorhandenes ffmpeg (z. B. über Homebrew).
 */
public final class Ffmpeg {
    private static final String QUELLE = "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/";

    public enum Stand { UNBEKANNT, SUCHT, LAEDT, BEREIT, FEHLT }

    private static volatile Stand stand = Stand.UNBEKANNT;
    private static volatile String meldung = "";
    private static volatile float prozent = -1;
    private static volatile Path pfad;
    private static volatile String videoKodierer;
    private static volatile String tonKodierer;
    private static CompletableFuture<Path> zukunft;
    private static Path ordner;

    private Ffmpeg() {
    }

    public static void ordner(Path o) {
        ordner = o;
    }

    public static Stand stand() {
        return stand;
    }

    public static String meldung() {
        return meldung;
    }

    public static float prozent() {
        return prozent;
    }

    public static String videoKodierer() {
        return videoKodierer;
    }

    public static String tonKodierer() {
        return tonKodierer;
    }

    /** ffmpeg suchen oder (einmalig) besorgen; die Zukunft liefert den Pfad. */
    public static synchronized CompletableFuture<Path> holen() {
        if (zukunft == null || zukunft.isCompletedExceptionally()) {
            stand = Stand.SUCHT;
            zukunft = CompletableFuture.supplyAsync(() -> {
                try {
                    Path p = finden();
                    if (p == null) {
                        p = herunterladen();
                    }
                    kodiererWaehlen(p);
                    pfad = p;
                    stand = Stand.BEREIT;
                    meldung = "";
                    return p;
                } catch (Exception e) {
                    stand = Stand.FEHLT;
                    meldung = e.getMessage() == null ? e.toString() : e.getMessage();
                    HandyErweiterung.LOG.warn("[HandyErweiterung] ffmpeg nicht verfügbar: {}", meldung);
                    throw new IllegalStateException(meldung, e);
                }
            });
        }
        return zukunft;
    }

    public static Path pfad() {
        return pfad;
    }

    // ------------------------------------------------------------------ suchen

    static Path finden() {
        String exe = windows() ? "ffmpeg.exe" : "ffmpeg";
        if (ordner != null) {
            Path eigen = ordner.resolve("ffmpeg").resolve(exe);
            if (Files.isExecutable(eigen) && funktioniert(eigen)) {
                return eigen;
            }
        }
        String pfadVar = System.getenv("PATH");
        if (pfadVar != null) {
            for (String teil : pfadVar.split(java.io.File.pathSeparator)) {
                if (teil.isBlank()) {
                    continue;
                }
                Path p = Path.of(teil).resolve(exe);
                if (Files.isExecutable(p) && funktioniert(p)) {
                    return p;
                }
            }
        }
        for (String s : List.of("/opt/homebrew/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/usr/bin/ffmpeg")) {
            Path p = Path.of(s);
            if (!windows() && Files.isExecutable(p) && funktioniert(p)) {
                return p;
            }
        }
        return null;
    }

    private static boolean funktioniert(Path p) {
        try {
            Process pr = new ProcessBuilder(p.toString(), "-hide_banner", "-version").redirectErrorStream(true).start();
            pr.getInputStream().readAllBytes();
            return pr.waitFor(10, TimeUnit.SECONDS) && pr.exitValue() == 0;
        } catch (IOException | InterruptedException e) {
            return false;
        }
    }

    /** Welche Kodierer hat dieses ffmpeg? Bevorzugt VP8 + Opus (schnell und von Chromium immer abspielbar). */
    private static void kodiererWaehlen(Path p) throws IOException, InterruptedException {
        Process pr = new ProcessBuilder(p.toString(), "-hide_banner", "-encoders").redirectErrorStream(true).start();
        String liste = new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        pr.waitFor(10, TimeUnit.SECONDS);
        videoKodierer = liste.contains(" libvpx ") ? "libvpx" : liste.contains(" libvpx-vp9 ") ? "libvpx-vp9" : null;
        tonKodierer = liste.contains(" libopus ") ? "libopus" : liste.contains(" libvorbis ") ? "libvorbis" : "opus";
        if (videoKodierer == null) {
            throw new IOException("Dieses ffmpeg kann kein VP8/VP9 (libvpx fehlt).");
        }
    }

    // ------------------------------------------------------------------ herunterladen

    /** Name der Datei bei den FFmpeg-Builds für dieses System, oder null (macOS u. a.). */
    static String paketName(String os, String arch) {
        String o = os.toLowerCase(Locale.ROOT);
        boolean arm = arch.toLowerCase(Locale.ROOT).contains("aarch64") || arch.toLowerCase(Locale.ROOT).contains("arm64");
        if (o.contains("win")) {
            return arm ? "ffmpeg-master-latest-winarm64-lgpl.zip" : "ffmpeg-master-latest-win64-lgpl.zip";
        }
        if (o.contains("linux")) {
            return arm ? "ffmpeg-master-latest-linuxarm64-lgpl.tar.xz" : "ffmpeg-master-latest-linux64-lgpl.tar.xz";
        }
        return null;
    }

    private static Path herunterladen() throws Exception {
        String name = paketName(System.getProperty("os.name"), System.getProperty("os.arch"));
        if (name == null) {
            throw new IOException("Für macOS bitte ffmpeg installieren (Terminal: brew install ffmpeg), dann den Browser neu öffnen.");
        }
        if (ordner == null) {
            throw new IOException("Kein Ordner für ffmpeg.");
        }
        stand = Stand.LAEDT;
        meldung = "Lade Video-Umwandler (ffmpeg) herunter";
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).connectTimeout(Duration.ofSeconds(20)).build();
        // Prüfsummen zuerst
        String summen = http.send(HttpRequest.newBuilder(URI.create(QUELLE + "checksums.sha256")).timeout(Duration.ofSeconds(30)).build(),
                HttpResponse.BodyHandlers.ofString()).body();
        String erwartet = null;
        for (String zeile : summen.split("\n")) {
            String[] t = zeile.trim().split("\\s+");
            if (t.length == 2 && t[1].equals(name)) {
                erwartet = t[0].toLowerCase(Locale.ROOT);
            }
        }
        if (erwartet == null) {
            throw new IOException("Keine Prüfsumme für " + name + " gefunden.");
        }
        Path ziel = ordner.resolve("ffmpeg");
        Files.createDirectories(ziel);
        Path paket = ziel.resolve(name + ".teil");
        HttpResponse<InputStream> antwort = http.send(HttpRequest.newBuilder(URI.create(QUELLE + name)).timeout(Duration.ofMinutes(15)).build(),
                HttpResponse.BodyHandlers.ofInputStream());
        if (antwort.statusCode() != 200) {
            throw new IOException("Download fehlgeschlagen (HTTP " + antwort.statusCode() + ").");
        }
        long gesamt = antwort.headers().firstValueAsLong("content-length").orElse(-1);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream ein = antwort.body(); var aus = Files.newOutputStream(paket)) {
            byte[] puffer = new byte[1 << 16];
            long gelesen = 0;
            int n;
            while ((n = ein.read(puffer)) > 0) {
                aus.write(puffer, 0, n);
                md.update(puffer, 0, n);
                gelesen += n;
                if (gesamt > 0) {
                    prozent = 100f * gelesen / gesamt;
                }
            }
        }
        String ist = HexFormat.of().formatHex(md.digest());
        if (!ist.equals(erwartet)) {
            Files.deleteIfExists(paket);
            throw new IOException("Prüfsumme von ffmpeg stimmt nicht – Download verworfen.");
        }
        meldung = "Entpacke ffmpeg";
        prozent = -1;
        String exe = windows() ? "ffmpeg.exe" : "ffmpeg";
        Path fertig = ziel.resolve(exe);
        if (name.endsWith(".zip")) {
            try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(paket))) {
                ZipEntry e;
                while ((e = zip.getNextEntry()) != null) {
                    if (!e.isDirectory() && e.getName().endsWith("/bin/" + exe)) {
                        Files.copy(zip, fertig, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } else {
            // .tar.xz: das tar des Systems kann xz
            Path tmp = Files.createTempDirectory(ziel, "entpacken");
            Process pr = new ProcessBuilder("tar", "-xJf", paket.toString(), "-C", tmp.toString(), "--wildcards", "*/bin/ffmpeg")
                    .redirectErrorStream(true).start();
            pr.getInputStream().readAllBytes();
            if (!pr.waitFor(5, TimeUnit.MINUTES) || pr.exitValue() != 0) {
                throw new IOException("Entpacken fehlgeschlagen (tar/xz nötig).");
            }
            try (var s = Files.walk(tmp)) {
                Path gefunden = s.filter(p -> p.getFileName().toString().equals("ffmpeg") && Files.isRegularFile(p)).findFirst()
                        .orElseThrow(() -> new IOException("ffmpeg nicht im Paket gefunden."));
                Files.move(gefunden, fertig, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.deleteIfExists(paket);
        fertig.toFile().setExecutable(true);
        if (!Files.exists(fertig) || !funktioniert(fertig)) {
            throw new IOException("ffmpeg startet nicht.");
        }
        return fertig;
    }

    static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }
}
