package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.mixin.SoundEngineZugriff;
import de.ja45.handy.erweiterung.mixin.SoundManagerZugriff;
import de.ja45.handy.erweiterung.tiktok.TikTok;
import net.minecraft.client.Minecraft;
import org.lwjgl.openal.AL10;

/**
 * Minecraft leiser stellen, solange im Handy ein Video mit Ton läuft. Geregelt wird nur, wie laut am Ende alles
 * zusammen klingt – die Lautstärke-Einstellungen des Spielers bleiben unberührt.
 */
public final class Leiser {
    static final float LEISE = 0.3f;
    private static float jetzt = 1;
    private static int seitSetzen;

    private Leiser() {
    }

    public static float wert() {
        return jetzt;
    }

    static void tick() {
        boolean an = WebAppDaten.get().leiser && (WebApps.hoerbar() || TikTok.hoerbar());
        float neu = naechster(jetzt, an);
        // Nach einem Neustart der Ton-Ausgabe (F3+T, anderes Gerät) ist der Wert weg, darum ab und zu wiederholen
        if (neu != jetzt || neu != 1 && ++seitSetzen > 40) {
            seitSetzen = 0;
            jetzt = neu;
            setzen(neu);
        }
    }

    /** In einer halben Sekunde leise, danach etwas gemächlicher wieder lauter. */
    static float naechster(float v, boolean leise) {
        return leise ? Math.max(LEISE, v - 0.07f) : Math.min(1, v + 0.05f);
    }

    private static void setzen(float v) {
        try {
            var engine = ((SoundManagerZugriff) Minecraft.getInstance().getSoundManager()).handyErweiterung$engine();
            ((SoundEngineZugriff) engine).handyErweiterung$ausfuehrer().execute(() -> {
                try {
                    AL10.alListenerf(AL10.AL_GAIN, v);
                } catch (RuntimeException | LinkageError e) {
                    // gar keine Ton-Ausgabe
                }
            });
        } catch (RuntimeException e) {
            HandyErweiterung.LOG.debug("[HandyErweiterung] Spielton leiser: {}", e.toString());
        }
    }
}
