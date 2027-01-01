package rainy.valo.Client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import rainy.valo.match.MatchPhase;
import rainy.valo.match.Sides;
import rainy.valo.network.MatchSyncPayload;

public class MatchHud {
    static final int PANEL = 0xCC101018, WHITE = 0xFFFFFFFF, RED = 0xFFFF4D4D;
    private static final int TOP = 4, HEIGHT = 22;

    private MatchHud() {
    }

    static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MatchSyncPayload d = MatchHudState.data;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (d == null || mc.player == null || mc.options.hudHidden)
            return;
        TextRenderer tr = mc.textRenderer;
        int cx = ctx.getScaledWindowWidth() / 2;

        Sides left = d.side() == Sides.DEFENDERS ? Sides.DEFENDERS : Sides.ATTACKERS;
        Sides right = left == Sides.ATTACKERS ? Sides.DEFENDERS : Sides.ATTACKERS;
        ctx.fill(cx - 62, TOP, cx + 62, TOP, TOP + HEIGHT, PANEL);
        team(ctx, tr, d.team(left), color(left), cx, -1);
        team(ctx, tr, d.team(right), color(right), cx, 1);

        boolean urgent = d.phase() == MatchPhase.LIVE && (d.planted() || MatchHudState.secondsLeft() <= 10);
        text(ctx, tr, d.clockRunning() ? MatchHudState.clockText() : "--:--", cx , TOP + 5, 1.5f,
                d.clockRunning() && urgent ? RED : WHITE);
        text(ctx, tr, label(d), cx, 42, 0.8f, 0xFFDDDDEE);
    }

    private static String label(MatchSyncPayload d) {
        String phase = switch (d.phase()) {
            case AGENT_SELECT -> "AGENT SELECT";
            case BUY -> "BUY PHASE";
            case LIVE -> d.planted() ? "SPIKE PLANTED" : d.practice() ? "PRACTICE" : "LIVE";
            case POST_ROUND -> "ROUND OVER";
            case MATCH_OVER -> "MATCH OVER";
            case IDLE -> "";
        };
        if (d.phase() == MatchPhase.AGENT_SELECT)
            return phase;
        return "ROUND " + d.round() + "  -  " + phase + (d.suddenDeath() ? "  -  SUDDEN DEATH" : "") + "  -  " + MatchHudState.role(d.side());
    }

    private static int color(Sides side) {
        return side == Sides.ATTACKERS ? 0xFFFF5555 : 0xFF55E0FF;
    }

    static void text(DrawContext ctx, TextRenderer tr, String text, int cx, int y, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.drawCenteredTextWithShadow(tr, text, (int) (cx / scale), (int) (y / scale), color);
        ctx.getMatrices().pop();
    }
}
