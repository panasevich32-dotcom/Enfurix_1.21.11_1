package rich.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import rich.client.draggables.HudOpacity;
import rich.client.draggables.AbstractHudElement;
import rich.modules.impl.combat.Aura;
import rich.util.ColorUtil;
import rich.util.animations.Animation;
import rich.util.animations.Decelerate;
import rich.util.animations.Direction;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;
import rich.util.render.item.ItemRender;

import java.awt.*;

public class TargetHud extends AbstractHudElement {

    private final Animation animation = new Decelerate().setMs(650).setValue(1);
    private final Animation faceAlphaAnimation = new Decelerate().setMs(125).setValue(1);

    private LivingEntity lastTarget;
    private Item lastItem = Items.AIR;
    private float health = 0;
    private float absorption = 0;
    private float displayedDistance = 0;
    private long lastDistanceUpdate = 0;
    private long animStartTime = 0;

    // Glass settings from old base
    private int glassOpacity = 180;
    private int glassStrength = 30;
    private float blurQuality = 12f;
    private float liquid = 0.5f;
    private static final Identifier STEVE_SKIN = Identifier.of("minecraft", "textures/entity/player/wide/steve.png");

    public TargetHud() {
        super("TargetHud", 10, 80, 120, 50, true);
    }

    @Override
    public boolean visible() {
        return scaleAnimation.getOutput().floatValue() > 0.01f;
    }

    @Override
    public void tick() {
        LivingEntity auraTarget = Aura.target;
        if (auraTarget != null && auraTarget.isAlive()) {
            lastTarget = auraTarget;
            startAnimation();
            faceAlphaAnimation.setDirection(Direction.FORWARDS);
            animStartTime = System.currentTimeMillis();
        } else if (isChat(mc.currentScreen)) {
            lastTarget = mc.player;
            startAnimation();
            faceAlphaAnimation.setDirection(Direction.FORWARDS);
            animStartTime = System.currentTimeMillis();
        } else if (System.currentTimeMillis() - animStartTime > 500) {
            stopAnimation();
            faceAlphaAnimation.setDirection(Direction.BACKWARDS);
        }
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (lastTarget == null || alpha <= 0) return;
        // Apply global opacity
        alpha = HudOpacity.applyGlobalOpacity(alpha);
        // Apply global blur
        float blurQuality = HudOpacity.getGlobalBlur();

        float currentHp = lastTarget.getHealth();
        float maxHp = lastTarget.getMaxHealth();
        float currentAbsorption = lastTarget.getAbsorptionAmount();

        // Smooth health animation
        float targetHealthPercent = MathHelper.clamp(currentHp / maxHp, 0, 1);
        health = lerp(health, targetHealthPercent, 0.15f);

        float targetAbsorptionPercent = MathHelper.clamp(currentAbsorption / 20.0f, 0, 1);
        absorption = lerp(absorption, targetAbsorptionPercent, 0.15f);

        // Distance calculation
        float actualDistance = mc.player.distanceTo(lastTarget);
        float roundedDistance = Math.round(actualDistance * 2) / 2.0f;
        long now = System.currentTimeMillis();
        if (now - lastDistanceUpdate > 100) {
            displayedDistance = lerp(displayedDistance, roundedDistance, 0.3f);
            lastDistanceUpdate = now;
        }

        // Calculate dimensions
        String name = lastTarget.getName().getString();
        float nameWidth = Fonts.BOLD.getWidth(name, 7f);
        String hpText = (int) Math.ceil(currentHp + currentAbsorption) + "hp";
        float hpTextWidth = Fonts.BOLD.getWidth(hpText, 6f);

        float baseWidth = Math.max(120, nameWidth + 50);
        float hudWidth = baseWidth + 10;
        float hudHeight = 50;

        this.width = (int) hudWidth;
        this.height = (int) hudHeight;

        float x = getX();
        float y = getY();

        // Glass colors from old base
        int glassColor = ColorUtil.applyAlpha(new Color(16, 17, 18, 255).getRGB(), glassOpacity * alpha / 255);
        int outlineColor = ColorUtil.applyAlpha(new Color(255, 255, 255, 80).getRGB(), (int)(glassStrength * 2.55f * alpha / 255));
        int accentColor = ColorUtil.applyAlpha(0xFF6A6AFF, alpha);

        // Background with blur
        Render2D.blur(x, y, hudWidth, hudHeight, blurQuality, 6, glassColor);
        Render2D.rect(x, y, hudWidth, hudHeight, glassColor, 6);
        Render2D.outline(x, y, hudWidth, (int) hudHeight, 0.5f, outlineColor, 6);

        // Health arc background (center right)
        float arcCenterX = x + hudWidth - 22;
        float arcCenterY = y + 22;

        // Draw player face (left side)
        drawPlayerFace(context, lastTarget, x + 6, y + 6, 22, faceAlphaAnimation.getOutput().floatValue() * alpha / 255f);

        // Name
        Fonts.BOLD.draw(name, x + 32, y + 8, 7f, ColorUtil.applyAlpha(-1, alpha));

        // Distance
        String distText = String.format("Distance: %.1f", displayedDistance);
        Fonts.BOLD.draw(distText, x + 32, y + 19, 5f, ColorUtil.applyAlpha(0xFFE1E1FF, alpha));

        // Health arc (colored)
        float healthAngle = health * 360f;
        int healthColor = health > 0.5f ? ColorUtil.applyAlpha(0xFF00FF00, alpha) :
                         health > 0.25f ? ColorUtil.applyAlpha(0xFFFFFF00, alpha) :
                         ColorUtil.applyAlpha(0xFFFF0000, alpha);

        // Draw arc (using rect segments as approximation)
        if (healthAngle > 0) {
            drawHealthArc(arcCenterX, arcCenterY, 16, 2, healthAngle, healthColor);
        }

        // Absorption arc (gold)
        if (absorption > 0 && currentAbsorption > 0) {
            float absAngle = absorption * 360f;
            int absColor = ColorUtil.applyAlpha(0xFFFFD700, alpha);
            drawHealthArc(arcCenterX, arcCenterY, 16, 2, Math.min(absAngle, healthAngle - 5), absColor);
        }

        // HP text in center of arc
        Fonts.BOLD.draw(hpText, arcCenterX - hpTextWidth / 2, arcCenterY - 3, 6f, ColorUtil.applyAlpha(-1, alpha));

        // Draw items (below face)
        drawItems(context, lastTarget, x + 6, y + 34, alpha);
    }

