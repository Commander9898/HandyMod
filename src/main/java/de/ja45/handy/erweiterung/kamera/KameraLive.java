package de.ja45.handy.erweiterung.kamera;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.mod.Kamera;
import de.ja45.handy.mod.Toene;
import de.ja45.handy.mod.ui.Zeichner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/**
 * Echte Handykamera: Der Sucher zeigt live, was in der Bildmitte (am Fadenkreuz) zu sehen ist – ohne Handy,
 * Hotbar oder andere Anzeigen. Das Foto ist genau dieser Ausschnitt.
 *
 * Selfie: Jedes dritte Bild rendert Minecraft die Welt kurz aus der Frontkamera (vor dem Gesicht). Dieses Bild
 * kommt in den Sucher, auf dem Bildschirm bleibt das letzte normale Bild stehen – man merkt davon nur, dass die
 * Welt in diesem Modus etwas weniger Bilder pro Sekunde hat.
 *
 * Zoom: genauso – jedes dritte Bild wird mit engerem Blickwinkel gerendert. So bleibt auch 8× scharf, statt nur
 * Pixel zu vergrößern.
 */
public final class KameraLive {
    public static final float[] ZOOM = {1f, 2f, 4f, 8f};
    /** Selfie: mehr würde nur noch das halbe Gesicht zeigen. */
    private static final float MAX_SELFIE = 3f;
    /** Selfie: fester Blickwinkel, damit es bei jeder Sichtfeld-Einstellung gleich aussieht. */
    public static final float SELFIE_WINKEL = 70f;
    /** Abstand der Selfie-Kamera zu den Augen (Blöcke). */
    public static final float SELFIE_ABSTAND = 1.35f;
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("'foto_'yyyyMMdd_HHmmss");
    private static final int EXTRA_JEDES = 3;

    private static boolean selfie;
    private static float zoom = 1f;
    private static float seitenverhaeltnis = 0.75f;
    private static long sichtbarBis;
    private static long bildZaehler;
    private static boolean selfieBild;
    private static boolean zoomBild;
    private static boolean normalGueltig;
    private static boolean rueckGueltig;
    private static boolean selfieGueltig;
    private static CameraType gemerkt;
    private static long blitz;
    /** Abstand der Selfie-Kamera zum Kopf (für Hut, Brille usw. im Messenger). */
    public static volatile float selfieAbstand = 4f;

    private static int[] rueckAusschnitt;
    private static int[] frontAusschnitt;
    private static TextureTarget rueck;
    private static TextureTarget front;
    private static TextureTarget normal;

    private KameraLive() {
    }

    // ------------------------------------------------------------------ Zustand für die Seite

    /** Die Kameraseite ist gerade zu sehen; {@code verhaeltnis} = Breite / Höhe des Suchers. */
    public static void sichtbar(float verhaeltnis) {
        long jetzt = System.currentTimeMillis();
        if (jetzt > sichtbarBis + 1000) {
            zoom = 1f; // Kamera neu geöffnet (auch beim Videoanruf): ohne alten Zoom anfangen
            SelfieWinkel.zuruecksetzen();
        }
        sichtbarBis = jetzt + 250;
        seitenverhaeltnis = Math.max(0.3f, Math.min(3f, verhaeltnis));
    }

    static boolean aktiv() {
        return System.currentTimeMillis() < sichtbarBis && Minecraft.getInstance().level != null;
    }

    public static boolean selfie() {
        return selfie;
    }

    public static void umschalten() {
        selfie = !selfie;
        zoom = 1f;
        selfieGueltig = false;
        normalGueltig = false;
    }

    /** Für Tests und zum Zurücksetzen. */
    public static void setzeSelfie(boolean an) {
        if (selfie != an) {
            umschalten();
        }
    }

    public static float zoom() {
        return zoom;
    }

    public static float maxZoom() {
        return selfie ? MAX_SELFIE : ZOOM[ZOOM.length - 1];
    }

    public static void setzeZoom(float z) {
        zoom = Math.max(1f, Math.min(maxZoom(), z));
        if (zoom < 1.03f) {
            zoom = 1f;
        }
    }

