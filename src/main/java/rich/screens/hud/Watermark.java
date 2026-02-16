package rich.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import rich.client.draggables.HudOpacity;
import rich.client.draggables.AbstractHudElement;
import rich.util.ColorUtil;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;

import java.awt.*;

public class Watermark extends AbstractHudElement {

    private int fpsCount = 0;
    private long lastFpsUpdate = 0;

    // Glass settings (from old base defaults)
    private int glassOpacity = 180;
    private int glassStrength = 30;
    private float blurQuality = 12f;
    private float liquid = 0.5f;

    public Watermark() {
        super("Watermark", 10, 10, 92, 20, true);
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        if (now - lastFpsUpdate > 100) {
            fpsCount = mc.getCurrentFps();
            lastFpsUpdate = now;
        }
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        // Apply global opacity
        alpha = HudOpacity.applyGlobalOpacity(alpha);
        // Apply global blur
        float blurQuality = HudOpacity.getGlobalBlur();

//        MatrixStack matrix = context.getMatrices();

        String name = "ENFURIX";
        String fps = String.valueOf(fpsCount);
        String split = " | ";

        float nameWidth = Fonts.BOLD.getWidth(name, 7.5f);
        float fpsWidth = Fonts.BOLD.getWidth(fps, 7.5f);
        float splitWidth = Fonts.BOLD.getWidth(split, 7.5f);

        // Calculate dimensions
        float totalWidth = nameWidth + splitWidth + fpsWidth + 20; // padding
        float totalHeight = 20f;

        this.width = (int) totalWidth + 12;
        this.height = (int) totalHeight;

        // Glass colors from old base
        int glassColor = ColorUtil.applyAlpha(new Color(16, 17, 18, 255).getRGB(), glassOpacity * alpha / 255);
        int outlineColor = ColorUtil.applyAlpha(new Color(255, 255, 255, 80).getRGB(), (int)(glassStrength * 2.55f * alpha / 255));
        int accentColor = 0xFF6A6AFF; // Purple accent

        float x = getX();
        float y = getY();

        // Blur background
        Render2D.blur(x, y, totalWidth + 12, totalHeight, blurQuality, 4, glassColor);

        // Glass rectangle with outline
        Render2D.rect(x, y, totalWidth + 12, totalHeight, glassColor, 4);
        Render2D.outline(x, y, totalWidth + 12, totalHeight, 0.5f, outlineColor, 4);

        float currentX = x + 6;
        float textY = y + (totalHeight - 8) / 2f;

        // Name
        Fonts.BOLD.draw(name, currentX, textY, 7.5f, ColorUtil.applyAlpha(accentColor, alpha));
        currentX += nameWidth + splitWidth - 3;

        // Splitter
        Fonts.BOLD.draw(split, currentX, textY, 7.5f, ColorUtil.applyAlpha(0xFFAAAAAA, (int)(alpha * 0.6f)));
        currentX += splitWidth - 3;

        // FPS
        Fonts.BOLD.draw(fps, currentX, textY, 7.5f, ColorUtil.applyAlpha(-1, alpha));
        currentX += fpsWidth + 6;

        // Icon (using category icon font)
        Fonts.ICONS.draw("w", currentX, textY - 0.5f, 8f, ColorUtil.applyAlpha(accentColor, alpha));
    }
}
