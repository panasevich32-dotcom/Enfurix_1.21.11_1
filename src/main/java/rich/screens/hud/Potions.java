package rich.screens.hud;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.RemoveEntityStatusEffectS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import rich.client.draggables.HudOpacity;
import rich.client.draggables.AbstractHudElement;
import rich.events.api.EventHandler;
import rich.events.impl.PacketEvent;
import rich.util.ColorUtil;
import rich.util.animations.Animation;
import rich.util.animations.Decelerate;
import rich.util.animations.Direction;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;

import java.awt.*;
import java.util.*;
import java.util.List;

public class Potions extends AbstractHudElement {

    private final List<Potion> list = new ArrayList<>();

    private static final RegistryEntry<StatusEffect>[] NEGATIVE_EFFECTS = new RegistryEntry[] {
            StatusEffects.POISON, StatusEffects.WITHER, StatusEffects.NAUSEA, StatusEffects.BLINDNESS,
            StatusEffects.HUNGER, StatusEffects.SLOWNESS, StatusEffects.MINING_FATIGUE, StatusEffects.INSTANT_DAMAGE,
            StatusEffects.WEAKNESS, StatusEffects.LEVITATION, StatusEffects.UNLUCK, StatusEffects.BAD_OMEN
    };

    private long lastEffectChange = 0;
    private RegistryEntry<StatusEffect> currentRandomEffect = StatusEffects.SPEED;

    // Glass settings
    private int glassOpacity = 180;
    private int glassStrength = 30;
    private float blurQuality = 12f;
    private float liquid = 0.5f;
    private int accentColor = 0xFF6A6AFF;

    public Potions() {
        super("Potions", 200, 40, 100, 50, true);
    }

