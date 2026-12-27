package de.ja45.handy.erweiterung.mixin;

import de.ja45.handy.erweiterung.browser.Browser;
import de.ja45.handy.erweiterung.browser.ChromiumSchalter;
import de.ja45.handy.erweiterung.webapp.WebApps;
import me.friwi.jcefmaven.CefAppBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MCEF startet Chromium standardmäßig mit {@code --disable-web-security}. Damit dürften fremde Webseiten Daten
 * anderer Seiten lesen, bei denen man angemeldet ist. Für einen Browser, in dem man sich mit echten Konten
 * anmeldet, schalten wir das ab – die normale Same-Origin-Sicherheit von Chrome bleibt an. Was sonst noch gilt, steht in
 * {@link ChromiumSchalter}.
 */
@Pseudo
@Mixin(targets = "net.dimaskama.mcef.impl.MCEFApiImpl", remap = false)
public abstract class McefSicherheitMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lme/friwi/jcefmaven/CefAppBuilder;addJcefArgs([Ljava/lang/String;)V"),
            remap = false, require = 0)
    private void handyErweiterung$sichereArgumente(CefAppBuilder builder, String[] args) {
        builder.addJcefArgs(ChromiumSchalter.liste(args, Browser.sprache(), Browser.daten().grafikkarte, System.getProperty("os.name", ""))
                .toArray(String[]::new));
        // Sprachchat, Kamera und Übertragen in Discord. Nur wer die App hat, bekommt den Schalter; allen anderen Seiten nimmt sperre.js die Rechte
        if (WebApps.discordInstalliert()) {
            builder.addJcefArgs("--enable-media-stream");
            Browser.aufnahme(true);
        }
    }
}
