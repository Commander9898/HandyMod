package de.ja45.handy.erweiterung.messenger;

import java.util.UUID;

/** Ein Freund laut Relay-Server. {@code standort} ist null, solange er ihn nicht teilt. */
public record Freund(String name, UUID uuid, String skin, boolean online, long zuletzt, Standort standort) {
    public record Standort(double x, double y, double z, String dim, String welt, long zeit) {
    }

    public Freund mit(boolean on, Standort st) {
        return new Freund(name, uuid, skin, on, zuletzt, st);
    }
}
