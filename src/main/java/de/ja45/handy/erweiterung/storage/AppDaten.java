package de.ja45.handy.erweiterung.storage;

import java.util.LinkedHashSet;
import java.util.Set;

/** Installationsstand des AppStores (apps.json). */
public final class AppDaten {
    public int version = 1;
    public Set<String> installiert = new LinkedHashSet<>();
    /** Apps, die schon einmal von selbst installiert wurden ({@code HandyApp#einmalInstallieren}). */
    public Set<String> einmal = new LinkedHashSet<>();

    public AppDaten pruefen() {
        if (installiert == null) {
            installiert = new LinkedHashSet<>();
        }
        installiert.removeIf(s -> s == null || !s.matches("[a-z0-9_.-]{1,64}"));
        if (einmal == null) {
            einmal = new LinkedHashSet<>();
        }
        return this;
    }
}
