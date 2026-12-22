package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import de.ja45.handy.mod.HandyMod;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Kamerafilter: im Sucher als Shader (snapfilter.fsh), beim Speichern dieselbe Rechnung auf der CPU.
 */
public enum Filter {
    NORMAL("Normal", 0xFF8E8E93),
    SW("S/W", 0xFFBDBDBD),
    SEPIA("Sepia", 0xFFC08A52),
    WARM("Warm", 0xFFFF9F43),
    KALT("Kalt", 0xFF64B5F6),
    NEON("Neon", 0xFFFF2D95),
    UNTERWASSER("Unterwasser", 0xFF1FA3C4),
    NETHER("Nether-Glut", 0xFFE0482B),
    NACHTSICHT("Nachtsicht", 0xFF5CE65C),
    RETRO("Retro-Pixel", 0xFFB28DFF);

    public final String name;
    public final int farbe;
    private RenderPipeline pipeline;

    Filter(String name, int farbe) {
        this.name = name;
        this.farbe = farbe;
    }

    public boolean minecraft() {
        return ordinal() >= UNTERWASSER.ordinal();
    }

    /**
     * Pipeline für den Sucher. Auch NORMAL nimmt den eigenen Shader: Das Weltbild ist am Horizont teils durchsichtig,
     * mit der normalen Minecraft-Pipeline wäre dort ein schwarzer Streifen.
     */
    public RenderPipeline pipeline() {
        if (pipeline == null) {
            pipeline = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                    .withLocation(HandyMod.id("pipeline/snapfilter_" + ordinal()))
                    .withFragmentShader(HandyMod.id("core/snapfilter"))
                    .withShaderDefine("FILTER", ordinal())
                    .build());
        }
        return pipeline;
    }

    /** Alle Pipelines anlegen (beim Start, damit der Shader mit den Ressourcen geladen wird). */
    public static void vorbereiten() {
        for (Filter f : values()) {
            f.pipeline();
        }
    }

    /**
     * Vertexfarbe für den Sucher. Nur der eigene Shader liest daraus die Zeit (Rotkanal); die normale
     * Minecraft-Pipeline multipliziert die Farbe aufs Bild – dort muss sie weiß sein, sonst wird das Bild
     * im 4-Sekunden-Takt blau/türkis.
     */
    public int sucherFarbe(long ms) {
        return this == NORMAL ? 0xFFFFFFFF : vertexFarbe(ms);
    }

    /** Zeitwert 0..1 für animierte Filter, als Rot-Anteil der Vertexfarbe. */
    public static int vertexFarbe(long ms) {
        int phase = (int) ((ms % 4000) * 255 / 4000);
        return 0xFF000000 | (phase << 16) | 0x00FFFF;
    }

    /**
     * Wendet den Filter auf ein ganzes Bild an (ARGB, Zeilen von oben). {@code zeit} wie im Sucher (0..1).
     * Liefert ein neues Feld; {@code voll} wird nicht verändert.
     */
    public int[] anwenden(int[] voll, int breite, int hoehe, float zeit) {
        int[] aus = new int[voll.length];
        double zeitRad = zeit * Math.PI * 2;
        float block = Math.max(4f, (float) Math.floor(hoehe / 90.0));
        for (int y = 0; y < hoehe; y++) {
            for (int x = 0; x < breite; x++) {
                // u/v wie im Shader: Texturkoordinaten, v nach oben (Textur steht auf dem Kopf)
                double u = (x + 0.5) / breite;
                double v = 1.0 - (y + 0.5) / hoehe;
                if (this == UNTERWASSER) {
                    double nu = u + Math.sin(v * 40.0 + zeitRad) * 0.004;
                    double nv = v + Math.cos(u * 30.0 + zeitRad) * 0.003;
                    u = nu;
                    v = nv;
                }
                if (this == RETRO) {
                    u = (Math.floor(u * breite / block) + 0.5) * block / breite;
                    v = (Math.floor(v * hoehe / block) + 0.5) * block / hoehe;
                }
                int sx = clamp((int) Math.floor(u * breite), breite - 1);
                int sy = clamp((int) Math.floor((1.0 - v) * hoehe), hoehe - 1);
                int p = voll[sy * breite + sx];
                float r = ((p >> 16) & 255) / 255f;
                float g = ((p >> 8) & 255) / 255f;
                float b = (p & 255) / 255f;
                float[] c = farbe(r, g, b);
                aus[y * breite + x] = 0xFF000000 | (k(c[0]) << 16) | (k(c[1]) << 8) | k(c[2]);
            }
        }
        return aus;
    }

    float[] farbe(float r, float g, float b) {
        float l = 0.299f * r + 0.587f * g + 0.114f * b;
        switch (this) {
            case SW -> {
                return new float[] {l, l, l};
            }
            case SEPIA -> {
                return new float[] {0.393f * r + 0.769f * g + 0.189f * b, 0.349f * r + 0.686f * g + 0.168f * b,
                        0.272f * r + 0.534f * g + 0.131f * b};
            }
            case WARM -> {
                return new float[] {r * 1.12f + 0.03f, g + 0.03f, b * 0.82f + 0.03f};
            }
            case KALT -> {
                return new float[] {r * 0.85f, g, b * 1.18f};
            }
            case NEON -> {
                float[] c = {l + (r - l) * 1.9f, l + (g - l) * 1.9f, l + (b - l) * 1.9f};
                for (int i = 0; i < 3; i++) {
                    c[i] = (c[i] - 0.5f) * 1.25f + 0.5f;
                }
                return c;
            }
            case UNTERWASSER -> {
                return new float[] {r * 0.55f, g * 0.85f + 0.05f, b * 1.1f + 0.12f};
            }
            case NETHER -> {
                return new float[] {mix(r, l * 1.5f + 0.1f), mix(g, l * 0.75f), mix(b, l * 0.35f)};
            }
            case NACHTSICHT -> {
                float n = 0.299f * (float) Math.sqrt(sat(r)) + 0.587f * (float) Math.sqrt(sat(g)) + 0.114f * (float) Math.sqrt(sat(b));
                return new float[] {n * 0.45f, n * 1.2f, n * 0.45f};
            }
            case RETRO -> {
                return new float[] {q(r), q(g), q(b)};
            }
            default -> {
                return new float[] {r, g, b};
            }
        }
    }

    private static float mix(float a, float b) {
        return a + (b - a) * 0.75f;
    }

    private static float q(float c) {
        return (float) Math.floor(sat(c) * 4f + 0.5f) / 4f;
    }

    private static float sat(float c) {
        return Math.max(0f, Math.min(1f, c));
    }

    private static int k(float c) {
        return Math.round(sat(c) * 255f);
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }
}
