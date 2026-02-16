package rich.screens.loading;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;

import java.awt.*;

public class Loading {

    private static Loading instance;

    private static final int TEXT_COLOR_WHITE = 0xFFFFFFFF;
    private static final int TEXT_COLOR_PURPLE = 0xFF9932CC; 
    private static final float FIXED_GUI_SCALE = 2.0f;

    private static final float TYPING_SPEED = 0.072f; // ~8 seconds for 11 chars
    private static final long MIN_DISPLAY_TIME = 8000L; // Total duration 8 seconds

    private float animatedProgress = 0f;
    private float targetProgress = 0f;
    private float pulseTime = 0f;
    private long lastRenderTime = 0L;
    private long startTime = 0L;
    private boolean initialized = false;

    private float contentAlpha = 0f;
    private boolean isFadingOut = false;
    private boolean readyToClose = false;

    private boolean resourcesLoaded = false;
    private boolean allTextsShown = false;
    private long lastTextShownTime = 0L;

    private final String part1 = "Enfurix";
    private final String part2 = "DLC";
    private final String fullText = part1 + part2;

    public Loading() {
        instance = this;
        this.startTime = Util.getMeasuringTimeMs();
    }

    public static Loading getInstance() {
        if (instance == null) {
            instance = new Loading();
        }
        return instance;
    }

