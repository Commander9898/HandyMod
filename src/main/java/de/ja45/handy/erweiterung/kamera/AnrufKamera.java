package de.ja45.handy.erweiterung.kamera;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.messenger.leitung.Gespraech;
import de.ja45.handy.erweiterung.messenger.leitung.Stufen;
import de.ja45.handy.mod.HandyMod;
import java.util.ArrayDeque;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Kamera für Videoanrufe: Die Grafikkarte schneidet das Kamerabild zu und verkleinert es gleich auf die Größe, die
 * gerade verschickt wird; gelesen wird es verzögert über mehrere Puffer, damit Minecraft nie darauf warten muss.
 * Läuft auch weiter, wenn das Handy zu ist – der andere sieht dich also beim Spielen.
 */
public final class AnrufKamera {
    private static final int PUFFER = 4;

    private static RenderPipeline pipeline;
    private static RenderPipeline schirmPipeline;
    /** Statt der Kamera den ganzen Minecraft-Bildschirm schicken. */
    private static boolean bildschirm;
    private static TextureTarget klein;
    private static final ArrayDeque<GpuBuffer> FREI = new ArrayDeque<>();
    private static int pufferGroesse;
    private static int unterwegs;
    private static final ArrayDeque<byte[]> SPEICHER = new ArrayDeque<>();
    private static Gespraech gespraech;
    private static long naechstes;
    private static long letztesBild;
    private static int letzteNr;
    private static volatile long aufnahmen;

    private AnrufKamera() {
    }

