package de.ja45.handy.erweiterung.appstore;

import de.ja45.handy.erweiterung.storage.AppDaten;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Installationsstand aller Apps. "Herunterladen" ist eine kurze Fortschrittsanzeige: Die Apps
 * sind bereits Teil der Mod, es wird nichts aus dem Internet geladen.
 */
public final class AppInstallationen {
    private final AppRegistry registry;
    private final AppDaten daten;
    private final Runnable speichern;
    private final LongSupplier uhr;
    private final Map<String, Long> downloads = new HashMap<>();
    /** Wird bei jeder Deinstallation aufgerufen (z. B. App-Übersicht aufräumen). */
    public java.util.function.Consumer<HandyApp> beiDeinstallation = a -> { };

    public AppInstallationen(AppRegistry registry, AppDaten daten, Runnable speichern, LongSupplier uhr) {
        this.registry = registry;
        this.daten = daten.pruefen();
        this.speichern = speichern;
        this.uhr = uhr;
        boolean geaendert = false;
        for (HandyApp app : registry.alle()) {
            if (app.vorinstalliert() && !daten.installiert.contains(app.id())) {
                daten.installiert.add(app.id());
                geaendert = true;
            }
            if (app.einmalInstallieren() && daten.einmal.add(app.id())) {
                daten.installiert.add(app.id());
                geaendert = true;
            }
        }
        if (geaendert) {
            speichern.run();
        }
    }

    public AppStatus status(String id) {
        if (daten.installiert.contains(id)) {
            return AppStatus.INSTALLIERT;
        }
        if (downloads.containsKey(id)) {
            return AppStatus.WIRD_GELADEN;
        }
        return AppStatus.NICHT_INSTALLIERT;
    }

    public boolean installiert(String id) {
        return daten.installiert.contains(id);
    }

    /** Fortschritt 0..1 während des Ladens, 1 wenn installiert, 0 sonst. */
    public float fortschritt(String id) {
        if (installiert(id)) {
            return 1f;
        }
        Long start = downloads.get(id);
        if (start == null) {
            return 0f;
        }
        long dauer = registry.app(id).map(HandyApp::downloadDauerMs).orElse(1000L);
        return Math.min(1f, Math.max(0f, (uhr.getAsLong() - start) / (float) Math.max(1, dauer)));
    }

    /** Startet den Download. Liefert false, wenn die App unbekannt oder schon installiert ist. */
    public boolean herunterladen(String id) {
        if (registry.app(id).isEmpty() || installiert(id) || downloads.containsKey(id)) {
            return false;
        }
        downloads.put(id, uhr.getAsLong());
        return true;
    }

    public void abbrechen(String id) {
        downloads.remove(id);
    }

    /** Sofort installieren (ohne Fortschrittsbalken), z. B. für Tests oder Befehle. */
    public boolean sofortInstallieren(String id) {
        if (registry.app(id).isEmpty() || installiert(id)) {
            return false;
        }
        downloads.remove(id);
        abschliessen(id);
        return true;
    }

    public boolean deinstallieren(String id) {
        HandyApp app = registry.app(id).orElse(null);
        if (app == null || !app.entfernbar() || !installiert(id)) {
            return false;
        }
        app.beiDeinstallation();
        beiDeinstallation.accept(app);
        daten.installiert.remove(id);
        speichern.run();
        return true;
    }

    /** Muss regelmäßig aufgerufen werden, um fertige Downloads abzuschließen. */
    public List<String> tick() {
        List<String> fertig = new ArrayList<>();
        for (String id : new ArrayList<>(downloads.keySet())) {
            if (fortschritt(id) >= 1f) {
                downloads.remove(id);
                abschliessen(id);
                fertig.add(id);
            }
        }
        return fertig;
    }

    /** Installierte Apps in Registrierungsreihenfolge. */
    public List<HandyApp> installierteApps() {
        List<HandyApp> r = new ArrayList<>();
        for (HandyApp app : registry.alle()) {
            if (installiert(app.id())) {
                r.add(app);
            }
        }
        return r;
    }

    /** Ruft beimStartInstalliert() für alle installierten Apps auf. */
    public void startBenachrichtigen() {
        for (HandyApp app : installierteApps()) {
            app.beimStartInstalliert();
        }
    }

    private void abschliessen(String id) {
        daten.installiert.add(id);
        speichern.run();
        registry.app(id).ifPresent(HandyApp::beiInstallation);
    }
}
