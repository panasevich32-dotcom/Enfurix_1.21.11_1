package fun.rich.display.hud;

import com.google.common.base.Suppliers;
import fun.rich.features.impl.render.Hud;
import fun.rich.utils.client.managers.api.draggable.AbstractDraggable;
import fun.rich.utils.display.atlasfont.msdf.MsdfFont;
import fun.rich.utils.display.font.Fonts;
import fun.rich.utils.display.shape.ShapeProperties;
import fun.rich.utils.display.color.ColorAssist;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;

import java.awt.Color;
import java.util.function.Supplier;

public class Watermark extends AbstractDraggable {
    private int fpsCount = 0;
    private static final Supplier<MsdfFont> ICONS_FONT_1 = Suppliers.memoize(() -> MsdfFont.builder().atlas("clienticon1").data("clienticon1").build());

    public Watermark() {
        super("Watermark", 10, 10, 92, 16, true);
    }

    @Override
    public void tick() {
        fpsCount = mc.getCurrentFps();
    }

    @Override
    public void drawDraggable(DrawContext e) {
        MatrixStack matrix = e.getMatrices();

        String name = "ENFURIX";
        String fps = String.valueOf(fpsCount);
        String split = " | ";

        float nameWidth = Fonts.getSize(15, Fonts.Type.MANROPEEXTRABOLD).getStringWidth(name);
        float fpsWidth = Fonts.getSize(15, Fonts.Type.MANROPEEXTRABOLD).getStringWidth(fps);
        float splitWidth = Fonts.getSize(15, Fonts.Type.DEFAULT).getStringWidth(split);
        float fpsIconWidth = Fonts.getSize(15, Fonts.Type.ICONSTYPENEW).getStringWidth("w");

        float totalWidth = nameWidth + splitWidth + fpsWidth + fpsIconWidth + 16;

        setWidth((int) totalWidth + 12);

        int glassOpacity = (int) Hud.getInstance().glassOpacitySetting.getValue();
        int glassStrength = (int) Hud.getInstance().glassStrengthSetting.getValue();
        float blurQuality = Hud.getInstance().blurStrengthSetting.getValue();
        float liquid = Hud.getInstance().liquidGlassSetting.getValue();

        int glassColor = ColorAssist.applyOpacity(new Color(16, 17, 18, 255).getRGB(), glassOpacity);
        int outlineColor = ColorAssist.applyOpacity(new Color(255, 255, 255, 80).getRGB(), Math.round(glassStrength * 2.55f));

        blur.render(ShapeProperties.create(matrix, getX(), getY(), totalWidth + 12, getHeight() + 4)
                .round(4f).quality(blurQuality).softness(liquid)
                .color(glassColor)
                .build());

        rectangle.render(ShapeProperties.create(matrix, getX(), getY(), totalWidth + 12, getHeight() + 4)
                .round(4f)
                .thickness(0.1f)
                .softness(liquid)
                .outlineColor(outlineColor)
                .color(glassColor)
                .build());

        float currentX = getX() + 6;

        Fonts.getSize(15, Fonts.Type.MANROPEEXTRABOLD).drawString(matrix, name, currentX, getY() + 8f, ColorAssist.getText());
        currentX += nameWidth + splitWidth;

        Fonts.getSize(15, Fonts.Type.DEFAULT).drawString(matrix, split, currentX - 3, getY() + 8f, ColorAssist.getText(0.6f));
        Fonts.getSize(15, Fonts.Type.MANROPEEXTRABOLD).drawString(matrix, fps, currentX + 3, getY() + 8f, ColorAssist.getText());
        currentX += fpsWidth + 6;

        Fonts.getSize(22, Fonts.Type.ICONSTYPENEW).drawString(matrix, "w", currentX, getY() + 7.5f, Hud.getInstance().colorSetting.getColor());

        ICONS_FONT_1.get().drawString(matrix, "D", getX() + getWidth() - 10, getY() + 4f, Hud.getInstance().colorSetting.getColor(), 11);
    }
}