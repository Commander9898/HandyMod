package de.ja45.handy.erweiterung.twitch;

import de.ja45.handy.erweiterung.webapp.WebAppSeite;
import de.ja45.handy.erweiterung.webapp.WebApps;

/** Twitch mit eigenem Konto: Streams mit Chat, Aufzeichnungen, Clips und gefolgte Kanäle auf Twitchs eigener Seite. */
public final class TwitchSeite extends WebAppSeite {
    public TwitchSeite() {
        super(WebApps.TWITCH);
    }
}
