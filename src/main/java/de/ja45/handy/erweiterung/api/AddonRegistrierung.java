package de.ja45.handy.erweiterung.api;

/** Hier trägt ein {@link HandyAddon} seine Apps ein. */
public interface AddonRegistrierung {
    /** Eine App hinzufügen. Sie liegt beim ersten Mal von selbst auf dem Startbildschirm. */
    void app(AddonApp app);
}
