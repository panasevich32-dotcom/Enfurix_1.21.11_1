//package rich.screens.hud;
//
//import net.minecraft.client.MinecraftClient;
//import net.minecraft.client.gui.DrawContext;
//import net.minecraft.client.network.AbstractClientPlayerEntity;
//import net.minecraft.client.render.entity.EntityRenderer;
//import net.minecraft.client.render.entity.LivingEntityRenderer;
//import net.minecraft.client.render.entity.state.LivingEntityRenderState;
//import net.minecraft.client.util.math.MatrixStack;
//import net.minecraft.entity.LivingEntity;
//import net.minecraft.item.ItemStack;
//import net.minecraft.util.Identifier;
//import net.minecraft.util.math.MathHelper;
//import rich.client.draggables.AbstractHudElement;
//import rich.modules.impl.combat.Aura;
//import rich.util.ColorUtil;
//import rich.util.Instance;
//import rich.util.animations.Animation;
//import rich.util.animations.Decelerate;
//import rich.util.animations.Direction;
//import rich.util.render.Render2D;
//import rich.util.render.font.Fonts;
//import rich.util.render.item.ItemRender;
//
//public class TargetHudOld extends AbstractHudElement {
//
//    public static TargetHudOld getInstance() {
//        return Instance.get(TargetHudOld.class);
//    }
//
//    private final Animation animation = new Decelerate().setMs(650).setValue(1);
//    private final Animation faceAlphaAnimation = new Decelerate().setMs(125).setValue(1);
//
//    private LivingEntity lastTarget;
//    private float health = 0f;
//    private float absorption = 0f;
//    private float displayedDistance = 0f;
//    private long lastDistanceUpdate = 0;
//    private long animStartTime = 0;
//
//    public TargetHudOld() {
//        super("TargetHudOld", 10, 80, 120, 50, true);
//    }
//
//    @Override
//    public boolean visible() {
//        return scaleAnimation.getOutput().floatValue() > 0.01f;
//    }
//
//    @Override
//    public void tick() {
//        LivingEntity auraTarget = Aura.target;
//        if (auraTarget != null && auraTarget.isAlive()) {
//            lastTarget = auraTarget;
//            startAnimation();
//            faceAlphaAnimation.setDirection(Direction.FORWARDS);
//            animStartTime = System.currentTimeMillis();
//        } else if (isChat(mc.currentScreen)) {
//            lastTarget = mc.player;
//            startAnimation();
//            faceAlphaAnimation.setDirection(Direction.FORWARDS);
//            animStartTime = System.currentTimeMillis();
//        } else if (System.currentTimeMillis() - animStartTime > 500) {
//            stopAnimation();
//            faceAlphaAnimation.setDirection(Direction.BACKWARDS);
//        }
//    }
//
//    @Override
//    public void drawDraggable(DrawContext context, int alpha) {
//        if (lastTarget == null || alpha <= 0) return;
//
//        MatrixStack matrix = context.getMatrices();
//
//        float currentHp = lastTarget.getHealth();
//        float maxHp = lastTarget.getMaxHealth();
//        float currentAbsorption = lastTarget.getAbsorptionAmount();
//
//        // Smooth health animation
//        float targetHealthPercent = MathHelper.clamp(currentHp / maxHp, 0, 1);
//        health = lerp(health, targetHealthPercent, 0.15f);
//
//        float targetAbsorptionPercent = MathHelper.clamp(currentAbsorption / 20.0f, 0, 1);
//        absorption = lerp(absorption, targetAbsorptionPercent, 0.15f);
//
//        // Distance calculation
//        float actualDistance = mc.player.distanceTo(lastTarget);
//        float roundedDistance = Math.round(actualDistance * 2) / 2.0f;
//        long now = System.currentTimeMillis();
//        if (now - lastDistanceUpdate > 100) {
//            displayedDistance = lerp(displayedDistance, roundedDistance, 0.3f);
//            lastDistanceUpdate = now;
//        }
//
//        // Calculate dimensions
//        String name = lastTarget.getName().getString();
//        float nameWidth = Fonts.BOLD.getWidth(name, 7f);
//        String hpText = (int) Math.ceil(currentHp + currentAbsorption) + "hp";
//        float hpTextWidth = Fonts.BOLD.getWidth(hpText, 6f);
//
//        float baseWidth = Math.max(120, nameWidth + 50);
//        float hudWidth = baseWidth + 10;
//        float hudHeight = 45;
//
//        this.width = (int) hudWidth;
//        this.height = (int) hudHeight;
//
//        float x = getX();
//        float y = getY();
//
//        // Glass colors
//        int bgColor = ColorUtil.applyAlpha(0xFF101112, alpha);
//        int outlineColor = ColorUtil.applyAlpha(0xFFFFFFFF, (int) (alpha * 0.3f));
//        int accentColor = 0xFF6A6AFF;
//
//        // Background with blur effect
//        Render2D.rect(x, y, hudWidth, hudHeight, bgColor, 6);
//
//        // Health arc background
//        float arcCenterX = x + hudWidth - 18;
//        float arcCenterY = y + 22;
//
//        // Draw player face (simplified as a small square)
//        drawPlayerFace(context, lastTarget, x + 6, y + 6, 20, faceAlphaAnimation.getOutput().floatValue() * alpha / 255f);
//
//        // Name
//        Fonts.BOLD.draw(name, x + 30, y + 8, 7f, ColorUtil.applyAlpha(-1, alpha));
//
//        // Distance
//        String distText = String.format("Distance: %.1f", displayedDistance);
//        Fonts.BOLD.draw(distText, x + 30, y + 18, 5f, ColorUtil.applyAlpha(0xFFE1E1FF, alpha));
//
//        // Health circle background
//        Render2D.circle(arcCenterX, arcCenterY, 14, 2, ColorUtil.applyAlpha(0xFF333333, alpha), 32);
//
//        // Health arc (colored)
//        float healthAngle = health * 360f;
//        int healthColor = health > 0.5f ? ColorUtil.applyAlpha(0xFF00FF00, alpha) :
//                         health > 0.25f ? ColorUtil.applyAlpha(0xFFFFFF00, alpha) :
//                         ColorUtil.applyAlpha(0xFFFF0000, alpha);
//
//        if (healthAngle > 0) {
//            drawArc(arcCenterX, arcCenterY, 14, 2, healthAngle, healthColor);
//        }
//
//        // Absorption arc (gold)
//        if (absorption > 0 && currentAbsorption > 0) {
//            float absAngle = absorption * 360f;
//            int absColor = ColorUtil.applyAlpha(0xFFFFD700, alpha);
//            drawArc(arcCenterX, arcCenterY, 14, 2, Math.min(absAngle, healthAngle - 5), absColor);
//        }
//
//        // HP text in center of arc
//        Fonts.BOLD.draw(hpText, arcCenterX - hpTextWidth / 2, arcCenterY - 3, 6f, ColorUtil.applyAlpha(-1, alpha));
//
//        // Draw items
//        drawItems(context, lastTarget, x + 6, y + 32, alpha);
//    }
//
//    private void drawItems(DrawContext context, LivingEntity target, float x, float y, int alpha) {
//        ItemStack[] slots = new ItemStack[] {
//                target.getMainHandStack(),
//                target.getOffHandStack(),
//                target.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD),
//                target.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST),
//                target.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS),
//                target.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET)
//        };
//
//        float slotSize = 10;
//        float spacing = 12;
//
//        for (int i = 0; i < slots.length; i++) {
//            float itemX = x + i * spacing;
//
//            // Item slot background
//            int slotBg = ColorUtil.applyAlpha(0xFF1A1A1A, alpha);
//            Render2D.rect(itemX, y, slotSize, slotSize, slotBg, 2);
//
//            if (!slots[i].isEmpty()) {
//                float itemAlpha = alpha / 255f;
//                ItemRender.drawItemWithContext(context, slots[i], itemX + 1, y + 1, 0.5f, itemAlpha);
//            } else {
//                // Draw X for empty slot
//                String xText = "x";
//                float textWidth = Fonts.BOLD.getWidth(xText, 5f);
//                Fonts.BOLD.draw(xText, itemX + (slotSize - textWidth) / 2, y + 2.5f, 5f, ColorUtil.applyAlpha(0xFF888888, alpha));
//            }
//        }
//    }
//
//    private void drawPlayerFace(DrawContext context, LivingEntity entity, float x, float y, float size, float alpha) {
//        if (!(entity instanceof AbstractClientPlayerEntity player)) {
//            // Draw placeholder
//            int color = ColorUtil.applyAlpha(0xFF666666, (int) (alpha * 255));
//            Render2D.rect(x, y, size, size, color, 3);
//            return;
//        }
//
//        Identifier skinTexture = player.getSkinTextures().texture();
//        int faceColor = ColorUtil.applyAlpha(-1, (int) (alpha * 255));
//
//        // Draw the face texture (8x8 face area from skin)
//        // UV mapping: face is at x=8, y=8, size=8 in the skin texture
//        Render2D.texture(skinTexture, x, y, size, size, 8, 8, 8, 8, 64, 64, faceColor, false);
//
//        // Draw hurt overlay if player is hurt
//        if (entity.hurtTime > 0) {
//            int hurtAlpha = (int) (alpha * (entity.hurtTime / 10f) * 150);
//            int hurtColor = (hurtAlpha << 24) | 0xFF0000;
//            Render2D.rect(x, y, size, size, hurtColor, 3);
//        }
//    }
//
//    private void drawArc(float centerX, float centerY, float radius, float thickness, float angle, int color) {
//        // Simplified arc drawing using circle segments
//        int segments = (int) (angle / 10) + 1;
//        float startAngle = -90; // Start from top
//
//        for (int i = 0; i < segments; i++) {
//            float currentAngle = startAngle + (i * 10);
//            float nextAngle = Math.min(startAngle + angle, currentAngle + 10);
//
//            double rad1 = Math.toRadians(currentAngle);
//            double rad2 = Math.toRadians(nextAngle);
//
//            float x1 = centerX + (float) (Math.cos(rad1) * radius);
//            float y1 = centerY + (float) (Math.sin(rad1) * radius);
//            float x2 = centerX + (float) (Math.cos(rad2) * radius);
//            float y2 = centerY + (float) (Math.sin(rad2) * radius);
//
//            // Draw line segment (simplified - for better quality use Arc2D pipeline)
//            float innerR = radius - thickness;
//            float ix1 = centerX + (float) (Math.cos(rad1) * innerR);
//            float iy1 = centerY + (float) (Math.sin(rad1) * innerR);
//            float ix2 = centerX + (float) (Math.cos(rad2) * innerR);
//            float iy2 = centerY + (float) (Math.sin(rad2) * innerR);
//        }
//    }
//
//    private float lerp(float current, float target, float factor) {
//        return current + (target - current) * factor;
//    }
//}
