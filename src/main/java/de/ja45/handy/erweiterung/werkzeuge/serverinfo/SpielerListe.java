package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.level.GameType;

/** Wer gerade auf dem Server ist – aus der Spielerliste, die der Server jedem Client schickt (wie die Tab-Liste). */
public final class SpielerListe {
    /** Ein Eintrag der Liste. {@code ping} ist -1, wenn der Server keinen Ping schickt. */
    public record Spieler(String name, UUID uuid, int ping, String modus, boolean ich) {
    }

    private SpielerListe() {
    }

    /** Alle Spieler, die der Server meldet. */
    public static List<Spieler> holen() {
        Minecraft mc = Minecraft.getInstance();
        List<Spieler> l = new ArrayList<>();
        if (mc.getConnection() == null) {
            return l;
        }
        UUID ich = mc.player == null ? null : mc.player.getUUID();
        for (PlayerInfo i : mc.getConnection().getOnlinePlayers()) {
            String name = i.getProfile().name();
            if (name == null || name.isBlank()) {
                continue;
            }
            l.add(new Spieler(name, i.getProfile().id(), i.getLatency(), modus(i.getGameMode()), i.getProfile().id().equals(ich)));
        }
        return l;
    }

    private static String modus(GameType t) {
        if (t == null) {
            return "";
        }
        return switch (t) {
            case CREATIVE -> "Kreativ";
            case ADVENTURE -> "Abenteuer";
            case SPECTATOR -> "Zuschauer";
            default -> "";
        };
    }

    /** Du zuerst, dann alphabetisch; optional nach Namen gefiltert (Groß-/Kleinschreibung egal). */
    public static List<Spieler> sortiert(List<Spieler> alle, String filter) {
        String f = filter == null ? "" : filter.strip().toLowerCase(Locale.ROOT);
        List<Spieler> l = new ArrayList<>();
        for (Spieler s : alle) {
            if (f.isEmpty() || s.name().toLowerCase(Locale.ROOT).contains(f)) {
                l.add(s);
            }
        }
        l.sort(Comparator.comparing((Spieler s) -> !s.ich()).thenComparing(s -> s.name().toLowerCase(Locale.ROOT)));
        return l;
    }
}
