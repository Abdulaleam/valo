package rainy.valo.Client;

import rainy.valo.match.MatchPhase;
import rainy.valo.match.Sides;
import rainy.valo.network.MatchSyncPayload;

public final class MatchHudState {
    static MatchSyncPayload data;
    private static long receivedMs;

    private MatchHudState() {}

    public static boolean inMatch() {
        return data != null;
    }

    public static boolean isPhase(MatchPhase phase) {
        return data != null && data.phase() == phase;
    }

    static int secondsLeft() {
        long elapsedTicks = data.clockRunning() ? (System.currentTimeMillis() - receivedMs) / 50 : 0;
        return (int) (Math.max(0, data.ticksLeft() - elapsedTicks) + 19) / 20;
    }

    static String clockText() {
        int s = secondsLeft();
        return String.format("%d:%02d", s / 60, s % 60);
    }

    static void clear() {
        data = null;
    }

    static void update(MatchSyncPayload next) {
        if (next.phase() == MatchPhase.IDLE) {
            clear();
            return;
        }
        data = next;
        receivedMs = System.currentTimeMillis();
    }

    static String role(Sides side) {
        return side == Sides.ATTACKERS ? "ATTACKING" : "DEFENDING";
    }
}