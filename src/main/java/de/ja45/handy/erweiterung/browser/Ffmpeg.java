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
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Findet ffmpeg (für das Umwandeln von H.264-Videos, die das eingebaute Chromium nicht abspielen kann) oder lädt es
 * beim ersten Bedarf herunter: Windows und Linux zuerst das kleine Paket von Bytedeco aus Maven Central (rund 26 MB, feste
 * Version und Prüfsumme), sonst die großen FFmpeg-Builds auf GitHub. Beides sind LGPL-Varianten. macOS nur ein
 * vorhandenes ffmpeg (z. B. über Homebrew).
 */
public final class Ffmpeg {
    private static final String QUELLE = "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/";

    private static final String KLEIN = "org/bytedeco/ffmpeg/7.1.1-1.5.12/";
    private static final List<String> KLEIN_SERVER = List.of("https://repo1.maven.org/maven2/", "https://maven-central.storage-download.googleapis.com/maven2/");

    /** Ein Paket mit fester Version: Dateiname und erwartete Prüfsumme. */
    record Paket(String name, String sha256) {
    }

    public enum Stand { UNBEKANNT, SUCHT, LAEDT, BEREIT, FEHLT }

    private static volatile Stand stand = Stand.UNBEKANNT;
    private static volatile String meldung = "";
    private static volatile float prozent = -1;
    private static volatile Path pfad;
    private static volatile String videoKodierer;
    private static volatile String tonKodierer;
    private static final String PROGRAMM = windows() ? "ffmpeg.exe" : "ffmpeg";
    private static final Path NICE = Path.of("/usr/bin/nice");
    private static CompletableFuture<Path> zukunft;
    private static Path ordner;
    /** Ein ffmpeg auf dem Rechner, das für Livestreams eigentlich zu alt ist. */
    private static Path vorhandenes;
    private static volatile boolean alt;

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

    /** Hat die Mod ihr eigenes ffmpeg schon heruntergeladen? */
    static boolean geladen() {
        return ordner != null && Files.exists(ordner.resolve("ffmpeg").resolve(PROGRAMM));
    }

