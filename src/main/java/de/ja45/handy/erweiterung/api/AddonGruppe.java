package de.ja45.handy.erweiterung.api;

import java.util.List;

/** Eine Gruppe von Einstellungen. Der Name steht darüber, leer = keine Überschrift. */
public interface AddonGruppe {
    String name();

    List<AddonEinstellung> einstellungen();
}
