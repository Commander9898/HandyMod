package de.ja45.handy.erweiterung.integration;

import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.mod.HandyMod;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.seiten.StartSeite;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * DIE zentrale Stelle, an der die Erweiterung die HandyMod berührt.
 *
 * Ab HandyMod 0.3.0 hat der Startbildschirm eine offizielle Schnittstelle ({@code StartSeite.zusatzApps}).
 * Ein Mixin ist dafür nicht mehr nötig.
 */
public final class HandyIntegration {
    private static boolean startseiteAktiv;
    private static List<String> letzteIds = List.of();
    private static List<StartSeite.App> letzteListe = List.of();

    private HandyIntegration() {
    }

    /** Öffnet eine Seite auf dem Handy. Ist das Handy zu, wird es mit dieser App geöffnet. */
    public static void oeffnen(Seite seite) {
        HandyAnzeige a = HandyMod.anzeige();
        if (a == null) {
            return;
        }
        if (a.offen()) {
            a.oeffne(seite);
        } else {
            a.appOeffnen(seite);
        }
    }

    public static void zurueck() {
        HandyAnzeige a = HandyMod.anzeige();
        if (a != null) {
            a.zurueck();
        }
    }

    public static void home() {
        HandyAnzeige a = HandyMod.anzeige();
        if (a != null) {
            a.home();
        }
    }

    /** true, sobald der Startbildschirm unsere Apps einmal abgefragt hat. */
    public static boolean startseiteAktiv() {
        return startseiteAktiv;
    }

    /** Meldet die Erweiterungs-Apps beim Startbildschirm der HandyMod an. */
    public static void startbildschirmVerbinden() {
        StartSeite.zusatzApps = HandyIntegration::startApps;
    }

    /** AppStore + installierte Erweiterungs-Apps als Kacheln für den Startbildschirm. */
    public static List<StartSeite.App> startApps() {
        startseiteAktiv = true;
        List<String> ids = new ArrayList<>();
        for (HandyApp app : ErweiterungsApps.appsFuerStartbildschirm()) {
            ids.add(app.id());
        }
        if (ids.equals(letzteIds)) {
            return letzteListe;
        }
        List<StartSeite.App> neu = new ArrayList<>();
        for (HandyApp app : ErweiterungsApps.appsFuerStartbildschirm()) {
            Supplier<Seite> seite = ErweiterungsApps.seite(app.id());
            if (seite != null) {
                neu.add(new StartSeite.App(app.name(), app.symbol(), seite));
            }
        }
        letzteIds = ids;
        letzteListe = Collections.unmodifiableList(neu);
        return letzteListe;
    }
}
