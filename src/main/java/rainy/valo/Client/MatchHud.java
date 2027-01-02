package rainy.valo.Client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import rainy.valo.match.MatchPhase;
import rainy.valo.match.Sides;
import rainy.valo.network.MatchSyncPayload;

final class MatchHud {
    static final int PANEL = 0xCC101018, WHITE = 0xFFFFFFFF, RED = 0xFFFF4D4D;
    private static final int TOP = 4, HEIGHT = 22;

    private MatchHud() {}

    static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MatchSyncPayload d = MatchHudState.data;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (d == null || mc.player == null || mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;
        int cx = ctx.getScaledWindowWidth() / 2;

        Sides left = d.side() == Sides.DEFENDERS ? Sides.DEFENDERS : Sides.ATTACKERS;
        Sides right = left == Sides.ATTACKERS ? Sides.DEFENDERS : Sides.ATTACKERS;
        ctx.fill(cx - 62, TOP, cx + 62, TOP + HEIGHT, PANEL);
        team(ctx, tr, d.team(left), color(left), cx, -1);
        team(ctx, tr, d.team(right), color(right), cx, 1);

        boolean urgent = d.phase() == MatchPhase.LIVE && (d.planted() || MatchHudState.secondsLeft() <= 10);
        text(ctx, tr, d.clockRunning() ? MatchHudState.clockText() : "--:--", cx, TOP + 5, 1.5f,
                d.clockRunning() && urgent ? RED : WHITE);
        text(ctx, tr, label(d), cx, 42, 0.8f, 0xFFDDDDEE);
        banner(ctx, tr);
    }

    private static void team(DrawContext ctx, TextRenderer tr, MatchSyncPayload.Team t, int color, int cx, int direction) {
        int middle = cx + 47 * direction;
        text(ctx, tr, String.valueOf(t.score()), middle, TOP + 5, 1.5f, WHITE);
        ctx.fill(middle - 15, TOP + HEIGHT - 2, middle + 15, TOP + HEIGHT, color);
        for (int i = 0; i < t.total(); i++) {
            int x = cx + direction * (40 + i * 10) - 4;
            ctx.fill(x, 30, x + 8, 38, i < t.alive() ? color : 0x66333344);
        }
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
        if (d.phase() == MatchPhase.AGENT_SELECT) return phase;
        return "ROUND " + d.round() + "  -  " + phase
                + (d.suddenDeath() ? "  -  SUDDEN DEATH" : "") + "  -  " + MatchHudState.role(d.side());
    }

    private static void banner(DrawContext ctx, TextRenderer tr) {
        MatchHudState.Banner b = MatchHudState.banner;
        if (b == null) return;
        long age = System.currentTimeMillis() - b.startMs();
        if (age >= MatchHudState.BANNER_MS) {
            MatchHudState.banner = null;
            return;
        }
        float fade = Math.min(1f, Math.min(age / 200f, (MatchHudState.BANNER_MS - age) / 500f));
        int alpha = Math.max(8, (int) (fade * 255)) << 24; // Minecraft draws text with less alpha than this fully opaque
        int w = ctx.getScaledWindowWidth(), y = ctx.getScaledWindowHeight() / 2 - 70;
        ctx.fill(0, y - 14, w, y + 32, (int) (fade * 150) << 24 | 0x101018);
        text(ctx, tr, b.title(), w / 2, y - 6, 3f, alpha | b.color());
        text(ctx, tr, b.subtitle(), w / 2, y + 20, 1.1f, alpha | 0xFFFFFF);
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
