package de.ja45.handy.erweiterung.werkzeuge.karte;

/** Ein gespeicherter Ort. Öffentliche Felder für Gson. */
public final class Wegpunkt {
    public String name;
    public int x;
    public int y;
    public int z;
    /** z. B. "minecraft:overworld", "minecraft:the_nether" */
    public String dimension;
    /** Index in {@link Navigation#FARBEN}. */
    public int farbe;
    public long erstellt;

    public Wegpunkt() {
    }

    public Wegpunkt(String name, int x, int y, int z, String dimension, int farbe, long erstellt) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.farbe = farbe;
        this.erstellt = erstellt;
    }
}
