package fun.rich.display.hud;

import fun.rich.common.animation.Direction;
import fun.rich.features.impl.render.Hud;
import fun.rich.utils.interactions.interact.PlayerInteractionHelper;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import fun.rich.utils.client.managers.api.draggable.AbstractDraggable;
import fun.rich.features.module.Module;
import fun.rich.utils.display.font.FontRenderer;
import fun.rich.utils.display.font.Fonts;
import fun.rich.utils.display.shape.ShapeProperties;
import fun.rich.utils.display.color.ColorAssist;
import fun.rich.utils.math.calc.Calculate;
import fun.rich.utils.client.chat.StringHelper;
import fun.rich.Rich;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.awt.*;

public class HotKeys extends AbstractDraggable {
    private List<Module> keysList = new ArrayList<>();
    private long lastKeyChange = 0;
    private String currentRandomKey = "NONE";

    public HotKeys() {
        super("Hot Keys", 300, 40, 80, 23, true);
    }

    @Override
    public boolean visible() {
        return Hud.getInstance().interfaceSettings.isSelected("Hot Keys") && (!keysList.isEmpty() || PlayerInteractionHelper.isChat(mc.currentScreen));
    }

    @Override
    public void tick() {
        keysList = Rich.getInstance().getModuleProvider().getModules().stream()
                .filter(module -> module.getAnimation().getOutput().floatValue() != 0 && module.getKey() != -1)
                .toList();
        if (keysList.isEmpty() && PlayerInteractionHelper.isChat(mc.currentScreen)) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastKeyChange >= 1000) {
                List<String> availableKeys = List.of("A", "B", "C", "D", "E");
                currentRandomKey = availableKeys.get(new Random().nextInt(availableKeys.size()));
                lastKeyChange = currentTime;
            }
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = context.getMatrices();
        FontRenderer fontModule = Fonts.getSize(13, Fonts.Type.DEFAULT);
        FontRenderer items = Fonts.getSize(12, Fonts.Type.DEFAULT);
        FontRenderer categoryIcon = Fonts.getSize(16, Fonts.Type.ICONSCATEGORY);
        FontRenderer icon = Fonts.getSize(19, Fonts.Type.ICONS);

        long activeModules = keysList.stream().filter(m -> !m.getAnimation().isFinished(Direction.BACKWARDS)).count();
        String moduleCountText = String.valueOf(activeModules);

        int glassOpacity = (int) Hud.getInstance().glassOpacitySetting.getValue();
        int glassStrength = (int) Hud.getInstance().glassStrengthSetting.getValue();
        float blurQuality = Hud.getInstance().blurStrengthSetting.getValue();
        float liquid = Hud.getInstance().liquidGlassSetting.getValue();

        int glassColor = ColorAssist.applyOpacity(new Color(16, 17, 18, 255).getRGB(), glassOpacity);
        int outlineColor = ColorAssist.applyOpacity(new Color(255, 255, 255, 80).getRGB(), Math.round(glassStrength * 2.55f));
        int accent = Hud.getInstance().colorSetting.getColor();

        float headerHeight = 15.5f;
        float listY = getY() + headerHeight;
        int rowCount = keysList.isEmpty() && PlayerInteractionHelper.isChat(mc.currentScreen) ? 1 : keysList.size();
        float rowHeight = 8f;
        float rowGap = 3f;
        float bottomPadding = 0.5f;
        float baseListHeight = (listY + 6f) - listY;
        float listHeight = Math.max(0f, baseListHeight + (rowHeight + rowGap) * Math.max(0, rowCount) + bottomPadding);

        blur.render(ShapeProperties.create(matrix, getX(), getY(), getWidth(), headerHeight)
                .round(3, 0, 3, 0).quality(blurQuality).softness(liquid)
                .color(glassColor)
                .build());

        rectangle.render(ShapeProperties.create(matrix, getX(), getY(), getWidth(), headerHeight)
                .round(3, 0, 3, 0)
                .thickness(0.1f)
                .softness(liquid)
                .outlineColor(outlineColor)
                .color(glassColor)
                .build());

        float textWidth = items.getStringWidth(moduleCountText);
        float boxWidth = textWidth + 6;

