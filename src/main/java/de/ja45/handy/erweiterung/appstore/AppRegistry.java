package de.ja45.handy.erweiterung.appstore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Zentrale Liste aller Apps, die der AppStore kennt. */
public final class AppRegistry {
    private final Map<String, HandyApp> apps = new LinkedHashMap<>();

    public void registrieren(HandyApp app) {
        if (app == null || app.id() == null || !app.id().matches("[a-z0-9_.-]{1,64}")) {
            throw new IllegalArgumentException("Ungültige App-ID");
        }
        if (apps.containsKey(app.id())) {
            throw new IllegalStateException("App bereits registriert: " + app.id());
        }
        apps.put(app.id(), app);
    }

    public Optional<HandyApp> app(String id) {
        return Optional.ofNullable(apps.get(id));
    }

    public List<HandyApp> alle() {
        return Collections.unmodifiableList(new ArrayList<>(apps.values()));
    }

    public int anzahl() {
        return apps.size();
    }
}
