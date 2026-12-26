package de.ja45.handy.erweiterung.webapp;

import com.mojang.blaze3d.platform.NativeImage;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.messenger.Bilder;
import de.ja45.handy.erweiterung.messenger.SnapKamera;
import de.ja45.handy.erweiterung.mitteilungen.Mitteilungen;
import de.ja45.handy.mod.HandyMod;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.cef.browser.CefBrowser;
import org.cef.callback.CefBeforeDownloadCallback;
import org.cef.callback.CefDownloadItem;
import org.cef.callback.CefDownloadItemCallback;
import org.cef.callback.CefFileDialogCallback;
import org.cef.handler.CefDialogHandler;
import org.cef.handler.CefDownloadHandler;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * Dateien für Discord: Beim Hochladen fragt das Handy, ob es ein Bild aus der eigenen Galerie oder eine Datei vom PC sein soll;
 * Heruntergeladenes landet im Downloads-Ordner. Geöffnet oder gestartet wird davon nie etwas von selbst.
 */
final class WebAppDateien {
    private static final int MAX_BILDER = 90;
    private static final int VORSCHAU = 256;
    private static final long MAX_DOWNLOAD = 600L * 1024 * 1024;
    private static boolean installiert;

    private static final ExecutorService ARBEIT = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "HandyMod-Dateien");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private WebAppDateien() {
    }

    private static WebApp appZu(CefBrowser b) {
        for (WebApp a : WebApps.alle()) {
            if (a.chat && a.tab() != null && a.tab().browser.getCefBrowser() == b) {
                return a;
            }
        }
        return null;
    }

    /** Einmal für alle Tabs; zuständig ist es nur für den von Discord. */
    static synchronized void installieren(org.cef.CefClient client) {
        if (installiert) {
            return;
        }
        installiert = true;
        client.addDialogHandler(new CefDialogHandler() {
            @Override
            public boolean onFileDialog(CefBrowser browser, FileDialogMode mode, String titel, String vorgabe, Vector<String> filter, Vector<String> endungen,
                    Vector<String> beschreibungen, CefFileDialogCallback antwort) {
                WebApp app = appZu(browser);
                if (app == null || mode == FileDialogMode.FILE_DIALOG_SAVE) {
                    return false;
                }
                boolean mehrere = mode == FileDialogMode.FILE_DIALOG_OPEN_MULTIPLE;
                Minecraft.getInstance().execute(() -> fragen(app, mehrere, antwort));
                return true;
            }
        });
        client.addDownloadHandler(new CefDownloadHandler() {
            @Override
            public boolean onBeforeDownload(CefBrowser browser, CefDownloadItem datei, String name, CefBeforeDownloadCallback antwort) {
                WebApp app = appZu(browser);
                if (app == null) {
                    return false;
                }
                try {
                    antwort.Continue(ziel(ordner(), name).toString(), false);
                } catch (IOException e) {
                    HandyErweiterung.LOG.warn("[HandyErweiterung] Download geht nicht", e);
                }
                return true;
            }

            @Override
            public void onDownloadUpdated(CefBrowser browser, CefDownloadItem datei, CefDownloadItemCallback antwort) {
                WebApp app = appZu(browser);
                if (app != null && datei.isComplete()) {
                    gespeichert(app, Path.of(datei.getFullPath()));
                }
            }
        });
    }

    // ------------------------------------------------------------------ Hochladen

    private static void fragen(WebApp app, boolean mehrere, CefFileDialogCallback antwort) {
        List<Path> bilder = eigeneBilder();
        List<WebAppFrage.Knopf> k = new ArrayList<>();
        if (!bilder.isEmpty()) {
            k.add(new WebAppFrage.Knopf("Handy-Galerie", true, () -> app.frage(WebAppFrage.bilder(bilder, p -> geben(antwort, List.of(p.toString())), antwort::Cancel))));
        }
        k.add(new WebAppFrage.Knopf("Datei vom PC", bilder.isEmpty(), () -> vomPc(mehrere, antwort)));
        k.add(new WebAppFrage.Knopf("Abbrechen", false, antwort::Cancel));
        app.frage(new WebAppFrage("Was möchtest du senden?", "", k, antwort::Cancel));
    }

    private static void geben(CefFileDialogCallback antwort, List<String> pfade) {
        antwort.Continue(new Vector<>(pfade));
    }

    private static void vomPc(boolean mehrere, CefFileDialogCallback antwort) {
        Thread t = new Thread(() -> { // das Fenster des Betriebssystems wartet auf den Nutzer, das Spiel nicht
            String wahl = null;
            try {
                wahl = TinyFileDialogs.tinyfd_openFileDialog("Datei senden", System.getProperty("user.home") + java.io.File.separator, null, null, mehrere);
            } catch (RuntimeException | LinkageError e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Dateiauswahl geht nicht: {}", e.toString());
            }
            if (wahl == null || wahl.isBlank()) {
                antwort.Cancel();
            } else {
                geben(antwort, List.of(wahl.split("\\|")));
            }
        }, "HandyMod-Dateiauswahl");
        t.setDaemon(true);
        t.start();
    }

    /** Fotos des Handys, Snaps und Minecraft-Screenshots, neueste zuerst. */
    static List<Path> eigeneBilder() {
        List<Path> alle = new ArrayList<>(SnapKamera.galerie());
        for (Path o : List.of(HandyMod.ordner().resolve("fotos"), Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots"))) {
            try (var s = Files.list(o)) {
                s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).forEach(alle::add);
            } catch (IOException e) {
                // Ordner gibt es noch nicht
            }
        }
        Map<Path, Long> zeit = new HashMap<>();
        alle.forEach(p -> zeit.put(p, p.toFile().lastModified()));
        alle.sort((a, b) -> Long.compare(zeit.get(b), zeit.get(a)));
        return List.copyOf(alle.subList(0, Math.min(MAX_BILDER, alle.size())));
    }

    private static final Map<Path, Bilder.Textur> VORSCHAUEN = new HashMap<>();
    private static int nummer;

    /** Kleines Vorschaubild; das erste Mal null, bis es im Hintergrund fertig ist. Screenshots in voller Größe würden ruckeln. */
    static Bilder.Textur vorschau(Path p) {
        if (!VORSCHAUEN.containsKey(p)) {
            VORSCHAUEN.put(p, null);
            ARBEIT.execute(() -> {
                try {
                    BufferedImage ganz = javax.imageio.ImageIO.read(p.toFile());
                    if (ganz == null) {
                        return;
                    }
                    double s = Math.min(1, VORSCHAU / (double) Math.min(ganz.getWidth(), ganz.getHeight()));
                    int b = Math.max(1, (int) Math.round(ganz.getWidth() * s));
                    int h = Math.max(1, (int) Math.round(ganz.getHeight() * s));
                    BufferedImage klein = new BufferedImage(b, h, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = klein.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(ganz, 0, 0, b, h, null);
                    g.dispose();
                    Minecraft.getInstance().execute(() -> {
                        NativeImage n = new NativeImage(b, h, false);
                        for (int y = 0; y < h; y++) {
                            for (int x = 0; x < b; x++) {
                                n.setPixel(x, y, klein.getRGB(x, y));
                            }
                        }
                        var id = HandyMod.id("discord_vorschau_" + ++nummer);
                        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Vorschau", n));
                        VORSCHAUEN.put(p, new Bilder.Textur(id, b, h));
                    });
                } catch (IOException | RuntimeException e) {
                    HandyErweiterung.LOG.debug("[HandyErweiterung] Vorschau {}: {}", p, e.toString());
                }
            });
        }
        return VORSCHAUEN.get(p);
    }

    // ------------------------------------------------------------------ Herunterladen

    private static Path ordner() throws IOException {
        String test = System.getProperty("handymod.downloads");
        Path p = test != null ? Path.of(test) : Path.of(System.getProperty("user.home"), "Downloads");
        Files.createDirectories(p);
        return p;
    }

    /** Freier Name im Ordner; aus dem Vorschlag der Seite bleibt nur, was in einen Dateinamen gehört. */
    static Path ziel(Path ordner, String vorschlag) {
        String n = vorschlag == null ? "" : vorschlag.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\x00-\\x1f<>:\"|?*]", "_").strip().replaceAll("^\\.+|[. ]+$", "");
        if (n.isEmpty() || n.replaceAll("\\..*", "").matches("(?i)con|prn|aux|nul|com\\d|lpt\\d")) {
            n = "datei" + (n.isEmpty() ? "" : "-" + n);
        }
        if (n.length() > 120) {
            n = n.substring(0, 60) + n.substring(n.length() - 60);
        }
        int punkt = n.lastIndexOf('.');
        String name = punkt > 0 ? n.substring(0, punkt) : n;
        String endung = punkt > 0 ? n.substring(punkt) : "";
        Path p = ordner.resolve(n);
        for (int i = 1; Files.exists(p); i++) {
            p = ordner.resolve(name + " (" + i + ")" + endung);
        }
        return p;
    }

    /** Lädt nur Anhänge von Discords eigenen Dateiservern. */
    static boolean erlaubt(String url) {
        try {
            URI u = URI.create(url);
            return "https".equals(u.getScheme()) && u.getHost() != null && u.getHost().matches("(cdn|media)\\.discordapp\\.(com|net)")
                    && u.getPath().startsWith("/attachments/");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static void laden(WebApp app, String url) {
        if (!erlaubt(url)) {
            return;
        }
        ARBEIT.execute(() -> {
            Path teil = null;
            try {
                URI u = URI.create(url);
                Path ziel = ziel(ordner(), URLDecoder.decode(u.getRawPath(), StandardCharsets.UTF_8));
                teil = ziel.resolveSibling(ziel.getFileName() + ".teil");
                HttpResponse<InputStream> r = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
                        .send(HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(60)).build(), HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream ein = r.body(); var aus = Files.newOutputStream(teil)) {
                    if (r.statusCode() != 200) {
                        throw new IOException("Server antwortet mit " + r.statusCode());
                    }
                    byte[] puffer = new byte[65536];
                    long ganz = 0;
                    for (int n; (n = ein.read(puffer)) > 0; ) {
                        aus.write(puffer, 0, n);
                        ganz += n;
                        if (ganz > MAX_DOWNLOAD) {
                            throw new IOException("zu groß");
                        }
                    }
                }
                Files.move(teil, ziel);
                gespeichert(app, ziel);
            } catch (IOException | RuntimeException e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Download: {}", e.toString());
                aufraeumen(teil);
                Minecraft.getInstance().execute(() -> Mitteilungen.hinzufuegen(app.name, app.symbol, "Download hat nicht geklappt", "Versuch es noch einmal.", null));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                aufraeumen(teil);
            }
        });
    }

    private static void aufraeumen(Path teil) {
        try {
            if (teil != null) {
                Files.deleteIfExists(teil);
            }
        } catch (IOException e) {
            // bleibt liegen
        }
    }

    private static void gespeichert(WebApp app, Path datei) {
        Minecraft.getInstance().execute(() -> Mitteilungen.hinzufuegen(app.name, app.symbol, datei.getFileName().toString(), "Gespeichert im Ordner „Downloads“", null));
    }
}