    private static RenderPipeline vorbereiten(String name) {
        return RenderPipelines.register(RenderPipeline.builder()
                .withLocation(HandyMod.id("pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(HandyMod.id("core/" + name))
                .withSampler("InSampler")
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .build());
    }

    /** Dieses Gespräch bekommt ab jetzt Bilder – von der Kamera oder vom ganzen Bildschirm; null = keine mehr. */
    public static void fuer(Gespraech g, boolean schirm) {
        if (g != null) {
            g.quer(schirm);
        }
        if (bildschirm != schirm) {
            bildschirm = schirm;
            naechstes = 0;
        }
        if (gespraech != g) {
            gespraech = g;
            naechstes = 0;
        }
    }

    public static long aufnahmen() {
        return aufnahmen;
    }

    /** Vor jedem Bild: braucht der Anruf gerade die Kamera? Dann {@link KameraLive} wach halten. */
    static void vorBild() {
        Gespraech g = gespraech;
        if (g == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        g.spielFps(luft(mc, g));
        if (bildschirm) {
            g.quelle(Math.min(mc.getMainRenderTarget().height, mc.getMainRenderTarget().width * 9 / 16));
            return;
        }
        int hoehe = Math.round(mc.getMainRenderTarget().height * 0.92f);
        g.quelle(Math.min(mc.getMainRenderTarget().width, hoehe * 9 / 16));
        KameraLive.anruf(g.kameraFps());
    }

    private static long keine60Bis;

    /**
     * Wie viel Luft Minecraft hat. Mit VSync oder fps-Grenze sieht man nur die Grenze, nicht was der PC könnte: Erreicht
     * er sie, darf die Kamera 60 Bilder versuchen; schafft er es dann nicht mehr, ist eine Minute Pause damit.
     */
    private static int luft(Minecraft mc, Gespraech g) {
        int fps = mc.getFps();
        int grenze = mc.options.framerateLimit().get();
        if (mc.options.enableVsync().get() && mc.getWindow().getRefreshRate() > 0) {
            grenze = Math.min(grenze, mc.getWindow().getRefreshRate());
        }
        if (grenze < 50 || grenze > 100) {
            return fps;
        }
        long jetzt = System.currentTimeMillis();
        if (fps < grenze * 0.93) {
            if (g.kameraFps() > 30) {
                keine60Bis = jetzt + 60_000;
            }
            return Math.min(fps, 59);
        }
        return jetzt > keine60Bis ? Math.max(fps, 100) : Math.min(fps, 59);
    }

    /** Nach dem Zeichnen der Welt: ist ein neues Kamerabild fällig, wird es abgeholt. */
    static void nachBild() {
        Gespraech g = gespraech;
        int fps = g == null ? 0 : g.kameraFps();
        if (fps <= 0 || bildschirm) {
            return;
        }
        TextureTarget bild = KameraLive.sucherBild();
        int nr = KameraLive.bildNr();
        if (bild == null || nr == letzteNr) {
            return;
        }
        long nun = System.nanoTime();
        long abstand = 1_000_000_000L / fps;
        // Selfie-Bilder entstehen schon im richtigen Takt, die Rückkamera liefert mit jedem Spielbild eins
        if (KameraLive.eigenerTakt() ? nun - letztesBild < abstand * 0.6 : nun < naechstes - abstand / 8) {
            return;
        }
        if (unterwegs >= PUFFER) {
            return;
        }
        naechstes = Math.max(naechstes + abstand, nun - abstand / 2);
        letztesBild = nun;
        letzteNr = nr;
        abholen(g, bild);
    }

    /**
     * Ganz am Ende eines Bildes, wenn auch alle Anzeigen gezeichnet sind: ist der Bildschirm geteilt, geht er so raus. Ohne
     * Welt (Hauptmenü, Serverliste mit Adressen) nicht.
     */
    public static void bildFertig() {
        Gespraech g = gespraech;
        if (g == null || !bildschirm || Minecraft.getInstance().level == null) {
            return;
        }
        int fps = g.kameraFps();
        long nun = System.nanoTime();
        long abstand = 1_000_000_000L / Math.max(1, fps);
        if (fps <= 0 || nun < naechstes - abstand / 8 || unterwegs >= PUFFER) {
            return;
        }
        naechstes = Math.max(naechstes + abstand, nun - abstand / 2);
        abholen(g, Minecraft.getInstance().getMainRenderTarget());
    }

    private static void abholen(Gespraech g, RenderTarget bild) {
        try {
            holen(g, bild, g.wahlB(), g.wahlH());
        } catch (RuntimeException e) {
            HandyErweiterung.LOG.warn("[HandyErweiterung] Anruf-Kamera", e);
            gespraech = null; // nicht bei jedem Bild wieder versuchen
        }
    }

    private static void holen(Gespraech g, RenderTarget quelle, int b, int h) {
        if (klein == null) {
            klein = new TextureTarget("HandyMod Anruf", b, h, false);
        } else if (klein.width != b || klein.height != h) {
            klein.resize(b, h);
        }
        RenderPipeline p0;
        if (bildschirm) {
            p0 = schirmPipeline == null ? schirmPipeline = vorbereiten("anrufschirm") : schirmPipeline;
        } else {
            p0 = pipeline == null ? pipeline = vorbereiten("anrufbild") : pipeline;
        }
        var geraet = RenderSystem.getDevice();
        try (var pass = geraet.createCommandEncoder().createRenderPass(() -> "HandyMod Anrufbild", klein.getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(p0);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("InSampler", quelle.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
        int groesse = b * h * 4;
        if (pufferGroesse != groesse) {
            FREI.forEach(GpuBuffer::close);
            FREI.clear();
            pufferGroesse = groesse;
        }
        GpuBuffer p = FREI.pollFirst();
        if (p == null) {
            p = geraet.createBuffer(() -> "HandyMod Anruf", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, groesse);
        }
        final GpuBuffer puffer = p;
        final long zeit = System.nanoTime() / 1_000_000;
        unterwegs++;
        geraet.createCommandEncoder().copyTextureToBuffer(klein.getColorTexture(), puffer, 0, () -> {
            unterwegs--;
            byte[] roh = speicher(groesse);
            try (var sicht = geraet.createCommandEncoder().mapBuffer(puffer, true, false)) {
                sicht.data().get(0, roh);
            } catch (RuntimeException e) {
                puffer.close();
                return;
            }
            if (pufferGroesse == groesse) {
                FREI.addLast(puffer);
            } else {
                puffer.close();
            }
            aufnahmen++;
            byte[] alt = g.kamerabild(roh, b, h, zeit);
            if (alt != null && SPEICHER.size() < 3) {
                SPEICHER.addLast(alt);
            }
        }, 0);
    }

    private static byte[] speicher(int groesse) {
        byte[] s;
        while ((s = SPEICHER.pollFirst()) != null) {
            if (s.length == groesse) {
                return s;
            }
        }
        return new byte[groesse];
    }
}
