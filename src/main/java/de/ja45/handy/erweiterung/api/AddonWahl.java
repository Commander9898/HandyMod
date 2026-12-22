package de.ja45.handy.erweiterung.api;

/**
 * Ein Eintrag in einer Auswahlliste.
 *
 * @param id eindeutig innerhalb der Liste, z. B. {@code minecraft:stone}
 * @param name Anzeigename
 * @param item Item-ID für das Bild links (z. B. {@code minecraft:stone}), leer = kein Bild
 */
public record AddonWahl(String id, String name, String item) {
}
