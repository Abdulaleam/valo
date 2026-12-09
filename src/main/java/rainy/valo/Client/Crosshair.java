package rainy.valo.Client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;

public final class Crosshair {
    public static final int COLOR = 0xFF00FFFF;
    public static final int LENGTH = 4;
    public static final int THICKNESS = 2;
    public static final int GAP = 2;

    public static float spread = 0f;

    private Crosshair() {}

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !mc.options.getPerspective().isFirstPerson())
            return;

        Window w = mc.getWindow();
        float guiScale = (float) w.getScaleFactor();
        int fbW = w.getFramebufferWidth(), fbH = w.getFramebufferHeight();
        int px = Math.max(1, Math.round(fbH / 1080f));

        int t = THICKNESS * px;
        int len = LENGTH * px;
        int gap = Math.round((GAP + spread) * px);
        int cx = fbW / 2, cy = fbH / 2;
        int half = t / 2;

        ctx.getMatrices().push();
        ctx.getMatrices().scale(1f / guiScale, 1f / guiScale, 1f);
        ctx.fill(cx - half - gap - len, cy - half, cx - half - gap, cy - half + t, COLOR);
        ctx.fill(cx - half + t + gap, cy - half, cx - half + t + gap + len, cy - half + t, COLOR);
        ctx.fill(cx - half, cy - half - gap - len, cx - half + t, cy - half - gap, COLOR);
        ctx.fill(cx - half, cy - half + t + gap, cx - half + t, cy - half + t + gap + len, COLOR);
        ctx.getMatrices().pop();

    }
}
