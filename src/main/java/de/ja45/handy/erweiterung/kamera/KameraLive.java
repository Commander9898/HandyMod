package de.ja45.handy.erweiterung.kamera;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.mod.Kamera;
import de.ja45.handy.mod.Toene;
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
 */
public final class KameraLive {
    public static final float[] ZOOM = {1f, 2f, 4f};
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("'foto_'yyyyMMdd_HHmmss");
    private static final int SELFIE_JEDES = 3;

    private static boolean selfie;
    private static int zoomStufe;
    private static float seitenverhaeltnis = 0.75f;
    private static long sichtbarBis;
    private static long bildZaehler;
    private static boolean selfieBild;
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
        sichtbarBis = System.currentTimeMillis() + 250;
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
        selfieGueltig = false;
        normalGueltig = false;
    }

    /** Für Tests und zum Zurücksetzen. */
    public static void setzeSelfie(boolean an) {
        if (selfie != an) {
            umschalten();
        }
    }

    public static int zoomStufe() {
        return zoomStufe;
    }

    public static void zoom(int stufe) {
        zoomStufe = Math.max(0, Math.min(ZOOM.length - 1, stufe));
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
        if (!aktiv() || !selfie) {
            return;
        }
        bildZaehler++;
        if (normalGueltig && bildZaehler % SELFIE_JEDES == 0) {
            Minecraft mc = Minecraft.getInstance();
            gemerkt = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            selfieBild = true;
        }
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
            return;
        }
        RenderTarget haupt = mc.getMainRenderTarget();
        int w = haupt.width;
        int h = haupt.height;
        float zoom = selfie ? 1f : ZOOM[zoomStufe];
        int ch = Math.round(h * 0.92f / zoom);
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
        if (selfie) {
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
