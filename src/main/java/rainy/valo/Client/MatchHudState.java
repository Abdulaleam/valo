package rainy.valo.Client;

import rainy.valo.match.MatchPhase;
import rainy.valo.match.Sides;
import rainy.valo.network.MatchSyncPayload;

public final class MatchHudState {
    static final long BANNER_MS = 2800;
    private static final int WHITE = 0xFFFFFF, GOLD = 0xFFD34D, GREEN = 0x7DFFB0, RED = 0xFF6666;

    record Banner(String title, String subtitle, int color, long startMs) {}

    static MatchSyncPayload data;
    static Banner banner;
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
        banner = null;
    }

    static void update(MatchSyncPayload next) {
        if (next.phase() == MatchPhase.IDLE) {
            clear();
            return;
        }
        MatchSyncPayload old = data;
        data = next;
        receivedMs = System.currentTimeMillis();
        if (old != null && next.planted() && !old.planted()) {
            show("SPIKE PLANTED", next.side() == Sides.DEFENDERS ? "Stop the spike" : "Protect the spike", RED);
        } else if (old == null ? next.phase() == MatchPhase.AGENT_SELECT : old.phase() != next.phase()) {
            showPhase(next, old != null && old.side() != next.side());
        }
    }

    private static void showPhase(MatchSyncPayload d, boolean switchedSides) {
        switch (d.phase()) {
            case AGENT_SELECT -> show("AGENT SELECT", "Pick your agent", WHITE);
            case BUY -> {
                if (switchedSides) show("SIDES SWITCHED", "You are now " + role(d.side()), GOLD);
                else show("ROUND " + d.round(), d.suddenDeath() ? "SUDDEN DEATH" : "Buy phase", WHITE);
            }
            case POST_ROUND -> {
                if (d.lastWinner() == null) show("ROUND OVER", "Not scored", WHITE);
                else if (d.lastWinner() == d.side()) show("ROUND WON", score(d), GREEN);
                else show("ROUND LOST", score(d), RED);
            }
            case MATCH_OVER -> {
                if (d.lastWinner() == d.side()) show("VICTORY", score(d), GREEN);
                else show("DEFEAT", score(d), RED);
            }
            default -> { }
        }
    }

    static String role(Sides side) {
        return side == Sides.ATTACKERS ? "ATTACKING" : "DEFENDING";
    }

    private static String score(MatchSyncPayload d) {
        return "Attackers " + d.attackers().score() + " : " + d.defenders().score() + " Defenders";
    }
    private static void show(String title, String subtitle, int color) {
        banner = new Banner(title, subtitle, color, System.currentTimeMillis());
    }
}