package rich.screens;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import rich.screens.menu.MainMenuScreen;
import rich.util.render.font.Fonts;

import java.awt.*;

public class SplashScreen extends Screen {
    private long startTime;
    private boolean initialized = false;
    
    private final String part1 = "Enfurix";
    private final String part2 = "DLC";
    private final String fullText = part1 + part2;
    
    private static final float TYPING_SPEED = 0.5f; // Увеличено для растягивания на 30 сек
    private static final float PAUSE_BEFORE_FINISH = 20.0f; // Пауза перед исчезновением
    private static final float FADE_OUT_DURATION = 2.5f; // Плавное исчезновение
    
    private float fontSize = 32f;
    private Font customFont;
    
    public SplashScreen() {
        super(Text.literal("Splash"));
        loadCustomFont();
    }
    
    private void loadCustomFont() {
        try {
            customFont = new Font("Times New Roman", Font.PLAIN, (int) fontSize);
        } catch (Exception e) {
            customFont = null;
        }
    }
    
    @Override
    protected void init() {
        super.init();
        if (!initialized) {
            startTime = System.currentTimeMillis();
            initialized = true;
        }
    }
    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        
        long currentTime = System.currentTimeMillis();
        float elapsedSeconds = (currentTime - startTime) / 1000f;
        
        int screenWidth = this.width;
        int screenHeight = this.height;
        float centerX = screenWidth / 2f;
        float centerY = screenHeight / 2f;
        
        // Calculate animation progress
        int charsToShow = Math.min(fullText.length(), (int) (elapsedSeconds / TYPING_SPEED));
        float typingProgress = MathHelper.clamp(elapsedSeconds / (fullText.length() * TYPING_SPEED), 0f, 1f);
        
        // Build visible text
        StringBuilder visibleText = new StringBuilder();
        for (int i = 0; i < charsToShow && i < fullText.length(); i++) {
            visibleText.append(fullText.charAt(i));
        }
        
        // Fade in at start
        float fadeInAlpha = MathHelper.clamp(elapsedSeconds / 0.3f, 0f, 1f);
        
        // Check if typing finished and pause passed
        float totalTypingTime = fullText.length() * TYPING_SPEED;
        float fadeOutStart = totalTypingTime + PAUSE_BEFORE_FINISH;
        
        float fadeOutProgress = 0f;
        if (elapsedSeconds > fadeOutStart) {
            fadeOutProgress = MathHelper.clamp((elapsedSeconds - fadeOutStart) / FADE_OUT_DURATION, 0f, 1f);
        }
        
        int alpha = (int) (255 * fadeInAlpha * (1f - fadeOutProgress));
        
        // Render text
        String currentText = visibleText.toString();
        if (!currentText.isEmpty()) {
            renderAnimatedText(context, currentText, centerX, centerY, alpha);
        }
        
        // Transition to main menu when done
        if (fadeOutProgress >= 1f || (elapsedSeconds > fadeOutStart + FADE_OUT_DURATION)) {
            MinecraftClient.getInstance().setScreen(new MainMenuScreen());
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
    
    private void renderAnimatedText(DrawContext context, String text, float centerX, float centerY, int alpha) {
        int whiteColor = (alpha << 24) | 0xFFFFFF;
        int purpleColor = (alpha << 24) | 0x9932CC; // Dark orchid purple
        
        float totalWidth = getTextWidth(fullText);
        float startX = centerX - totalWidth / 2f;
        float y = centerY - fontSize / 2f;
        
        float currentX = startX;
        
        // Render "Enfurix" in white
        for (int i = 0; i < text.length() && i < part1.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            if (customFont != null) {
                drawChar(context, ch, currentX, y, whiteColor);
            } else {
                // Fallback to default font
                context.drawTextWithShadow(this.textRenderer, ch, (int) currentX, (int) y, whiteColor);
            }
            currentX += getCharWidth(ch);
        }
        
        // Render "DLC" in purple
        for (int i = part1.length(); i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            if (customFont != null) {
                drawChar(context, ch, currentX, y, purpleColor);
            } else {
                context.drawTextWithShadow(this.textRenderer, ch, (int) currentX, (int) y, purpleColor);
            }
            currentX += getCharWidth(ch);
        }
    }
    
    private void drawChar(DrawContext context, String ch, float x, float y, int color) {
        // Use FontRenderer if available
        try {
            Fonts.BOLD.draw(ch, x, y, fontSize, color);
        } catch (Exception e) {
            // Fallback
            context.drawTextWithShadow(this.textRenderer, ch, (int) x, (int) y, color);
        }
    }
    
    private float getCharWidth(String ch) {
        // Approximate width for Times New Roman
        return fontSize * 0.55f;
    }
    
    private float getTextWidth(String text) {
        return text.length() * fontSize * 0.55f;
    }
    
    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
    
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Solid black background
        context.fill(0, 0, this.width, this.height, 0xFF000000);
    }
}