    @Override
    public boolean visible() {
        return !list.isEmpty() || isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        list.removeIf(p -> p.anim.isFinished(Direction.BACKWARDS));

        // Random effect for chat preview
        if (list.isEmpty() && isChat(mc.currentScreen)) {
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastEffectChange >= 1000) {
                List<RegistryEntry<StatusEffect>> effects = new ArrayList<>();
                for (Identifier id : Registries.STATUS_EFFECT.getIds()) {
                    Registries.STATUS_EFFECT.getEntry(id).ifPresent(effects::add);
                }
                if (!effects.isEmpty()) {
                    currentRandomEffect = effects.get(new Random().nextInt(effects.size()));
                    lastEffectChange = currentTime;
                }
            }
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (mc.player == null) return;

        if (!e.isSend()) switch (e.getPacket()) {
            case EntityStatusEffectS2CPacket effect -> {
                if (effect.getEntityId() == mc.player.getId()) {
                    RegistryEntry<StatusEffect> effectId = effect.getEffectId();
                    // Remove existing effect of same type
                    list.stream()
                            .filter(p -> p.effect.getEffectType().getIdAsString().equals(effectId.getIdAsString()))
                            .forEach(s -> s.anim.setDirection(Direction.BACKWARDS));

                    list.add(new Potion(
                            new StatusEffectInstance(effectId, effect.getDuration(), effect.getAmplifier(),
                                    effect.isAmbient(), effect.shouldShowParticles(), effect.shouldShowIcon()),
                            new Decelerate().setMs(150).setValue(1.0F)
                    ));
                }
            }
            case RemoveEntityStatusEffectS2CPacket effect -> {
                list.stream()
                        .filter(s -> s.effect.getEffectType().getIdAsString().equals(effect.effect().getIdAsString()))
                        .forEach(s -> s.anim.setDirection(Direction.BACKWARDS));
            }
            case PlayerRespawnS2CPacket p -> list.clear();
            case GameJoinS2CPacket p -> list.clear();
            default -> {}
        }
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        // Apply global opacity
        alpha = HudOpacity.applyGlobalOpacity(alpha);
        // Apply global blur
        float blurQuality = HudOpacity.getGlobalBlur();
//        MatrixStack matrix = context.getMatrices();

        // Glass colors
        int glassColor = ColorUtil.applyAlpha(new Color(16, 17, 18, 255).getRGB(), glassOpacity * alpha / 255);
        int outlineColor = ColorUtil.applyAlpha(new Color(255, 255, 255, 80).getRGB(), (int)(glassStrength * 2.55f * alpha / 255));
        int accent = ColorUtil.applyAlpha(accentColor, alpha);

        long activeEffects = list.stream()
                .filter(p -> !p.anim.isFinished(Direction.BACKWARDS))
                .count();
        String effectCountText = String.valueOf(activeEffects);
        float textWidth = Fonts.BOLD.getWidth(effectCountText, 6f);
        float boxWidth = textWidth + 6;

        float headerHeight = 18f;
        float listY = getY() + headerHeight;
        float width = Math.max(100, getWidth());

        // Header background
        Render2D.blur(getX(), getY(), width, headerHeight, blurQuality, 4, glassColor);
        Render2D.rect(getX(), getY(), width, headerHeight, glassColor, 4, 0, 4, 0);
        Render2D.outline(getX(), getY(), width, headerHeight, 0.5f, outlineColor, 4, 0, 4, 0);

        // Active count
        Fonts.BOLD.draw("Active:", getX() + width - boxWidth - 22, getY() + 7, 5f, ColorUtil.applyAlpha(0xFFAAAAAA, (int)(alpha * 0.7f)));
        Fonts.BOLD.draw(effectCountText, getX() + width - boxWidth - 3, getY() + 7, 6f, accent);

        // Divider
        Render2D.rect(getX() + 18, getY() + 5, 0.5f, 6, ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f)), 0);

        // Calculate list height
        float rowHeight = 11f;
        float listHeight = (list.isEmpty() && isChat(mc.currentScreen) ? 1 : list.size()) * rowHeight + 4;

        // List background
        Render2D.blur(getX(), listY, width, listHeight, blurQuality, 4, glassColor);
        Render2D.rect(getX(), listY, width, listHeight, glassColor, 0, 4, 0, 4);
        Render2D.outline(getX(), listY, width, listHeight, 0.5f, outlineColor, 0, 4, 0, 4);

        // Icon and title
        Fonts.ICONS.draw("C", getX() + 5f, getY() + 6.5f, 7f, accent);
        Fonts.BOLD.draw(getName(), getX() + 22, getY() + 6.5f, 6.5f, ColorUtil.applyAlpha(-1, alpha));

        // Draw effects
        float centerX = getX() + width / 2.0F;
        int offset = 6;
        int maxWidth = 95;

        float currentY = listY + 4;

        if (list.isEmpty() && isChat(mc.currentScreen)) {
            // Example entry
            String name = "Example effect";
            String duration = "**:**";
            int textColor = ColorUtil.applyAlpha(-1, alpha);
            int colorWithAlpha = ColorUtil.applyAlpha(-1, alpha);

            // Draw effect icon
            Fonts.ICONS.draw("C", getX() + 4, currentY - 1, 7f, accent);

            // Divider
            Render2D.rect(getX() + 16, currentY, 0.5f, 7, ColorUtil.applyAlpha(0xFF666666, (int)(alpha * 0.5f)), 0);

            // Name
            Fonts.BOLD.draw(name, getX() + 20, currentY + 1, 6f, colorWithAlpha);

            // Duration
            float durWidth = Fonts.BOLD.getWidth(duration, 6f);
            Fonts.BOLD.draw(duration, getX() + width - durWidth - 8, currentY + 1, 6f, ColorUtil.applyAlpha(0xFFE1E1FF, alpha));

            int width1 = (int) (Fonts.BOLD.getWidth(name, 6f) + durWidth + 30);
            maxWidth = Math.max(width1, maxWidth);
            offset += 11;
        } else {
            for (Potion potion : list) {
                StatusEffectInstance effect = potion.effect;
                float animation = potion.anim.getOutput().floatValue();
                int amplifier = effect.getAmplifier();
                String name = effect.getEffectType().value().getName().getString();
                String duration = getDuration(effect);
                String lvl = amplifier > 0 ? Formatting.RED + " " + (amplifier + 1) + Formatting.RESET : "";
                boolean isBadEffect = isBadEffect(effect.getEffectType());

                int textColor = isBadEffect ? ColorUtil.rgba(255, 85, 75, 255) : -1;
                int textAlpha = 255;

                // Blinking when low duration
                if (effect.getDuration() <= 200 && effect.getDuration() > 0) {
                    double output = 0.5 + 0.5 * Math.cos(2 * Math.PI * (System.currentTimeMillis() % 700) / 700.0);
                    textAlpha = (int) (100 + (155 * output));
                } else if (effect.getDuration() == 0) {
                    textAlpha = 0;
                }

                int colorWithAlpha = isBadEffect ?
                        ColorUtil.applyAlpha(ColorUtil.rgba(255, 85, 75, textAlpha), (int)(alpha * animation)) :
                        ColorUtil.applyAlpha(ColorUtil.applyAlpha(-1, textAlpha), (int)(alpha * animation));

                int durationColor = ColorUtil.applyAlpha(0xFFE1E1FF, (int)(alpha * animation));

                if (animation > 0.01f) {
                    // Draw effect icon
                    String effectIcon = getEffectIcon(effect.getEffectType());
                    Fonts.ICONS.draw(effectIcon, getX() + 4, currentY - 1, 7f, colorWithAlpha);

                    // Divider
                    Render2D.rect(getX() + 16, currentY, 0.5f, 7,
                            ColorUtil.applyAlpha(0xFF666666, (int)(alpha * animation * 0.5f)), 0);

                    // Name
                    Fonts.BOLD.draw(name, getX() + 20, currentY + 1, 6f, colorWithAlpha);

                    // Level
                    if (amplifier > 0) {
                        String level = " " + (amplifier + 1);
                        Fonts.BOLD.draw(level, getX() + 20 + Fonts.BOLD.getWidth(name, 6f), currentY + 1,
                                6f, colorWithAlpha);
                    }

                    // Duration
                    float durWidth = Fonts.BOLD.getWidth(duration, 6f);
                    Fonts.BOLD.draw(duration, getX() + width - durWidth - 8, currentY + 1, 6f, durationColor);

                    int rowWidth = (int) (Fonts.BOLD.getWidth(name + lvl + duration, 6f) + 30);
                    maxWidth = Math.max(rowWidth, maxWidth);
                }

                currentY += rowHeight * animation;
                offset += (int) (11 * animation);
            }
        }

        setWidth(Math.max(100, maxWidth));
        setHeight(offset + 10);
    }

    private String getDuration(StatusEffectInstance pe) {
        int var1 = pe.getDuration();
        int mins = var1 / 1200;
        return pe.isInfinite() || mins > 60 ? "**:**" : mins + ":" + String.format("%02d", (var1 % 1200) / 20);
    }

    private boolean isBadEffect(RegistryEntry<StatusEffect> effect) {
        for (RegistryEntry<StatusEffect> negativeEffect : NEGATIVE_EFFECTS) {
            if (effect == negativeEffect) {
                return true;
            }
        }
        return false;
    }

    private String getEffectIcon(RegistryEntry<StatusEffect> effect) {
        return switch (effect.value()) {
            case StatusEffect s when s == StatusEffects.SPEED.value() -> "H";
            case StatusEffect s when s == StatusEffects.SLOWNESS.value() -> "I";
            case StatusEffect s when s == StatusEffects.HASTE.value() -> "J";
            case StatusEffect s when s == StatusEffects.MINING_FATIGUE.value() -> "K";
            case StatusEffect s when s == StatusEffects.STRENGTH.value() -> "L";
            case StatusEffect s when s == StatusEffects.INSTANT_HEALTH.value() -> "M";
            case StatusEffect s when s == StatusEffects.INSTANT_DAMAGE.value() -> "N";
            case StatusEffect s when s == StatusEffects.JUMP_BOOST.value() -> "O";
            case StatusEffect s when s == StatusEffects.NAUSEA.value() -> "P";
            case StatusEffect s when s == StatusEffects.REGENERATION.value() -> "Q";
            case StatusEffect s when s == StatusEffects.RESISTANCE.value() -> "R";
            case StatusEffect s when s == StatusEffects.FIRE_RESISTANCE.value() -> "S";
            case StatusEffect s when s == StatusEffects.WATER_BREATHING.value() -> "T";
            case StatusEffect s when s == StatusEffects.INVISIBILITY.value() -> "U";
            case StatusEffect s when s == StatusEffects.BLINDNESS.value() -> "V";
            case StatusEffect s when s == StatusEffects.NIGHT_VISION.value() -> "W";
            case StatusEffect s when s == StatusEffects.HUNGER.value() -> "X";
            case StatusEffect s when s == StatusEffects.WEAKNESS.value() -> "Y";
            case StatusEffect s when s == StatusEffects.POISON.value() -> "Z";
            case StatusEffect s when s == StatusEffects.WITHER.value() -> "a";
            case StatusEffect s when s == StatusEffects.HEALTH_BOOST.value() -> "b";
            case StatusEffect s when s == StatusEffects.ABSORPTION.value() -> "c";
            case StatusEffect s when s == StatusEffects.SATURATION.value() -> "d";
            case StatusEffect s when s == StatusEffects.LEVITATION.value() -> "O";
            case StatusEffect s when s == StatusEffects.SLOW_FALLING.value() -> "O";
            default -> "C";
        };
    }

    private record Potion(StatusEffectInstance effect, Animation anim) {}
}
