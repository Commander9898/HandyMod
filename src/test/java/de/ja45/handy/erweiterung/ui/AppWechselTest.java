package de.ja45.handy.erweiterung.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AppWechselTest {
    @Test
    void appAusDemPaket() {
        String b = "de.ja45.handy.erweiterung.";
        assertEquals("app_karte", AppWechsel.symbolVon(b + "werkzeuge.karte.WegpunktSeite"));
        assertEquals("app_messenger", AppWechsel.symbolVon(b + "messenger.ChatSeite"));
        assertEquals("app_2048", AppWechsel.symbolVon(b + "spiele.zwei048.Seite2048"));
        assertEquals("app_appstore", AppWechsel.symbolVon(b + "appstore.ui.AppDetailSeite"));
        assertEquals("app_appstore", AppWechsel.symbolVon(b + "update.NeuigkeitenSeite"));
        assertNull(AppWechsel.symbolVon("de.ja45.handy.mod.ui.seiten.EinstellungenSeite"));
    }
}
