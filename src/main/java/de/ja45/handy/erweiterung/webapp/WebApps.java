package de.ja45.handy.erweiterung.webapp;

import de.ja45.handy.erweiterung.messenger.AnrufRueckkehr;
import de.ja45.handy.erweiterung.tiktok.TikTokSeite;
import de.ja45.handy.erweiterung.twitch.TwitchSeite;
import de.ja45.handy.erweiterung.ui.AppWechslerSeite;
import de.ja45.handy.erweiterung.youtube.YouTubeSeite;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Die Video-Apps mit echter Webseite. Wo etwas läuft (Handy, kleines Fenster, gar nicht), entscheidet {@link WebApp#tick}. */
public final class WebApps {
    public static final WebApp YOUTUBE = new WebApp("youtube", "YouTube", 0xFFFF453A, 0xFF0F0F0F, "https://m.youtube.com/",
            List.of("youtube.com", "youtu.be", "accounts.google.com", "consent.google.com", "myaccount.google.com"), "",
            "^/(watch|shorts/|live/|clip/)", "^/shorts(/|$)", YouTubeSeite::new);
    public static final WebApp TWITCH = new WebApp("twitch", "Twitch", 0xFFA970FF, 0xFF18181B, "https://m.twitch.tv/", List.of("twitch.tv"), "",
            "^/(?!$|directory|search|login|signup|settings|subscriptions|wallet|inventory|drops|p/|downloads)", "^$", TwitchSeite::new);
    private static final List<WebApp> ALLE = List.of(YOUTUBE, TWITCH);

    private WebApps() {
    }

    public static void initialisieren(Path ordner) {
        WebAppDaten.laden(ordner);
        KleinesFenster.registrieren();
        QuerHandy.registrieren();
    }

    public static List<WebApp> alle() {
        return ALLE;
    }

    public static void tick() {
        HandyAnzeige handy = HandyMod.anzeige();
        if (handy == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean welt = mc.level != null && mc.player != null;
        Seite oben = handy.offen() ? handy.aktuelle() : null;
        boolean uebersicht = oben instanceof AppWechslerSeite;
        // Wie am Handy: Ein Anruf oder eine andere Video-App hält das Video an
        boolean stoert = oben instanceof TikTokSeite || oben != null && AnrufRueckkehr.istAnrufSeite(oben);
        for (WebApp a : ALLE) {
            boolean andere = oben instanceof WebAppSeite s && s.app() != a;
            a.tick(welt && WebApp.zeigt(handy, a), welt && uebersicht, welt && !stoert && !andere);
        }
        Leiser.tick();
    }

    /** Läuft in einer der Apps gerade etwas mit Ton? */
    static boolean hoerbar() {
        return ALLE.stream().anyMatch(WebApp::hoerbar);
    }

    /** In der App-Übersicht weggewischt oder deinstalliert: wirklich beenden. */
    public static void beenden(String symbol) {
        for (WebApp a : ALLE) {
            if (a.symbol.equals(symbol)) {
                a.schliessen();
            }
        }
    }
}
