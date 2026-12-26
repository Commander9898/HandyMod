package de.ja45.handy.erweiterung.mixin;

import java.util.Arrays;
import me.friwi.jcefmaven.CefAppBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MCEF startet Chromium standardmäßig mit {@code --disable-web-security}. Damit dürften fremde Webseiten Daten
 * anderer Seiten lesen, bei denen man angemeldet ist. Für einen Browser, in dem man sich mit echten Konten
 * anmeldet, schalten wir das ab – die normale Same-Origin-Sicherheit von Chrome bleibt an.
 */
@Pseudo
@Mixin(targets = "net.dimaskama.mcef.impl.MCEFApiImpl", remap = false)
public abstract class McefSicherheitMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lme/friwi/jcefmaven/CefAppBuilder;addJcefArgs([Ljava/lang/String;)V"),
            remap = false, require = 0)
    private void handyErweiterung$sichereArgumente(CefAppBuilder builder, String[] args) {
        String[] gefiltert = Arrays.stream(args).filter(a -> !a.startsWith("--disable-web-security")).toArray(String[]::new);
        builder.addJcefArgs(gefiltert);
        // Sprache von Chromium (Fehlerseiten, Accept-Language) wie in Minecraft eingestellt
        builder.addJcefArgs("--lang=" + de.ja45.handy.erweiterung.browser.Browser.sprache());
        // Wie am Handy keine Desktop-Bildlaufleisten (vorher stand rechts auf jeder langen Seite ein weißer Balken)
        builder.addJcefArgs("--hide-scrollbars");
        // Sprachchat, Kamera und Übertragen in Discord. Nur wer die App hat, bekommt den Schalter; allen anderen Seiten nimmt sperre.js die Rechte
        if (de.ja45.handy.erweiterung.webapp.WebApps.discordInstalliert()) {
            builder.addJcefArgs("--enable-media-stream");
            de.ja45.handy.erweiterung.browser.Browser.aufnahme(true);
        }
    }
}
