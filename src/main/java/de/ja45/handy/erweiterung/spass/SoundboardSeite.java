package de.ja45.handy.erweiterung.spass;

import de.ja45.handy.erweiterung.ui.Bausteine;
import de.ja45.handy.erweiterung.ui.Rollbereich;
import de.ja45.handy.mod.ui.Farben;
import de.ja45.handy.mod.ui.HandyAnzeige;
import de.ja45.handy.mod.ui.Seite;
import de.ja45.handy.mod.ui.Zeichner;
import net.minecraft.sounds.SoundEvents;

/** Soundboard: Minecraft-Geräusche auf Knopfdruck – nur du hörst sie. */
public final class SoundboardSeite implements Seite {
    private record Knopf(String name, Object ton, int farbe) {
    }

    private static final Knopf[] KNOEPFE = {
            new Knopf("Ziegen-Schrei", SoundEvents.GOAT_SCREAMING_AMBIENT, 0xFFE8E2D0),
            new Knopf("Creeper", SoundEvents.CREEPER_PRIMED, 0xFF4CAF50),
            new Knopf("Villager", SoundEvents.VILLAGER_AMBIENT, 0xFF9C6B4A),
            new Knopf("Villager nein", SoundEvents.VILLAGER_NO, 0xFF7B5236),
            new Knopf("Ghast", SoundEvents.GHAST_SCREAM, 0xFFDADADA),
            new Knopf("Rülpser", SoundEvents.PLAYER_BURP, 0xFFFFB74D),
            new Knopf("Amboss", SoundEvents.ANVIL_LAND, 0xFF607D8B),
            new Knopf("Katze", SoundEvents.CAT_AMBIENT, 0xFFFF9800),
            new Knopf("Explosion", SoundEvents.GENERIC_EXPLODE, 0xFFF44336),
            new Knopf("Enderman", SoundEvents.ENDERMAN_SCREAM, 0xFF7E57C2),
            new Knopf("Schwein", SoundEvents.PIG_AMBIENT, 0xFFF48FB1),
            new Knopf("Huhn legt Ei", SoundEvents.CHICKEN_EGG, 0xFFFFF59D),
            new Knopf("Level Up", SoundEvents.PLAYER_LEVELUP, 0xFF8BC34A),
            new Knopf("Totem", SoundEvents.TOTEM_USE, 0xFFFFD54F),
            new Knopf("Kugelfisch", SoundEvents.PUFFER_FISH_BLOW_UP, 0xFFFFEB3B),
            new Knopf("Esel sauer", SoundEvents.DONKEY_ANGRY, 0xFFA1887F),
            new Knopf("Hexe lacht", SoundEvents.WITCH_CELEBRATE, 0xFF9575CD),
            new Knopf("Zombie", SoundEvents.ZOMBIE_AMBIENT, 0xFF26A69A),
            new Knopf("Autsch", SoundEvents.PLAYER_HURT, 0xFFEF9A9A),
            new Knopf("Mampf", SoundEvents.GENERIC_EAT, 0xFFBCAAA4)};

    private final Rollbereich rolle = new Rollbereich();
    private static int zuletzt = -1;
    private static long gedrueckt;
    private static boolean lustig;

    @Override
    public void zeichnen(Zeichner z, HandyAnzeige anzeige) {
        int y0 = Bausteine.seite(z, "Soundboard");
        int x = z.x + Bausteine.RAND;
        int b = z.b - 2 * Bausteine.RAND;
        int y = rolle.beginnen(z, y0);
        Bausteine.karte(z, x, y, b, 22);
        z.text("Lustige Tonhöhe", x + 8, y + 7, Farben.TEXT);
        Bausteine.schalter(z, "sb_lustig", x + b - 34, y + 4, lustig, true, null);
        rolle.klickbar(z, x, y, b, 22, () -> lustig = !lustig);
        y += 28;
        int spalten = 3;
        int g = (b - (spalten - 1) * 6) / spalten;
        int h = 34;
        for (int i = 0; i < KNOEPFE.length; i++) {
            Knopf k = KNOEPFE[i];
            int kx = x + (i % spalten) * (g + 6);
            int ky = y + (i / spalten) * (h + 6);
            boolean an = i == zuletzt && System.currentTimeMillis() - gedrueckt < 200;
            z.rund(kx, ky + (an ? 2 : 0), g, h - 2, 8f, 0xFF000000 | (k.farbe() & 0x00FFFFFF) & 0xFF7F7F7F);
            z.rund(kx, ky + (an ? 2 : 0), g, h - 4, 8f, k.farbe());
            z.textMitte(z.gekuerzt(k.name(), g - 4), kx + g / 2, ky + (an ? 2 : 0) + h / 2 - 6, 0xFF1C1C1E);
            final int idx = i;
            rolle.klickbar(z, kx, ky, g, h, () -> {
                zuletzt = idx;
                gedrueckt = System.currentTimeMillis();
                float pitch = lustig ? 0.5f + (float) Math.random() * 1.5f : 1f;
                Spass.ton(k.ton(), pitch);
            });
        }
        y += ((KNOEPFE.length + spalten - 1) / spalten) * (h + 6);
        y = Bausteine.absatz(z, "Die Töne hörst nur du – andere Spieler bekommen davon nichts mit.", x + 2, y + 2, b - 4, Farben.TEXT_GRAU);
        rolle.beenden(z, y + 4);
    }

    @Override
    public boolean rad(double delta, HandyAnzeige anzeige) {
        return rolle.rad(delta);
    }
}