        items.drawString(matrix, "Active:", getX() + getWidth() - boxWidth - 22, getY() + 7, ColorAssist.getText(0.7f));
        items.drawString(matrix, moduleCountText, getX() + getWidth() - boxWidth - 3, getY() + 7, accent);

        rectangle.render(ShapeProperties.create(matrix, getX() + 18, getY() + 5, 0.5f, 6)
                .color(ColorAssist.getText(0.5F)).round(0F).build());

        blur.render(ShapeProperties.create(matrix, getX(), listY, getWidth(), listHeight)
                .round(0, 2, 0, 2).quality(blurQuality).softness(liquid)
                .color(glassColor)
                .build());

        rectangle.render(ShapeProperties.create(matrix, getX(), listY, getWidth(), listHeight)
                .round(0, 2, 0, 2)
                .thickness(0.1f)
                .softness(liquid)
                .outlineColor(outlineColor)
                .color(glassColor)
                .build());

        icon.drawString(matrix, "E", getX() + 5f, getY() + 6f, accent);
        fontModule.drawString(matrix, getName(), getX() + 22, getY() + 6.5f, ColorAssist.getText());

        float centerX = getX() + getWidth() / 2F;
        float rowStart = listY + 6f;
        float offset = 0f;
        int maxWidth = 80;

        if (keysList.isEmpty() && PlayerInteractionHelper.isChat(mc.currentScreen)) {
            float centerY = rowStart + offset;
            String name = "Example Module";
            String bind = "[" + currentRandomKey + "]";
            String iconChar = "A";
            int textColor = ColorAssist.getText();
            int color = accent;
            float bindWidth = fontModule.getStringWidth(bind);

            Calculate.scale(matrix, centerX, centerY, 1, 1, () -> {
                categoryIcon.drawString(matrix, iconChar, getX() + 4.5f, centerY + 1.5f, color);
                rectangle.render(ShapeProperties.create(matrix, getX() + 15F, centerY - 1, 0.5F, 7).color(ColorAssist.getOutline(1, 0.5F)).build());
                fontModule.drawString(matrix, name, getX() + 19, centerY + 1, textColor);
                fontModule.drawString(matrix, bind, getX() + getWidth() - bindWidth - 8, centerY + 1, color);
            });

            int width = (int) fontModule.getStringWidth(name + bind) + 28;
            maxWidth = Math.max(width, maxWidth);
            offset += rowHeight + rowGap;
        } else {
            for (int i = 0; i < keysList.size(); i++) {
                Module module = keysList.get(i);
                String bind = "[" + StringHelper.getBindName(module.getKey()) + "]";
                float centerY = rowStart + offset;
                float animation = module.getAnimation().getOutput().floatValue();
                String iconChar;
                switch (module.getCategory()) {
                    case COMBAT -> iconChar = "A";
                    case MOVEMENT -> iconChar = "B";
                    case RENDER -> iconChar = "C";
                    case PLAYER -> iconChar = "D";
                    case MISC -> iconChar = "E";
                    case CONFIGS -> iconChar = "F";
                    default -> iconChar = module.getCategory().getReadableName().substring(0, 1);
                }
                int textColor = ColorAssist.getText();
                int color = accent;
                float bindWidth = fontModule.getStringWidth(bind);

                Calculate.scale(matrix, centerX, centerY, animation, 1f, () -> {
                    categoryIcon.drawString(matrix, iconChar, getX() + 4.5f, centerY + 1.5f, color);
                    rectangle.render(ShapeProperties.create(matrix, getX() + 15F, centerY - 1, 0.5F, 7).color(ColorAssist.getOutline(1, 0.5F)).build());
                    fontModule.drawString(matrix, module.getName(), getX() + 19, centerY + 1, textColor);
                    fontModule.drawString(matrix, bind, getX() + getWidth() - bindWidth - 8, centerY + 1, color);
                });

                float width = fontModule.getStringWidth(module.getName() + bind) + 28;
                maxWidth = (int) Math.max(width, maxWidth);
                offset += (rowHeight + rowGap) * animation;
            }
        }

        setWidth(maxWidth + 16);
        setHeight((int) ((rowStart - getY()) + offset + bottomPadding));
    }
}