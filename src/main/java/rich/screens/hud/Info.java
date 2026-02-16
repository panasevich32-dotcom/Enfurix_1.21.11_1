package rich.screens.hud;

import net.minecraft.client.gui.DrawContext;
import rich.client.draggables.AbstractHudElement;
import rich.modules.impl.render.Hud;
import rich.util.ColorUtil;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;

import java.awt.*;

public class Info extends AbstractHudElement {

    private double lastX = 0;
    private double lastZ = 0;
    private double currentBps = 0;
    private double displayBps = 0;
    private double targetBps = 0;
    private long lastUpdateTime = 0;

    private static final double BPS_SMOOTHING = 0.05;
    private static final double DISPLAY_SMOOTHING = 0.03;

    public Info() {
        super("Info", 10, 0, 200, 24, true);
        startAnimation();
    }

    @Override
    public void tick() {
    }

    private double roundToStep(double value, double step) {
        return Math.round(value / step) * step;
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        if (mc.player == null) return;

        long currentTime = System.currentTimeMillis();
        double deltaTime = (currentTime - lastUpdateTime) / 1000.0;
        if (deltaTime > 0.5) deltaTime = 0; // Prevent huge jumps after lag

        if (lastUpdateTime > 0 && deltaTime > 0) {
            double dx = mc.player.getX() - lastX;
            double dz = mc.player.getZ() - lastZ;
            double distance = Math.sqrt(dx * dx + dz * dz);
            double instantBps = distance / deltaTime;

            currentBps = currentBps + (instantBps - currentBps) * BPS_SMOOTHING;
            targetBps = roundToStep(currentBps, 0.01);
        }

        displayBps = displayBps + (targetBps - displayBps) * 0.1; // Smoother display

        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
        lastUpdateTime = currentTime;

        float x = getX();
        float y = getY();

        String xVal = String.valueOf((int) mc.player.getX());
        String yVal = String.valueOf((int) mc.player.getY());
        String zVal = String.valueOf((int) mc.player.getZ());
        String bps = String.format("%.2f b/s", displayBps);

        float size = 7.8f;
        float padding = 8;
        float gap = 6;

        float xW = Fonts.BOLD.getWidth("X: ", size);
        float xVW = Fonts.BOLD.getWidth(xVal, size);
        float yW = Fonts.BOLD.getWidth("Y: ", size);
        float yVW = Fonts.BOLD.getWidth(yVal, size);
        float zW = Fonts.BOLD.getWidth("Z: ", size);
        float zVW = Fonts.BOLD.getWidth(zVal, size);
        float bpsW = Fonts.BOLD.getWidth(bps, size);

        float totalWidth = padding * 2 + xW + xVW + gap + yW + yVW + gap + zW + zVW + gap * 2 + bpsW;
        float height = 20.0f;

        this.width = (int) totalWidth;
        this.height = (int) height;

        int bgColor = ColorUtil.applyAlpha(0xFF191919, (int) (alpha * 0.5f));
        int accent = ColorUtil.purpleBlue(5, 0);

        Render2D.blur(x, y, totalWidth, height, 22, 4, bgColor);

        float curX = x + padding;

        // Render Coords
        Fonts.BOLD.draw("X: ", curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(0xFFAAAAAA, alpha));
        curX += xW;
        Fonts.BOLD.draw(xVal, curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(0xFFFFFFFF, alpha));
        curX += xVW + gap;

        Fonts.BOLD.draw("Y: ", curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(0xFFAAAAAA, alpha));
        curX += yW;
        Fonts.BOLD.draw(yVal, curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(0xFFFFFFFF, alpha));
        curX += yVW + gap;

        Fonts.BOLD.draw("Z: ", curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(0xFFAAAAAA, alpha));
        curX += zW;
        Fonts.BOLD.draw(zVal, curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(0xFFFFFFFF, alpha));
        curX += zVW + gap;

        // Separator
        Render2D.rect(curX + 2, y + 5, 0.5f, height - 10, ColorUtil.applyAlpha(0xFFFFFFFF, (int)(alpha * 0.15f)));
        curX += gap + 2;

        // BPS
        Fonts.BOLD.draw(bps, curX, y + height / 2 - 3.5f, size, ColorUtil.applyAlpha(accent, alpha));
    }
}
