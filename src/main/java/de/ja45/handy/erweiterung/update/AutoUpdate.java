package de.ja45.handy.erweiterung.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.erweiterung.storage.JsonDatei;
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
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;

/**
 * Auto-Update über GitHub-Releases.
 *
 * <ol>
 *   <li>Beim Start (im Hintergrund): neuestes Release von {@code repo} abfragen.</li>
 *   <li>Ist es neuer: {@code handymod-<v>.jar} und {@code .sha256} herunterladen, Prüfsumme vergleichen,
 *       im Ordner {@code mods/.handymod-update/} bereitlegen. Eine Mitteilung erscheint im Handy.</li>
 *   <li>Beim Beenden von Minecraft wird die alte JAR durch die neue ersetzt (unter Windows durch ein kleines
 *       Hilfsskript, weil die laufende JAR gesperrt ist). Ab dem nächsten Start läuft die neue Version.</li>
 * </ol>
 * Abschaltbar im AppStore oder mit {@code /handyupdate aus}.
 */
public final class AutoUpdate {
    public enum Stand { AUS, PRUEFT, AKTUELL, LAEDT, BEREIT, FEHLER, ENTWICKLUNG }

    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10)).build();
    private static String repo = "";
    private static String version = "0";
    private static JsonDatei<UpdateDaten> datei;
    private static UpdateDaten daten = new UpdateDaten();
    private static volatile Stand stand = Stand.AKTUELL;
    private static volatile String neueVersion;
    private static volatile String fehler;
    private static volatile Path bereit;
    private static boolean hakenGesetzt;
    private static long letztePruefung;
    /** Auch während des Spielens nachsehen – wer den ganzen Tag spielt, bekäme das Update sonst erst Tage später. */
    private static final long PRUEFEN_ALLE_MS = 60 * 60_000L;
    private static final long NACH_FEHLER_MS = 10 * 60_000L;
    /** Für Tests umstellbar. */
    static String api = "https://api.github.com";
    static String erlaubt = "https://github.com/";

    private AutoUpdate() {
    }

    public static void initialisieren(Path ordner) {
        datei = new JsonDatei<>(ordner.resolve("update.json"), UpdateDaten.class, UpdateDaten::new);
        daten = datei.laden();
        Properties p = new Properties();
        try (InputStream ein = AutoUpdate.class.getClassLoader().getResourceAsStream("handymod_update.properties")) {
            if (ein != null) {
                p.load(ein);
            }
        } catch (IOException ignored) {
            // ohne Datei kein Update
        }
        repo = p.getProperty("repo", "").trim();
        version = p.getProperty("version", HandyErweiterung.version()).trim();
        aufraeumen();
        wartendesUpdate();
        if (!daten.an) {
            stand = Stand.AUS;
            return;
        }
        pruefen(false); // auch wenn schon eins bereitliegt: vielleicht gibt es inzwischen ein noch neueres
    }

    /** Jeden Client-Tick: ab und zu nach Updates sehen. */
    public static void tick() {
        if (!daten.an || stand == Stand.ENTWICKLUNG || stand == Stand.PRUEFT || stand == Stand.LAEDT) {
            return;
        }
        long jetzt = System.currentTimeMillis();
        if (jetzt - letztePruefung > (stand == Stand.FEHLER ? NACH_FEHLER_MS : PRUEFEN_ALLE_MS)) {
            pruefen(false);
        }
    }

    /** Zuletzt gezeigte „Was ist neu“-Version. */
    public static String neuigkeitenGesehen() {
        return daten.gesehen;
    }

    public static void neuigkeitenGesehen(String v) {
        daten.gesehen = v;
        datei.speichern(daten);
    }

    public static boolean an() {
        return daten.an;
    }

    public static void setzen(boolean an) {
        daten.an = an;
        datei.speichern(daten);
        stand = !an ? Stand.AUS : bereit != null ? Stand.BEREIT : Stand.AKTUELL;
        if (an) {
            pruefen(true);
        }
    }

    public static Stand stand() {
        return stand;
    }

    public static String version() {
        return version;
    }

    public static String neueVersion() {
        return neueVersion;
    }

    public static String fehler() {
        return fehler;
    }

    public static String repo() {
        return repo;
    }

    /** Text für Anzeige im AppStore. */
    public static String beschreibung() {
        return switch (stand) {
            case AUS -> "Automatische Updates sind aus.";
            case PRUEFT -> "Suche nach Updates …";
            case AKTUELL -> "Version " + version + " ist aktuell.";
            case LAEDT -> "Lade Version " + neueVersion + " …";
            case BEREIT -> "Version " + neueVersion + " wird beim Beenden von Minecraft installiert.";
            case FEHLER -> "Update fehlgeschlagen: " + fehler;
            case ENTWICKLUNG -> "In der Entwicklungsumgebung gibt es keine Updates.";
        };
    }

    /** Neuestes Release abfragen und ggf. herunterladen (im Hintergrund). */
    public static void pruefen(boolean manuell) {
        if (repo.isEmpty() || stand == Stand.PRUEFT || stand == Stand.LAEDT) {
            return;
        }
        letztePruefung = System.currentTimeMillis();
        Optional<Path> eigene = eigeneJar();
        if (eigene.isEmpty()) {
            stand = Stand.ENTWICKLUNG;
            return;
        }
        stand = Stand.PRUEFT;
        CompletableFuture.runAsync(() -> {
            try {
                Path fertig = herunterladen(updateOrdner());
                if (fertig != null) {
                    bereitMelden(eigene.get(), fertig);
                }
            } catch (Exception e) {
                fehler = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                stand = bereit != null ? Stand.BEREIT : Stand.FEHLER;
                HandyErweiterung.LOG.warn("[HandyMod-Update] {}", fehler);
            }
        });
    }

    /**
     * Fragt das neueste Release ab und lädt es (mit Prüfsumme) nach {@code ordner}.
     * Liefert die fertige Datei oder null, wenn nichts Neueres da ist.
     */
    static Path herunterladen(Path ordner) throws Exception {
        JsonObject rel = JsonParser.parseString(holenText(api + "/repos/" + repo + "/releases/latest")).getAsJsonObject();
        String tag = rel.get("tag_name").getAsString();
        Path alt = bereit;
        String basis = alt != null && neueVersion != null ? neueVersion : version;
        if (!Version.neuer(tag, basis)) {
            stand = alt != null ? Stand.BEREIT : Stand.AKTUELL;
            HandyErweiterung.LOG.info("[HandyMod-Update] aktuell ({}; neuestes Release {})", version, tag);
            return null;
        }
        String v = tag.startsWith("v") ? tag.substring(1) : tag;
        String jarName = "handymod-" + v + ".jar";
        String jarUrl = null;
        String shaUrl = null;
        JsonArray assets = rel.getAsJsonArray("assets");
        for (JsonElement el : assets) {
            JsonObject a = el.getAsJsonObject();
            String n = a.get("name").getAsString();
            if (n.equals(jarName)) {
                jarUrl = a.get("browser_download_url").getAsString();
            } else if (n.equals(jarName + ".sha256")) {
                shaUrl = a.get("browser_download_url").getAsString();
            }
        }
        if (jarUrl == null || shaUrl == null) {
            throw new IOException("Release " + tag + " hat keine " + jarName + " mit .sha256");
        }
        if (!jarUrl.startsWith(erlaubt) || !shaUrl.startsWith(erlaubt)) {
            throw new IOException("Unerwartete Download-Adresse");
        }
        String vorher = neueVersion;
        neueVersion = v;
        stand = Stand.LAEDT;
        try {
            return laden(ordner, jarName, jarUrl, shaUrl, alt);
        } catch (Exception e) {
            neueVersion = alt != null ? vorher : v; // das schon geladene Update bleibt gültig
            throw e;
        }
    }

    private static Path laden(Path ordner, String jarName, String jarUrl, String shaUrl, Path alt) throws Exception {
        String erwartet = holenText(shaUrl).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        Files.createDirectories(ordner);
        Path teil = ordner.resolve(jarName + ".part");
        HttpResponse<Path> antwort = HTTP.send(anfrage(jarUrl).build(), HttpResponse.BodyHandlers.ofFile(teil));
        if (antwort.statusCode() != 200) {
            Files.deleteIfExists(teil);
            throw new IOException("Download HTTP " + antwort.statusCode());
        }
        String ist = sha256(teil);
        if (!ist.equals(erwartet)) {
            Files.deleteIfExists(teil);
            throw new IOException("Prüfsumme stimmt nicht – Update verworfen");
        }
        Path fertig = ordner.resolve(jarName + ".neu");
        Files.move(teil, fertig, StandardCopyOption.REPLACE_EXISTING);
        bereit = fertig;
        stand = Stand.BEREIT;
        if (alt != null && !alt.equals(fertig)) {
            Files.deleteIfExists(alt);
        }
        return fertig;
    }

    private static void bereitMelden(Path eigene, Path fertig) {
        String v = neueVersion;
        String jarName = "handymod-" + v + ".jar";
        HandyErweiterung.LOG.info("[HandyMod-Update] {} bereit, Installation beim Beenden", jarName);
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.execute(() -> Mitteilungen.hinzufuegen("Update", "app_appstore", "HandyMod " + v,
                    "Wird beim Beenden von Minecraft installiert.", () -> de.ja45.handy.erweiterung.integration.HandyIntegration
                            .oeffnen(new de.ja45.handy.erweiterung.appstore.ui.AppStoreSeite())));
        }
        installierenBeimBeenden(eigene);
    }

    /** Für Tests. */
    static void testEinstellen(String apiBasis, String erlaubtePraefix, String repoName, String aktuelleVersion) {
        api = apiBasis;
        erlaubt = erlaubtePraefix;
        repo = repoName;
        version = aktuelleVersion;
        stand = Stand.AKTUELL;
        bereit = null;
        neueVersion = null;
    }

    // ------------------------------------------------------------------ Austausch beim Beenden

    private static synchronized void installierenBeimBeenden(Path alt) {
        if (hakenGesetzt) {
            return;
        }
        hakenGesetzt = true;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            // Erst jetzt nachsehen, was bereitliegt: vielleicht kam inzwischen ein neueres dazu oder Updates wurden ausgeschaltet
            Path neu = bereit;
            if (neu == null || !daten.an) {
                return;
            }
            Path ziel = alt.resolveSibling(neu.getFileName().toString().replaceAll("\\.neu$", ""));
            try {
                if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
                    if (!helferStarten(alt, neu, ziel)) {
                        windowsSkript(alt, neu, ziel);
                    }
                } else {
                    Files.move(neu, ziel, StandardCopyOption.REPLACE_EXISTING);
                    if (!alt.equals(ziel)) {
                        Files.deleteIfExists(alt);
                    }
                }
            } catch (Exception e) {
                System.err.println("[HandyMod-Update] Installation fehlgeschlagen: " + e);
            }
        }, "HandyMod-Update"));
    }

    /**
     * Windows sperrt die laufende JAR. Deshalb startet hier ein unsichtbares Java-Hilfsprogramm ({@code javaw},
     * kein Fenster, keine Eingabeaufforderung), das auf das Ende von Minecraft wartet und dann tauscht.
     * Die Hilfsklasse wird vorher in den Update-Ordner kopiert, damit keine JAR durch sie gesperrt wird.
     */
    private static boolean helferStarten(Path alt, Path neu, Path ziel) {
        try {
            Path java = Path.of(System.getProperty("java.home"), "bin", "javaw.exe");
            if (!Files.isRegularFile(java)) {
                java = Path.of(System.getProperty("java.home"), "bin", "java.exe");
            }
            if (!Files.isRegularFile(java)) {
                return false;
            }
            String name = UpdateHelfer.class.getName().replace('.', '/') + ".class";
            Path cp = neu.getParent().resolve("helfer");
            Path klasse = cp.resolve(name);
            Files.createDirectories(klasse.getParent());
            try (InputStream ein = AutoUpdate.class.getClassLoader().getResourceAsStream(name)) {
                if (ein == null) {
                    return false;
                }
                Files.copy(ein, klasse, StandardCopyOption.REPLACE_EXISTING);
            }
            new ProcessBuilder(java.toString(), "-Xmx32m", "-cp", cp.toString(), UpdateHelfer.class.getName(),
                    String.valueOf(ProcessHandle.current().pid()), alt.toString(), neu.toString(), ziel.toString())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Ersatzweg, falls kein javaw gefunden wird: ein kleines Skript wartet, bis Minecraft zu ist, und tauscht dann. */
    private static void windowsSkript(Path alt, Path neu, Path ziel) throws IOException {
        Path bat = neu.getParent().resolve("installieren.bat");
        String s = "@echo off\r\n"
                + "set /a n=0\r\n"
                + ":warte\r\n"
                + "del /f /q \"" + alt + "\" >nul 2>&1\r\n"
                + "if exist \"" + alt + "\" (\r\n"
                + "  set /a n+=1\r\n"
                + "  if %n% geq 120 goto ende\r\n"
                + "  timeout /t 1 /nobreak >nul\r\n"
                + "  goto warte\r\n"
                + ")\r\n"
                + "move /y \"" + neu + "\" \"" + ziel + "\" >nul\r\n"
                + ":ende\r\n"
                + "(goto) 2>nul & del \"%~f0\"\r\n";
        Files.writeString(bat, s, StandardCharsets.ISO_8859_1);
        new ProcessBuilder("cmd.exe", "/c", "start", "\"HandyMod-Update\"", "/min", bat.toString()).start();
    }

    /** Reste früherer Updates entfernen; liegt noch eine fertige Datei da (Absturz), beim Beenden installieren. */
    private static void aufraeumen() {
        try {
            Path ordner = updateOrdner();
            if (!Files.isDirectory(ordner)) {
                return;
            }
            try (var liste = Files.list(ordner)) {
                for (Path p : liste.toList()) {
                    if (p.getFileName().toString().endsWith(".part")) {
                        Files.deleteIfExists(p);
                    }
                }
            }
        } catch (IOException ignored) {
            // nicht wichtig
        }
    }

    /**
     * Liegt noch ein fertiges Update vom letzten Mal da (z. B. weil der Launcher das Hilfsskript beendet hat)?
     * Dann beim nächsten Beenden erneut installieren.
     */
    private static boolean wartendesUpdate() {
        Optional<Path> eigene = eigeneJar();
        Path ordner = updateOrdner();
        if (eigene.isEmpty() || !Files.isDirectory(ordner)) {
            return false;
        }
        try (var liste = Files.list(ordner)) {
            for (Path p : liste.toList()) {
                String n = p.getFileName().toString();
                if (!n.startsWith("handymod-") || !n.endsWith(".jar.neu")) {
                    continue;
                }
                String v = n.substring("handymod-".length(), n.length() - ".jar.neu".length());
                if (Version.neuer(v, version)) {
                    neueVersion = v;
                    bereit = p;
                    stand = Stand.BEREIT;
                    installierenBeimBeenden(eigene.get());
                    return true;
                }
                Files.deleteIfExists(p);
            }
        } catch (IOException ignored) {
            // nicht wichtig
        }
        return false;
    }

    // ------------------------------------------------------------------ Hilfen

    /** Pfad der laufenden HandyMod-JAR (leer in der Entwicklungsumgebung). */
    static Optional<Path> eigeneJar() {
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer("handymod");
        if (mod.isEmpty()) {
            return Optional.empty();
        }
        List<Path> pfade = mod.get().getOrigin().getKind() == net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH
                ? mod.get().getOrigin().getPaths() : List.of();
        for (Path p : pfade) {
            if (Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    private static Path updateOrdner() {
        return FabricLoader.getInstance().getGameDir().resolve("mods").resolve(".handymod-update");
    }

    private static HttpRequest.Builder anfrage(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
                .header("User-Agent", "HandyMod-Updater/" + version).header("Accept", "application/vnd.github+json");
    }

    private static String holenText(String url) throws IOException, InterruptedException {
        HttpResponse<String> r = HTTP.send(anfrage(url).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() == 404) {
            throw new IOException("Noch kein Release auf GitHub");
        }
        if (r.statusCode() != 200) {
            throw new IOException("GitHub antwortet mit HTTP " + r.statusCode());
        }
        return r.body();
    }

    static String sha256(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream ein = Files.newInputStream(p)) {
            byte[] puffer = new byte[65536];
            int n;
            while ((n = ein.read(puffer)) > 0) {
                md.update(puffer, 0, n);
            }
        }
        return HexFormat.of().formatHex(md.digest());
    }
}
