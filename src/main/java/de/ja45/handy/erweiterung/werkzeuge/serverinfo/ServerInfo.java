package de.ja45.handy.erweiterung.werkzeuge.serverinfo;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Server-Werte, die der Client kennt: Ping, Spieler in der Tab-Liste, TPS-Schätzung und Online-Zeit.
 * TPS: Der Server schickt etwa jede Sekunde seine Spielzeit (in Ticks). Wie viele Ticks pro echter Sekunde
 * vergehen, ist die TPS – bei 20 läuft alles flüssig. Im Einzelspieler kommt der Wert direkt vom Server.
 */
public final class ServerInfo {
    private static final Deque<long[]> ZEITEN = new ArrayDeque<>();
    private static final int[] TPS_VERLAUF = new int[60];
    private static final int[] PING_VERLAUF = new int[60];
    private static int verlaufPos;
    private static long letzterVerlauf;
    private static long beigetreten;

    private ServerInfo() {
    }

    public static void beigetreten() {
        beigetreten = System.currentTimeMillis();
        ZEITEN.clear();
        java.util.Arrays.fill(TPS_VERLAUF, -1);
        java.util.Arrays.fill(PING_VERLAUF, -1);
    }

    public static void verlassen() {
        beigetreten = 0;
        ZEITEN.clear();
    }

    public static long onlineSeitMs() {
        return beigetreten == 0 ? 0 : System.currentTimeMillis() - beigetreten;
    }

    /** Vom Mixin: Zeitpaket vom Server. */
    public static synchronized void zeitPaket(long spielzeit) {
        ZEITEN.addLast(new long[] {spielzeit, System.nanoTime()});
        while (ZEITEN.size() > 12) {
            ZEITEN.removeFirst();
        }
    }

    /** Geschätzte TPS oder -1, solange zu wenige Messwerte da sind. */
    public static synchronized double tps() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            double mspt = mc.getSingleplayerServer().getAverageTickTimeNanos() / 1_000_000.0;
            return mspt <= 0 ? 20 : Math.min(20, 1000.0 / Math.max(50, mspt));
        }
        return tpsAus(ZEITEN);
    }

    static double tpsAus(Deque<long[]> zeiten) {
        if (zeiten.size() < 3) {
            return -1;
        }
        long[] a = zeiten.peekFirst();
        long[] b = zeiten.peekLast();
        double sek = (b[1] - a[1]) / 1e9;
        if (sek < 1.5) {
            return -1;
        }
        return Math.max(0, Math.min(20, (b[0] - a[0]) / sek));
    }

    /** Millisekunden pro Tick im Einzelspieler, sonst -1. */
    public static double mspt() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getSingleplayerServer() == null ? -1 : mc.getSingleplayerServer().getAverageTickTimeNanos() / 1_000_000.0;
    }

    public static int ping() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null) {
            return -1;
        }
        PlayerInfo i = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return i == null ? -1 : i.getLatency();
    }

    public static int spieler() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getConnection() == null ? 0 : mc.getConnection().getOnlinePlayers().size();
    }

    /** Jeden Client-Tick: Verlauf für die Diagramme (einmal pro Sekunde). */
    public static void tick() {
        long jetzt = System.currentTimeMillis();
        if (beigetreten == 0 || jetzt - letzterVerlauf < 1000) {
            return;
        }
        letzterVerlauf = jetzt;
        double t = tps();
        TPS_VERLAUF[verlaufPos] = t < 0 ? -1 : (int) Math.round(t * 10);
        PING_VERLAUF[verlaufPos] = ping();
        verlaufPos = (verlaufPos + 1) % TPS_VERLAUF.length;
    }

    /** Verlauf, ältester Wert zuerst (TPS×10 bzw. ms, -1 = unbekannt). */
    public static int[] verlauf(boolean tps) {
        int[] q = tps ? TPS_VERLAUF : PING_VERLAUF;
        int[] r = new int[q.length];
        for (int i = 0; i < q.length; i++) {
            r[i] = q[(verlaufPos + i) % q.length];
        }
        return r;
    }

    /** Für Tests. */
    public static double testTps(long[][] werte) {
        Deque<long[]> d = new ArrayDeque<>();
        for (long[] w : werte) {
            d.addLast(w);
        }
        return tpsAus(d);
    }
}