    /** ffmpeg suchen oder (einmalig) besorgen; die Zukunft liefert den Pfad. */
    public static synchronized CompletableFuture<Path> holen() {
        if (zukunft == null || zukunft.isCompletedExceptionally()) {
            stand = Stand.SUCHT;
            zukunft = CompletableFuture.supplyAsync(() -> {
                try {
                    Path p = finden();
                    if (p == null) {
                        try {
                            p = herunterladen();
                        } catch (Exception e) {
                            p = vorhandenes; // ein altes ist besser als keins
                            if (p == null) {
                                throw e;
                            }
                            HandyErweiterung.LOG.warn("[HandyErweiterung] Nehme das alte ffmpeg {}: {}", p, e.toString());
                        }
                    }
                    kodiererWaehlen(p);
                    alt = p.equals(vorhandenes);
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

    /** Älter als 5.1? Dann heißen manche Schalter noch anders. */
    static boolean alt() {
        return alt;
    }

    // ------------------------------------------------------------------ suchen

    static Path finden() {
        if (ordner != null) {
            Path eigen = ordner.resolve("ffmpeg").resolve(PROGRAMM);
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
                Path p = Path.of(teil).resolve(PROGRAMM);
                if (Files.isExecutable(p) && geeignet(p)) {
                    return p;
                }
            }
        }
        for (String s : List.of("/opt/homebrew/bin/ffmpeg", "/usr/local/bin/ffmpeg", "/usr/bin/ffmpeg")) {
            Path p = Path.of(s);
            if (!windows() && Files.isExecutable(p) && geeignet(p)) {
                return p;
            }
        }
        return null;
    }

    private static boolean funktioniert(Path p) {
        return version(p) != null;
    }

    /** Läuft es und ist es neu genug? Ein zu altes wird für den Notfall gemerkt. */
    private static boolean geeignet(Path p) {
        String v = version(p);
        if (v != null && !neuGenug(v) && vorhandenes == null) {
            vorhandenes = p;
        }
        return v != null && neuGenug(v);
    }

    /** Was das Programm über sich sagt, oder null, wenn es nicht läuft. */
    private static String version(Path p) {
        try {
            Process pr = new ProcessBuilder(p.toString(), "-hide_banner", "-version").redirectErrorStream(true).start();
            String text = new String(pr.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return pr.waitFor(10, TimeUnit.SECONDS) && pr.exitValue() == 0 ? text : null;
        } catch (IOException | InterruptedException e) {
            return null;
        }
    }

    /** Ab 5.1 gibt es alle Schalter, die {@link MedienStrom} braucht. Ohne Versionsnummer (Entwicklerstände) gilt es als neu. */
    static boolean neuGenug(String ausgabe) {
        var m = java.util.regex.Pattern.compile("^ffmpeg version n?(\\d+)\\.(\\d+)").matcher(ausgabe);
        if (!m.find()) {
            return true;
        }
        int a = Integer.parseInt(m.group(1));
        return a > 5 || a == 5 && Integer.parseInt(m.group(2)) >= 1;
    }

    /**
     * Bereitet einen Start von ffmpeg vor. Unter Linux erbt es den Vorrang des Fadens, der es startet, und alles, was Chromium anstößt,
     * hat Vorrang vor dem Spiel. Ohne Ausgleich nehmen ein paar Umwandlungen Minecraft dann alle Kerne weg.
     */
    static ProcessBuilder starten(List<String> befehl) {
        return new ProcessBuilder(gleichrangig(befehl, vorrang()));
    }

    /** @param vorrang „nice“ des Fadens, negativ = geht vor */
    static List<String> gleichrangig(List<String> befehl, int vorrang) {
        if (vorrang >= 0 || !Files.isExecutable(NICE)) {
            return befehl;
        }
        List<String> b = new ArrayList<>(List.of(NICE.toString(), "-n", String.valueOf(-vorrang)));
        b.addAll(befehl);
        return b;
    }

    private static int vorrang() {
        try {
            String s = Files.readString(Path.of("/proc/thread-self/stat"));
            return Integer.parseInt(s.substring(s.lastIndexOf(')') + 2).split(" ")[16]);
        } catch (IOException | RuntimeException e) {
            return 0; // nicht Linux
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

    /** Das kleine Paket für dieses System, oder null. */
    static Paket kleinesPaket(String os, String arch) {
        String o = os.toLowerCase(Locale.ROOT);
        String a = arch.toLowerCase(Locale.ROOT);
        if (!a.equals("amd64") && !a.equals("x86_64")) {
            return null;
        }
        if (o.contains("win")) {
            return new Paket("ffmpeg-7.1.1-1.5.12-windows-x86_64.jar", "6a393c77e158d2d32aff3f985c4a8d2e7650cea7cc425cce703f90b3b3cf6cd5");
        }
        if (o.contains("linux")) {
            return new Paket("ffmpeg-7.1.1-1.5.12-linux-x86_64.jar", "cd1a18c46127f983d7cf14a41e6161c73bcafb1b985e350d06e73213ed6854fa");
        }
        return null;
    }

    private static Path herunterladen() throws Exception {
        Paket klein = kleinesPaket(System.getProperty("os.name"), System.getProperty("os.arch"));
        if (klein != null && ordner != null) {
            for (String server : KLEIN_SERVER) {
                try {
                    return kleinesHolen(server + KLEIN + klein.name(), klein);
                } catch (IOException e) {
                    HandyErweiterung.LOG.warn("[HandyErweiterung] Kleines ffmpeg-Paket nicht von {}: {}", server, e.toString());
                }
            }
        }
        return grossesHolen();
    }

    static Path kleinesHolen(String url, Paket klein) throws IOException, InterruptedException {
        stand = Stand.LAEDT;
        meldung = "Lade Video-Umwandler herunter";
        Path ziel = ordner.resolve("ffmpeg");
        Files.createDirectories(ziel);
        Path paket = ziel.resolve(klein.name() + ".teil");
        try {
            HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
            HttpResponse<InputStream> antwort = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5)).build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            if (antwort.statusCode() != 200) {
                antwort.body().close();
                throw new IOException("HTTP " + antwort.statusCode());
            }
            if (!speichern(antwort, paket).equals(klein.sha256())) {
                throw new IOException("Prüfsumme stimmt nicht – Download verworfen.");
            }
            prozent = -1;
            meldung = "Entpacke Video-Umwandler";
            Path fertig = null;
            try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(paket))) {
                ZipEntry e;
                while ((e = zip.getNextEntry()) != null) {
                    String n = e.getName().substring(e.getName().lastIndexOf('/') + 1);
                    boolean programm = n.equals("ffmpeg") || n.equals("ffmpeg.exe");
                    boolean bibliothek = n.matches("(av|sw)[a-z]+-\\d+\\.dll|lib(av|sw|va|drm)[a-z-]*\\.so(\\.\\d+)*");
                    if (e.isDirectory() || !programm && !bibliothek) {
                        continue;
                    }
                    Path p = ziel.resolve(n);
                    Files.copy(zip, p, StandardCopyOption.REPLACE_EXISTING);
                    if (programm) {
                        p.toFile().setExecutable(true);
                        fertig = p;
                    }
                }
            }
            if (fertig == null || !funktioniert(fertig)) {
                throw new IOException("ffmpeg aus dem kleinen Paket startet nicht.");
            }
            return fertig;
        } finally {
            Files.deleteIfExists(paket);
        }
    }

    /** Speichert eine Antwort, meldet den Fortschritt und liefert die SHA-256-Prüfsumme. */
    private static String speichern(HttpResponse<InputStream> antwort, Path ziel) throws IOException {
        long gesamt = antwort.headers().firstValueAsLong("content-length").orElse(-1);
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        try (InputStream ein = antwort.body(); var aus = Files.newOutputStream(ziel)) {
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
        return HexFormat.of().formatHex(md.digest());
    }

    private static Path grossesHolen() throws Exception {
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
        String ist = speichern(antwort, paket);
        if (!ist.equals(erwartet)) {
            Files.deleteIfExists(paket);
            throw new IOException("Prüfsumme von ffmpeg stimmt nicht – Download verworfen.");
        }
        meldung = "Entpacke ffmpeg";
        prozent = -1;
        Path fertig = ziel.resolve(PROGRAMM);
        if (name.endsWith(".zip")) {
            try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(paket))) {
                ZipEntry e;
                while ((e = zip.getNextEntry()) != null) {
                    if (!e.isDirectory() && e.getName().endsWith("/bin/" + PROGRAMM)) {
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
