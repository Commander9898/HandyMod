package de.ja45.handy.erweiterung.addons;

import de.ja45.handy.erweiterung.HandyErweiterung;
import de.ja45.handy.erweiterung.addons.ui.AddonStartSeite;
import de.ja45.handy.erweiterung.api.AddonApp;
import de.ja45.handy.erweiterung.api.HandyAddon;
import de.ja45.handy.erweiterung.appstore.HandyApp;
import de.ja45.handy.erweiterung.integration.ErweiterungsApps;
import de.ja45.handy.mod.ui.Seite;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;

/**
 * Lädt Addons anderer Mods über den Fabric-Einstiegspunkt {@code "handymod-addon"} (siehe {@link HandyAddon}).
 * Ein kaputtes Addon landet im Log und wird übersprungen, die HandyMod läuft weiter.
 */
public final class AddonApps {
    /** Nicht nur "handymod": So hieß er in einer Testfassung mit anderer Schnittstelle, deren Addons hier nicht laufen. */
    public static final String EINSTIEGSPUNKT = "handymod-addon";
    /** Abschnitt im AppStore. */
    public static final String KATEGORIE = "Addons";
    /** So lange nach der letzten Änderung wird gespeichert. */
    private static final long SPEICHERN_NACH_MS = 1500;

    private static final List<AddonApp> APPS = new ArrayList<>();
    private static final Map<AddonApp, Long> GEAENDERT = new LinkedHashMap<>();

    private AddonApps() {
    }

    public static void laden(BiConsumer<HandyApp, Supplier<Seite>> eintragen) {
        for (EntrypointContainer<HandyAddon> c : FabricLoader.getInstance().getEntrypointContainers(EINSTIEGSPUNKT, HandyAddon.class)) {
            String mod = c.getProvider().getMetadata().getName();
            try {
                registrieren(mod, c.getEntrypoint(), eintragen);
            } catch (RuntimeException | LinkageError e) {
                HandyErweiterung.LOG.error("[HandyErweiterung] Addon von {} übersprungen", mod, e);
            }
        }
        if (!APPS.isEmpty()) {
            ClientTickEvents.END_CLIENT_TICK.register(mc -> speichern(System.currentTimeMillis() - SPEICHERN_NACH_MS));
            ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> speichern(Long.MAX_VALUE));
        }
    }

    static void registrieren(String mod, HandyAddon addon, BiConsumer<HandyApp, Supplier<Seite>> eintragen) {
        addon.registrieren(app -> {
            if (!app.id().matches("[a-z0-9_]+")) {
                throw new IllegalArgumentException("Ungültige App-ID: " + app.id());
            }
            eintragen.accept(new Huelle(app, mod), () -> new AddonStartSeite(app));
            APPS.add(app);
            HandyErweiterung.LOG.info("[HandyErweiterung] Addon-App „{}“ von {} geladen", app.name(), mod);
        });
    }

    public static List<AddonApp> apps() {
        return List.copyOf(APPS);
    }

    /** Der Spieler hat etwas geändert: kurz danach speichern (nicht bei jedem Bild, während er einen Regler zieht). */
    public static void geaendert(AddonApp app) {
        GEAENDERT.put(app, System.currentTimeMillis());
    }

    /** Speichert alle Apps, deren letzte Änderung vor {@code bis} war. */
    static void speichern(long bis) {
        if (GEAENDERT.isEmpty()) {
            return;
        }
        for (Map.Entry<AddonApp, Long> e : List.copyOf(GEAENDERT.entrySet())) {
            if (e.getValue() <= bis) {
                GEAENDERT.remove(e.getKey());
                try {
                    e.getKey().speichern();
                } catch (RuntimeException | LinkageError f) {
                    HandyErweiterung.LOG.error("[HandyErweiterung] „{}“ konnte nicht speichern", e.getKey().name(), f);
                }
            }
        }
    }

    /** Eine Addon-App als normale Handy-App (AppStore, Startbildschirm). */
    private record Huelle(AddonApp app, String mod) implements HandyApp {
        @Override
        public String id() {
            return app.id();
        }

        @Override
        public String name() {
            return app.name();
        }

        @Override
        public String kurzbeschreibung() {
            return app.kurzbeschreibung();
        }

        @Override
        public String beschreibung() {
            return app.beschreibung() + "\n\nGehört zur Mod „" + mod + "“ und ist nur da, solange sie installiert ist.";
        }

        @Override
        public String symbol() {
            return app.symbol();
        }

        @Override
        public String version() {
            return app.version();
        }

        @Override
        public String groesse() {
            return "Addon";
        }

        @Override
        public String kategorie() {
            return KATEGORIE;
        }

        @Override
        public boolean einmalInstallieren() {
            return true;
        }

        @Override
        public long downloadDauerMs() {
            return 400;
        }

        @Override
        public void oeffnen() {
            ErweiterungsApps.oeffnen(app.id());
        }
    }
}
