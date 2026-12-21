package de.ja45.handy.erweiterung;

import static org.junit.jupiter.api.Assertions.*;

import de.ja45.handy.erweiterung.appstore.AppInstallationen;
import de.ja45.handy.erweiterung.appstore.AppRegistry;
import de.ja45.handy.erweiterung.appstore.AppStatus;
import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.erweiterung.storage.AppDaten;
import de.ja45.handy.erweiterung.storage.JsonDatei;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppStoreTest {
    @TempDir
    Path ordner;

    long zeit = 0;
    final List<String> ereignisse = new ArrayList<>();

    HandyApp app(String id, boolean entfernbar, boolean vorinstalliert) {
        return new HandyApp() {
            public String id() { return id; }
            public String name() { return id; }
            public String kurzbeschreibung() { return "kurz"; }
            public String beschreibung() { return "lang"; }
            public String symbol() { return "app_" + id; }
            public String version() { return "1.0"; }
            public String groesse() { return "1 MB"; }
            public boolean entfernbar() { return entfernbar; }
            public boolean vorinstalliert() { return vorinstalliert; }
            public long downloadDauerMs() { return 1000; }
            public void oeffnen() { ereignisse.add("offen:" + id); }
            public void beiInstallation() { ereignisse.add("installiert:" + id); }
            public void beiDeinstallation() { ereignisse.add("entfernt:" + id); }
        };
    }

    AppRegistry registry() {
        AppRegistry r = new AppRegistry();
        r.registrieren(app("appstore", false, true));
        r.registrieren(app("familylink", true, false));
        return r;
    }

    @Test
    void registrierungUndVorinstallation() {
        AppRegistry r = registry();
        assertEquals(2, r.anzahl());
        assertThrows(IllegalStateException.class, () -> r.registrieren(app("familylink", true, false)));
        assertThrows(IllegalArgumentException.class, () -> r.registrieren(app("Groß Buchstaben", true, false)));
        AppInstallationen inst = new AppInstallationen(r, new AppDaten(), () -> {}, () -> zeit);
        assertEquals(AppStatus.INSTALLIERT, inst.status("appstore"));
        assertEquals(AppStatus.NICHT_INSTALLIERT, inst.status("familylink"));
        assertFalse(inst.deinstallieren("appstore"), "AppStore ist nicht entfernbar");
    }

    @Test
    void herunterladenMitFortschrittInstallierenDeinstallieren() {
        AppRegistry r = registry();
        AppInstallationen inst = new AppInstallationen(r, new AppDaten(), () -> {}, () -> zeit);
        assertTrue(inst.herunterladen("familylink"));
        assertFalse(inst.herunterladen("familylink"), "läuft schon");
        assertEquals(AppStatus.WIRD_GELADEN, inst.status("familylink"));
        zeit = 500;
        assertEquals(0.5f, inst.fortschritt("familylink"), 0.01);
        assertTrue(inst.tick().isEmpty());
        zeit = 1000;
        assertEquals(List.of("familylink"), inst.tick());
        assertEquals(AppStatus.INSTALLIERT, inst.status("familylink"));
        assertEquals(List.of("installiert:familylink"), ereignisse);
        assertEquals(2, inst.installierteApps().size());
        assertTrue(inst.deinstallieren("familylink"));
        assertEquals(AppStatus.NICHT_INSTALLIERT, inst.status("familylink"));
        assertTrue(ereignisse.contains("entfernt:familylink"));
        assertFalse(inst.herunterladen("gibtsnicht"));
    }

    @Test
    void installationBleibtNachNeustartErhalten() {
        Path datei = ordner.resolve("apps.json");
        JsonDatei<AppDaten> json = new JsonDatei<>(datei, AppDaten.class, AppDaten::new);
        AppDaten d1 = json.laden();
        AppInstallationen i1 = new AppInstallationen(registry(), d1, () -> json.speichern(d1), () -> zeit);
        i1.sofortInstallieren("familylink");
        assertTrue(Files.exists(datei));

        AppDaten d2 = json.laden();
        AppInstallationen i2 = new AppInstallationen(registry(), d2, () -> json.speichern(d2), () -> zeit);
        assertTrue(i2.installiert("familylink"));
        assertTrue(i2.installiert("appstore"));
    }

    @Test
    void kaputteDateiWirdGesichertUndErsetzt() throws Exception {
        Path datei = ordner.resolve("apps.json");
        Files.writeString(datei, "{ das ist kein json");
        JsonDatei<AppDaten> json = new JsonDatei<>(datei, AppDaten.class, AppDaten::new);
        AppDaten d = json.laden().pruefen();
        assertTrue(d.installiert.isEmpty());
        assertTrue(Files.exists(ordner.resolve("apps.json.kaputt")));
    }

    @Test
    void neueAppWirdEinmalVonSelbstInstalliert() {
        AppRegistry r = new AppRegistry();
        r.registrieren(new de.ja45.handy.erweiterung.appstore.NeueApp("neu", "Neu", "k", "l", "app_neu", "1", "1 MB", "Test", 0, () -> {}));
        AppDaten d = new AppDaten();
        AppInstallationen i1 = new AppInstallationen(r, d, () -> {}, () -> zeit);
        assertTrue(i1.installiert("neu"), "nach dem Update sofort da");
        assertTrue(i1.deinstallieren("neu"));
        AppInstallationen i2 = new AppInstallationen(r, d, () -> {}, () -> zeit);
        assertFalse(i2.installiert("neu"), "entfernt bleibt entfernt");
    }
}
