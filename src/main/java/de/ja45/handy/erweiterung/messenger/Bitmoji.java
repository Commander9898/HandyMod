package de.ja45.handy.erweiterung.messenger;

import com.mojang.blaze3d.platform.NativeImage;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.Zeichner;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

/**
 * „Bitmojis“ aus den echten Minecraft-Skins: Kopf (mit Hut-Ebene) als Profilbild und die ganze Figur von vorn
 * für die Karte. Skins werden nur von textures.minecraft.net geladen und im Speicher gehalten.
 */
public final class Bitmoji {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Map<String, Identifier> TEXTUREN = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> LAEDT = new ConcurrentHashMap<>();
    private static int nummer;

    private Bitmoji() {
    }

    /** Skin-Textur (64×64) – solange sie lädt oder fehlt, der Standard-Skin passend zur UUID. */
    public static Identifier skin(UUID uuid, String url) {
        if (url != null && url.startsWith("https://textures.minecraft.net/")) {
            Identifier t = TEXTUREN.get(url);
            if (t != null) {
                return t;
            }
            if (LAEDT.putIfAbsent(url, true) == null) {
                laden(url);
            }
        }
        return DefaultPlayerSkin.get(uuid == null ? new UUID(0, 0) : uuid).body().texturePath();
    }

    private static void laden(String url) {
        HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray()).thenAccept(r -> {
                    if (r.statusCode() != 200 || r.body().length > 200_000) {
                        return;
                    }
                    Minecraft.getInstance().execute(() -> {
                        try {
                            NativeImage img = NativeImage.read(r.body());
                            if (img.getWidth() != 64 || (img.getHeight() != 64 && img.getHeight() != 32)) {
                                img.close();
                                return;
                            }
                            Identifier id = HandyMod.id("bitmoji_" + (++nummer));
                            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Bitmoji", img));
                            TEXTUREN.put(url, id);
                        } catch (Exception ignored) {
                            // Standard-Skin bleibt
                        }
                    });
                });
    }

    /** Kopf mit Hut als quadratisches Profilbild in einem runden, farbigen Rahmen. */
    public static void kopf(Zeichner z, UUID uuid, String skinUrl, int x, int y, int g, int rahmen) {
        if (rahmen != 0) {
            z.rund(x - 2, y - 2, g + 4, g + 4, g * 0.3f, rahmen);
        }
        Identifier t = skin(uuid, skinUrl);
        z.g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, 8f, 8f, g, g, 8, 8, 64, 64);
        z.g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, 40f, 8f, g, g, 8, 8, 64, 64);
    }

    /** Ganze Figur von vorn, {@code h} hoch (Breite h/2), wie ein kleines Bitmoji. */
    public static void figur(Zeichner z, UUID uuid, String skinUrl, int x, int y, int h) {
        Identifier t = skin(uuid, skinUrl);
        float e = h / 32f; // Pixel pro Skin-Pixel
        // Kopf
        teil(z, t, x + 4 * e, y, 8, 8, 8, 8, e);
        teil(z, t, x + 4 * e, y, 40, 8, 8, 8, e);
        // Körper + Jacke
        teil(z, t, x + 4 * e, y + 8 * e, 20, 20, 8, 12, e);
        teil(z, t, x + 4 * e, y + 8 * e, 20, 36, 8, 12, e);
        // Arme (rechter Arm = links im Bild)
        teil(z, t, x, y + 8 * e, 44, 20, 4, 12, e);
        teil(z, t, x + 12 * e, y + 8 * e, 36, 52, 4, 12, e);
        // Beine
        teil(z, t, x + 4 * e, y + 20 * e, 4, 20, 4, 12, e);
        teil(z, t, x + 8 * e, y + 20 * e, 20, 52, 4, 12, e);
    }

    private static void teil(Zeichner z, Identifier t, float x, float y, int u, int v, int w, int h, float e) {
        z.g.blit(RenderPipelines.GUI_TEXTURED, t, Math.round(x), Math.round(y), u, v, Math.round(w * e), Math.round(h * e), w, h, 64, 64);
    }
}