    private int getFixedScaledWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 960;
        return (int) Math.ceil((double) client.getWindow().getFramebufferWidth() / FIXED_GUI_SCALE);
    }

    private int getFixedScaledHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 540;
        return (int) Math.ceil((double) client.getWindow().getFramebufferHeight() / FIXED_GUI_SCALE);
    }

    public void render(int width, int height, float opacity) {
        long currentTime = Util.getMeasuringTimeMs();

        // Auto fullscreen and hide cursor on first render
        if (!initialized && MinecraftClient.getInstance() != null && MinecraftClient.getInstance().getWindow() != null) {
            if (!MinecraftClient.getInstance().getWindow().isFullscreen()) {
                MinecraftClient.getInstance().getWindow().toggleFullscreen();
            }
            // Hide cursor completely
            org.lwjgl.glfw.GLFW.glfwSetInputMode(MinecraftClient.getInstance().getWindow().getHandle(), org.lwjgl.glfw.GLFW.GLFW_CURSOR, org.lwjgl.glfw.GLFW.GLFW_CURSOR_HIDDEN);
        }

        if (!initialized) {
            lastRenderTime = currentTime;
            startTime = currentTime; // Reset startTime on first actual render to fix lag
            initialized = true;
            contentAlpha = 0f; // Start from transparent for fade-in
        }

        float deltaTime = (currentTime - lastRenderTime) / 1000f;
        lastRenderTime = currentTime;
        deltaTime = MathHelper.clamp(deltaTime, 0.001f, 0.1f);

        updateAnimations(deltaTime, currentTime);

        int fixedWidth = getFixedScaledWidth();
        int fixedHeight = getFixedScaledHeight();

        Render2D.beginOverlay();

        // Solid black background
        Render2D.rect(0, 0, fixedWidth * 2, fixedHeight * 2, 0xFF000000, 0f);

        float finalContentAlpha = contentAlpha * opacity;

        if (finalContentAlpha > 0.001f) {
            renderLogo(fixedWidth, fixedHeight, finalContentAlpha, currentTime);
        }

        Render2D.endOverlay();
    }

    private void updateAnimations(float deltaTime, long currentTime) {
        pulseTime += deltaTime * 2f;
        animatedProgress = MathHelper.lerp(deltaTime * 5f, animatedProgress, targetProgress);

        if (!isFadingOut) {
            contentAlpha = Math.min(contentAlpha + deltaTime * 1.5f, 1f); // Smooth fade in (approx 0.6s)
        } else {
            contentAlpha -= deltaTime * 2.5f; // Faster fade out (~0.4 seconds)
            if (contentAlpha < 0f) {
                contentAlpha = 0f;
                // Restore cursor visibility
                org.lwjgl.glfw.GLFW.glfwSetInputMode(MinecraftClient.getInstance().getWindow().getHandle(), org.lwjgl.glfw.GLFW.GLFW_CURSOR, org.lwjgl.glfw.GLFW.GLFW_CURSOR_NORMAL);
                readyToClose = true;
            }
        }

        if (allTextsShown && resourcesLoaded && !isFadingOut) {
            long totalElapsed = currentTime - startTime;
            if (totalElapsed >= MIN_DISPLAY_TIME) {
                isFadingOut = true;
            }
        }
    }

    private void renderLogo(int width, int height, float opacity, long currentTime) {
        float centerX = width / 2f;
        float centerY = height / 2f; // Restore logo position to center

        long elapsedTime = currentTime - startTime;
        float elapsedSeconds = elapsedTime / 1000f;

        int charsToShow = Math.min(fullText.length(), (int) (elapsedSeconds / TYPING_SPEED));

        float fontSize = 16f;
        float y = centerY - fontSize / 2f;

        float currentX = centerX;
        
        float totalWidth = 0f;
        for (int i = 0; i < fullText.length(); i++) {
            String chStr = String.valueOf(fullText.charAt(i));
            float charW = Fonts.BOLD.getWidth(chStr, fontSize);
            totalWidth += charW * 0.95f;
        }
        
        currentX = centerX - totalWidth / 2f;
        int alphaInt = (int)(opacity * 255);
        
        for (int i = 0; i < charsToShow; i++) {
            char ch = fullText.charAt(i);
            String chStr = String.valueOf(ch);
            float charW = Fonts.BOLD.getWidth(chStr, fontSize);

            int color;
            if (i < part1.length()) {
                color = withAlpha(TEXT_COLOR_WHITE, alphaInt);
            } else {
                color = withAlpha(TEXT_COLOR_PURPLE, alphaInt);
            }

            try {
                Fonts.BOLD.draw(chStr, currentX, y, fontSize, color);
            } catch (Exception e) {}
            
            currentX += charW * 0.95f;
        }

        if (charsToShow >= fullText.length() && !allTextsShown) {
            allTextsShown = true;
            lastTextShownTime = currentTime;
        }

        renderWin11Spinner(centerX, y + fontSize + 100, currentTime, opacity); // Move spinner even lower below text
    }

    private void renderWin11Spinner(float centerX, float centerY, long currentTime, float alpha) {
        float radius = 6.0f; 
        float thickness = 2.0f; // Slightly thinner for elegance
        long animationDuration = 1500L; // Much faster rotation (1.5s) for "adequate" feel
        
        long elapsed = currentTime % animationDuration;
        float progress = elapsed / (float) animationDuration;
        
        float rotation = progress * 2 * (float)Math.PI;
        
        float arcLength = (float)(Math.PI / 2); 
        float startAngle = rotation - (float)(Math.PI / 2);
        
        int alphaInt = (int)(alpha * 255);
        int segments = 24;
        for (int i = 0; i < segments; i++) {
            float a1 = startAngle + arcLength * (i / (float) segments);
            float a2 = startAngle + arcLength * ((i + 1) / (float) segments);
            
            int color = withAlpha(0xFFFFFFFF, alphaInt);
            drawSpinnerSegment(centerX, centerY, radius, a1, a2, thickness, color);
        }
    }
    
    private void drawSpinnerSegment(float cx, float cy, float r, float a1, float a2, float thick, int color) {
        float x1 = cx + (float)Math.cos(a1) * r;
        float y1 = cy + (float)Math.sin(a1) * r;
        float x2 = cx + (float)Math.cos(a2) * r;
        float y2 = cy + (float)Math.sin(a2) * r;
        
        float segX = (x1 + x2) / 2 - thick / 2;
        float segY = (y1 + y2) / 2 - thick / 2;
        Render2D.rect(segX, segY, thick, thick, color, thick / 2);
    }

    public void setProgress(float progress) {
        this.targetProgress = MathHelper.clamp(progress, 0f, 1f);
    }

    public float getProgress() {
        return targetProgress;
    }

    public void reset() {
        animatedProgress = 0f;
        targetProgress = 0f;
        pulseTime = 0f;
        lastRenderTime = 0L;
        startTime = Util.getMeasuringTimeMs();
        initialized = false;
        contentAlpha = 0f;
        isFadingOut = false;
        readyToClose = false;
        resourcesLoaded = false;
        allTextsShown = false;
        lastTextShownTime = 0L;
    }

    public void markComplete() { resourcesLoaded = true; }
    public boolean isReadyToClose() { return readyToClose; }
    public boolean isContentFadedOut() { return isFadingOut && contentAlpha <= 0.01f; }
    public float getContentAlpha() { return contentAlpha; }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (MathHelper.clamp(alpha, 0, 255) << 24);
    }
}