    private void drawItems(DrawContext context, LivingEntity target, float x, float y, int alpha) {
        ItemStack[] slots = new ItemStack[] {
                target.getMainHandStack(),
                target.getOffHandStack(),
                target.getEquippedStack(EquipmentSlot.HEAD),
                target.getEquippedStack(EquipmentSlot.CHEST),
                target.getEquippedStack(EquipmentSlot.LEGS),
                target.getEquippedStack(EquipmentSlot.FEET)
        };

        float slotSize = 10;
        float spacing = 12;

        for (int i = 0; i < slots.length; i++) {
            float itemX = x + i * spacing;

            // Item slot background
            int slotBg = ColorUtil.applyAlpha(0xFF1A1A1A, alpha);
            Render2D.rect(itemX, y, slotSize, slotSize, slotBg, 2);

            if (!slots[i].isEmpty()) {
                float itemAlpha = alpha / 255f;
                ItemRender.drawItemWithContext(context, slots[i], itemX + 1, y + 1, 0.5f, itemAlpha);
            } else {
                // Draw X for empty slot
                String xText = "x";
                float textWidth = Fonts.BOLD.getWidth(xText, 5f);
                Fonts.BOLD.draw(xText, itemX + (slotSize - textWidth) / 2, y + 2.5f, 5f, ColorUtil.applyAlpha(0xFF888888, alpha));
            }
        }
    }

    private void drawPlayerFace(DrawContext context, LivingEntity entity, float x, float y, float size, float alpha) {
        if (!(entity instanceof AbstractClientPlayerEntity player)) {
            // Draw placeholder
            int color = ColorUtil.applyAlpha(0xFF666666, (int) (alpha * 255));
            Render2D.rect(x, y, size, size, color, 3);
            return;
        }

        // Get skin from PlayerListEntry (correct API for newer MC versions)
        Identifier skinTexture = STEVE_SKIN;
        if (mc.getNetworkHandler() != null) {
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry != null) {
                skinTexture = entry.getSkinTextures().body().texturePath();
            }
        }
        int faceColor = ColorUtil.applyAlpha(-1, (int) (alpha * 255));

        // Draw the face texture with smoothness=0 for pixel-perfect rendering (non-blurry)
        Render2D.drawTexture(null, skinTexture, x, y, size, size, 8, 8, 8, 8, 64, 64, faceColor);

        // Draw hurt overlay if player is hurt
        if (entity.hurtTime > 0) {
            int hurtAlpha = (int) (alpha * (entity.hurtTime / 10f) * 150);
            int hurtColor = (hurtAlpha << 24) | 0xFF0000;
            Render2D.rect(x, y, size, size, hurtColor, 3);
        }
    }

    private void drawHealthArc(float centerX, float centerY, float radius, float thickness, float angle, int color) {
        // Use smooth arc rendering instead of dots
        Render2D.arc(centerX - radius, centerY - radius, radius * 2, thickness, angle, -90, color);
    }

    private float lerp(float current, float target, float factor) {
        return current + (target - current) * factor;
    }
}