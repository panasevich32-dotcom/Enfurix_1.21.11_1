package rich.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.glfw.GLFW;
import rich.Initialization;
import rich.client.draggables.HudOpacity;
import rich.client.draggables.AbstractHudElement;
import rich.modules.module.ModuleStructure;
import rich.util.ColorUtil;
import rich.util.animations.Animation;
import rich.util.animations.Decelerate;
import rich.util.animations.Direction;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;

import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class HotKeys extends AbstractHudElement {

    private List<ModuleStructure> keysList = new ArrayList<>();
    private long lastKeyChange = 0;
    private String currentRandomKey = "NONE";

    // Glass settings from old base
    private int glassOpacity = 180;
    private int glassStrength = 30;
    private float blurQuality = 12f;
    private float liquid = 0.5f;

    public HotKeys() {
        super("HotKeys", 300, 40, 100, 23, true);
    }

    @Override
    public boolean visible() {
        return !keysList.isEmpty() || isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        if (Initialization.getInstance() != null &&
                Initialization.getInstance().getManager() != null &&
                Initialization.getInstance().getManager().getModuleRepository() != null) {

            keysList = Initialization.getInstance().getManager().getModuleRepository().modules().stream()
                    .filter(module -> {
                        Animation anim = module.getAnimation();
                        return module.isState() && anim != null && anim.getOutput().floatValue() != 0 && module.getKey() != -1;
                    })
                    .toList();
        }

        // Random key display when in chat and empty
        if (keysList.isEmpty() && isChat(mc.currentScreen)) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastKeyChange >= 1000) {
                List<String> availableKeys = List.of("A", "B", "C", "D", "E");
                currentRandomKey = availableKeys.get(new Random().nextInt(availableKeys.size()));
                lastKeyChange = currentTime;
            }
        }
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        // Apply global opacity
        alpha = HudOpacity.applyGlobalOpacity(alpha);
        // Apply global blur
        float blurQuality = HudOpacity.getGlobalBlur();
        long activeModules = keysList.stream()
                .filter(m -> !m.getAnimation().isFinished(Direction.BACKWARDS))
                .count();
        String moduleCountText = String.valueOf(activeModules);

        // Glass colors
        int glassColor = ColorUtil.applyAlpha(new Color(16, 17, 18, 255).getRGB(), glassOpacity * alpha / 255);
        int outlineColor = ColorUtil.applyAlpha(new Color(255, 255, 255, 80).getRGB(), (int)(glassStrength * 2.55f * alpha / 255));
        int accent = 0xFF6A6AFF;

        float headerHeight = 15.5f;
        float listY = getY() + headerHeight;
        int rowCount = keysList.isEmpty() && isChat(mc.currentScreen) ? 1 : keysList.size();
        float rowHeight = 8f;
        float rowGap = 3f;
        float bottomPadding = 0.5f;
        float baseListHeight = (listY + 6f) - listY;
        float listHeight = Math.max(0f, baseListHeight + (rowHeight + rowGap) * Math.max(0, rowCount) + bottomPadding);

        float x = getX();
        float y = getY();
        float width = Math.max(100, getWidth());

        // Header background with blur
        Render2D.blur(x, y, width, headerHeight, blurQuality, 4, glassColor);
        Render2D.rect(x, y, width, headerHeight, glassColor, 3, 0, 3, 0);
        Render2D.outline(x, y, width, headerHeight, 0.5f, outlineColor, 3, 0, 3, 0);

        // Module count box
        float textWidth = Fonts.BOLD.getWidth(moduleCountText, 6f);
        float boxWidth = textWidth + 6;

        Fonts.BOLD.draw("Active:", x + width - boxWidth - 25, y + 7, 6f, ColorUtil.applyAlpha(0xFFAAAAAA, (int)(alpha * 0.7f)));
        Fonts.BOLD.draw(moduleCountText, x + width - boxWidth - 6, y + 7, 6f, ColorUtil.applyAlpha(accent, alpha));

        // Divider line
        Render2D.rect(x + 18, y + 5, 0.5f, 6, ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f)), 0);

        // List background
        Render2D.blur(x, listY, width, listHeight, blurQuality, 4, glassColor);
        Render2D.rect(x, listY, width, listHeight, glassColor, 0, 2, 0, 2);
        Render2D.outline(x, listY, width, listHeight, 0.5f, outlineColor, 0, 2, 0, 2);

        // Icon and title
        Fonts.ICONS.draw("E", x + 5f, y + 6f, 7f, ColorUtil.applyAlpha(accent, alpha));
        Fonts.BOLD.draw(getName(), x + 22, y + 6.5f, 6.5f, ColorUtil.applyAlpha(-1, alpha));

        // Draw list items
        float centerX = x + width / 2F;
        float rowStart = listY + 6f;
        float offset = 0f;
        int maxWidth = 80;

        if (keysList.isEmpty() && isChat(mc.currentScreen)) {
            // Example entry
            float centerY = rowStart + offset;
            String name = "Example Module";
            String bind = "[" + currentRandomKey + "]";
            String iconChar = "A";
            int textColor = ColorUtil.applyAlpha(-1, alpha);
            int color = ColorUtil.applyAlpha(accent, alpha);
            float bindWidth = Fonts.BOLD.getWidth(bind, 6f);

            // Scale animation placeholder
            float anim = 1.0f;

            Fonts.CATEGORY_ICONS.draw(iconChar, x + 4.5f, centerY + 1.5f, 6f, color);
            Render2D.rect(x + 15F, centerY - 1, 0.5F, 7, ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f)), 0);
            Fonts.BOLD.draw(name, x + 19, centerY + 1, 6f, textColor);
            drawKeyIcon(x + width - 18, centerY, currentRandomKey, color, alpha);

            int itemWidth = (int) (Fonts.BOLD.getWidth(name, 6f) + bindWidth + 28);
            maxWidth = Math.max(itemWidth, maxWidth);
            offset += rowHeight + rowGap;
        } else {
            for (int i = 0; i < keysList.size(); i++) {
                ModuleStructure module = keysList.get(i);
                String bind = "[" + getBindName(module.getKey()) + "]";
                float centerY = rowStart + offset;
                float anim = module.getAnimation().getOutput().floatValue();
                String iconChar = getCategoryIcon(module.getCategory());
                int textColor = ColorUtil.applyAlpha(-1, alpha);
                int color = ColorUtil.applyAlpha(accent, alpha);
                float bindWidth = Fonts.BOLD.getWidth(bind, 6f);

                // Scale based on animation
                float scale = anim;

                Fonts.CATEGORY_ICONS.draw(iconChar, x + 4.5f, centerY + 1.5f, 6f, color);
                Render2D.rect(x + 15F, centerY - 1, 0.5F, 7, ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f * scale)), 0);
                Fonts.BOLD.draw(module.getName(), x + 19, centerY + 1, 6f, textColor);
                drawKeyIcon(x + width - 18, centerY, getBindName(module.getKey()), color, (int)(alpha * scale));

                float itemWidth = Fonts.BOLD.getWidth(module.getName(), 6f) + bindWidth + 28;
                maxWidth = (int) Math.max(itemWidth, maxWidth);
                offset += (rowHeight + rowGap) * anim;
            }
        }

        setWidth(maxWidth + 16);
        setHeight((int) ((rowStart - y) + offset + bottomPadding));
    }

    private String getCategoryIcon(rich.modules.module.category.ModuleCategory category) {
        return switch (category) {
            case COMBAT -> "a";
            case MOVEMENT -> "b";
            case RENDER -> "c";
            case PLAYER -> "d";
            case MISC -> "e";
            case AUTOBUY -> "g";
            default -> "f";
        };
    }

    private String getBindName(int key) {
        if (key == -1 || key == 0) return "NONE";

        return switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> "ESC";
            case GLFW.GLFW_KEY_SPACE -> "SPC";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LSH";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RSH";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LCTR";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RCTR";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LALT";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RALT";
            case GLFW.GLFW_KEY_UP -> "UP";
            case GLFW.GLFW_KEY_DOWN -> "DWN";
            case GLFW.GLFW_KEY_ENTER -> "ENT";
            case GLFW.GLFW_KEY_APOSTROPHE -> "'";
            case GLFW.GLFW_KEY_COMMA -> ",";
            case GLFW.GLFW_KEY_MINUS -> "-";
            case GLFW.GLFW_KEY_PERIOD -> ".";
            case GLFW.GLFW_KEY_SLASH -> "/";
            case GLFW.GLFW_KEY_SEMICOLON -> ";";
            case GLFW.GLFW_KEY_EQUAL -> "=";
            case GLFW.GLFW_KEY_LEFT_BRACKET -> "[";
            case GLFW.GLFW_KEY_BACKSLASH -> "\\";
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> "]";
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> "`";
            case GLFW.GLFW_KEY_CAPS_LOCK -> "CAPS";
            case GLFW.GLFW_KEY_SCROLL_LOCK -> "SCL";
            case GLFW.GLFW_KEY_NUM_LOCK -> "NUM";
            case GLFW.GLFW_KEY_PRINT_SCREEN -> "PRT";
            case GLFW.GLFW_KEY_PAUSE -> "PAU";
            case GLFW.GLFW_KEY_INSERT -> "INS";
            case GLFW.GLFW_KEY_DELETE -> "DEL";
            case GLFW.GLFW_KEY_HOME -> "HOM";
            case GLFW.GLFW_KEY_END -> "END";
            case GLFW.GLFW_KEY_PAGE_UP -> "PGU";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "PGD";
            default -> {
                if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) {
                    yield String.valueOf((char) ('A' + (key - GLFW.GLFW_KEY_A)));
                }
                if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
                    yield String.valueOf((char) ('0' + (key - GLFW.GLFW_KEY_0)));
                }
                String name = GLFW.glfwGetKeyName(key, 0);
                yield (name != null) ? name.toUpperCase() : "K" + key;
            }
        };
    }

    private void drawKeyIcon(float x, float y, String keyText, int color, int alpha) {
        float keyWidth = Math.max(12, Fonts.BOLD.getWidth(keyText, 5f) + 4);
        float keyHeight = 9;

        // Key background with accent color
        int bgColor = ColorUtil.applyAlpha(color, (int)(alpha * 0.15f));
        int textColor = ColorUtil.applyAlpha(color, alpha);

        Render2D.rect(x, y, keyWidth, keyHeight, bgColor, 2);

        // Center the key text
        float textWidth = Fonts.BOLD.getWidth(keyText, 5f);
        float textX = x + (keyWidth - textWidth) / 2f;
        float textY = y + 1.5f;

        Fonts.BOLD.draw(keyText, textX, textY, 5f, textColor);
    }
}