    /** Stufenlos mit dem Mausrad. */
    public static void zoomRad(double delta) {
        setzeZoom(zoom * (float) Math.pow(1.15, delta));
    }

    /** Blickwinkel (Grad) für das gerade laufende Bild. */
    public static float blickwinkel(float grad) {
        if (selfieBild) {
            grad = SELFIE_WINKEL;
        }
        if (!selfieBild && !zoomBild || zoom <= 1f) {
            return grad;
        }
        return (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(grad) / 2) / zoom));
    }

    /** Läuft gerade ein Zoom-Bild? Dann ohne Hand rendern – sie wäre sonst riesig im Weg. */
    public static boolean zoomBild() {
        return zoomBild;
    }

    /** Zoom-Knöpfe; der aktive zeigt den genauen Wert (z. B. „2,6×“). */
    public static void zoomLeiste(Zeichner z, int mitteX, int y) {
        int n = 0;
        int aktiv = 0;
        for (float s : ZOOM) {
            if (s <= maxZoom()) {
                if (zoom >= s - 0.01f) {
                    aktiv = n;
                }
                n++;
            }
        }
        int pw = 22;
        int x = mitteX - (n * pw + (n - 1) * 3) / 2;
        for (int i = 0; i < n; i++) {
            boolean an = i == aktiv;
            float wert = an ? zoom : ZOOM[i];
            String t = Math.abs(wert - Math.round(wert)) < 0.05f ? String.valueOf(Math.round(wert))
                    : String.format(java.util.Locale.GERMANY, "%.1f", wert);
            int px = x + i * (pw + 3);
            z.rund(px, y, pw, 13, 6.5f, an ? 0xE0000000 : 0x80000000);
            z.textMitte(t + "×", px + pw / 2, y + 3, an ? 0xFFFFD60A : 0xFFFFFFFF);
            float stufe = ZOOM[i];
            z.klickbar(px, y, pw, 13, () -> setzeZoom(stufe));
        }
    }

    public static long blitz() {
        return blitz;
    }

    /** Das Bild für den Sucher, oder null, solange noch keins da ist. */
    public static TextureTarget sucherBild() {
        if (selfie) {
            return selfieGueltig ? front : null;
        }
        return rueckGueltig ? rueck : null;
    }

    /** Ausschnitt {x, y (von oben), breite, höhe} im Sucherbild, in Pixeln. */
    public static int[] ausschnitt() {
        return selfie ? frontAusschnitt : rueckAusschnitt;
    }

    // ------------------------------------------------------------------ vom Mixin um renderLevel herum

    public static void vorWelt() {
        if (selfieBild) {
            // renderLevel lief im letzten Bild nicht (z. B. kein Level) – Kamera zurückstellen
            Minecraft.getInstance().options.setCameraType(gemerkt);
        }
        selfieBild = false;
        zoomBild = false;
        if (!aktiv() || !selfie && zoom <= 1f) {
            normalGueltig = false; // nie ein altes Bild auf den Bildschirm zurückholen
            return;
        }
        bildZaehler++;
        if (normalGueltig && bildZaehler % EXTRA_JEDES == 0) {
            if (!selfie) {
                zoomBild = true;
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            gemerkt = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            selfieBild = true;
        }
    }

    /** Breite / Höhe des Suchers, der gerade zu sehen ist. */
    static float verhaeltnis() {
        return seitenverhaeltnis;
    }

    public static boolean selfieBild() {
        return selfieBild;
    }

    public static void nachWelt() {
        Minecraft mc = Minecraft.getInstance();
        if (selfieBild) {
            mc.options.setCameraType(gemerkt);
        }
        if (!aktiv()) {
            selfieBild = false;
            zoomBild = false;
            return;
        }
        RenderTarget haupt = mc.getMainRenderTarget();
        int w = haupt.width;
        int h = haupt.height;
        int ch = Math.round(h * 0.92f);
        int cw = Math.round(ch * seitenverhaeltnis);
        if (cw > w) {
            cw = w;
            ch = Math.round(cw / seitenverhaeltnis);
        }
        cw = Math.max(8, cw);
        ch = Math.max(8, Math.min(h, ch));
        int cx = (w - cw) / 2;
        int cy = (h - ch) / 2;
        var enc = RenderSystem.getDevice().createCommandEncoder();
        // Hinweis: copyTextureToTexture kopiert nur ab (0,0) zuverlässig – deshalb immer das ganze Bild kopieren
        // und den Ausschnitt erst beim Anzeigen bzw. Speichern nehmen.
        if (selfieBild) {
            front = bereit(front, "HandyMod Selfie", w, h);
            enc.copyTextureToTexture(haupt.getColorTexture(), front.getColorTexture(), 0, 0, 0, 0, 0, w, h);
            frontAusschnitt = new int[] {cx, cy, cw, ch};
            selfieGueltig = true;
            if (mc.player != null) {
                selfieAbstand = (float) mc.gameRenderer.getMainCamera().position().distanceTo(mc.player.getEyePosition());
            }
            // Auf dem Bildschirm das letzte normale Bild zeigen
            enc.copyTextureToTexture(normal.getColorTexture(), haupt.getColorTexture(), 0, 0, 0, 0, 0, w, h);
            selfieBild = false;
            return;
        }
        if (zoomBild) {
            rueck = bereit(rueck, "HandyMod Kamera", w, h);
            enc.copyTextureToTexture(haupt.getColorTexture(), rueck.getColorTexture(), 0, 0, 0, 0, 0, w, h);
            rueckAusschnitt = new int[] {cx, cy, cw, ch};
            rueckGueltig = true;
            enc.copyTextureToTexture(normal.getColorTexture(), haupt.getColorTexture(), 0, 0, 0, 0, 0, w, h);
            zoomBild = false;
            return;
        }
        if (selfie || zoom > 1f) {
            normal = bereit(normal, "HandyMod Normalbild", w, h);
            enc.copyTextureToTexture(haupt.getColorTexture(), normal.getColorTexture(), 0, 0, 0, 0, 0, w, h);
            normalGueltig = true;
        } else {
            rueck = bereit(rueck, "HandyMod Kamera", w, h);
            enc.copyTextureToTexture(haupt.getColorTexture(), rueck.getColorTexture(), 0, 0, 0, 0, 0, w, h);
            rueckAusschnitt = new int[] {cx, cy, cw, ch};
            rueckGueltig = true;
        }
    }

    private static TextureTarget bereit(TextureTarget t, String name, int w, int h) {
        if (t == null) {
            return new TextureTarget(name, w, h, false);
        }
        if (t.width != w || t.height != h) {
            t.resize(w, h);
        }
        return t;
    }

    // ------------------------------------------------------------------ Foto

    /** Speichert das aktuelle Sucherbild als PNG im Fotos-Ordner des Handys. */
    public static void ausloesen() {
        TextureTarget bild = sucherBild();
        int[] a = ausschnitt();
        if (bild == null || a == null) {
            return;
        }
        blitz = System.currentTimeMillis();
        Screenshot.takeScreenshot(bild, voll -> java.util.concurrent.CompletableFuture.runAsync(() -> {
            try (voll; com.mojang.blaze3d.platform.NativeImage img = new com.mojang.blaze3d.platform.NativeImage(a[2], a[3], false)) {
                for (int y = 0; y < a[3]; y++) {
                    for (int x = 0; x < a[2]; x++) {
                        img.setPixel(x, y, voll.getPixel(Math.min(voll.getWidth() - 1, a[0] + x), Math.min(voll.getHeight() - 1, a[1] + y)) | 0xFF000000);
                    }
                }
                Path ordner = Kamera.ordner();
                String basis = LocalDateTime.now().format(NAME);
                Path ziel = ordner.resolve(basis + ".png");
                for (int i = 2; Files.exists(ziel); i++) {
                    ziel = ordner.resolve(basis + "_" + i + ".png");
                }
                img.writeToFile(ziel);
                HandyErweiterung.LOG.info("[HandyErweiterung] Foto gespeichert: {}", ziel.getFileName());
            } catch (Exception e) {
                HandyErweiterung.LOG.warn("[HandyErweiterung] Foto konnte nicht gespeichert werden", e);
            }
        }));
        try {
            Toene.spielen("tropfen");
        } catch (RuntimeException ignored) {
            // Ton ist nicht wichtig
        }
    }
}
