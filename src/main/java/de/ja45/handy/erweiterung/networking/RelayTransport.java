package de.ja45.handy.erweiterung.networking;

import de.ja45.handy.erweiterung.messenger.Freund;
import de.ja45.handy.erweiterung.messenger.Relay;

/**
 * Family Link über den eigenen Messenger-Server (HandyMod-Relay) statt über /msg. Der Absender jeder Nachricht ist
 * vom Relay über die Mojang-Anmeldung bestätigt. Ohne Verbindung zum Relay wird nichts verschickt.
 */
public final class RelayTransport implements Transport {
    @Override
    public String meinName() {
        return Relay.angemeldet() ? Relay.ich() : null;
    }

    @Override
    public boolean istOnline(String name) {
        if (!Relay.angemeldet() || name == null) {
            return false;
        }
        Freund f = Relay.freund(name);
        if (f != null) {
            return f.online();
        }
        Boolean p = Relay.praesenz(name);
        // Unbekannt: versuchen – der Relay meldet zurück, wenn der Spieler nicht da ist
        return p == null || p;
    }

    @Override
    public boolean senden(String empfaenger, String zeile) {
        if (!Relay.angemeldet() || !Protokoll.gueltigerName(empfaenger)) {
            return false;
        }
        Relay.familyLinkSenden(empfaenger, zeile);
        return true;
    }
}
