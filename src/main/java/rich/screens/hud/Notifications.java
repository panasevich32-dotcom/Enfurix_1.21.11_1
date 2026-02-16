package rich.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class Notifications extends AbstractHudElement {

    private static Notifications instance;

    public static Notifications getInstance() {
        return instance;
    }

    private final List<Notification> list = new ArrayList<>();
    private final List<Stack> stacks = new ArrayList<>();

    // Glass settings from old base
    private int glassOpacity = 180;
    private int glassStrength = 30;
    private float blurQuality = 12f;

    public Notifications() {
        super("Notifications", 0, 50, 100, 15, true);
        instance = this;
    }

    @Override
    public boolean visible() {
        return !list.isEmpty();
    }

    @Override
    public void tick() {
        list.forEach(notif -> {
            if (System.currentTimeMillis() > notif.removeTime ||
                    (notif.text.getString().contains("Пример Уведомления") && !isChat(mc.currentScreen)))
                notif.anim.setDirection(Direction.BACKWARDS);
        });
        list.removeIf(notif -> notif.anim.isFinished(Direction.BACKWARDS));

        while (!stacks.isEmpty()) {
            addTextIfNotEmpty(TypePickUp.INVENTORY, "Подняты предметы: ");
            addTextIfNotEmpty(TypePickUp.SHULKER_INVENTORY, "Сложены предметы в шалкер: ");
            addTextIfNotEmpty(TypePickUp.SHULKER, "Поднят шалкер с: ");
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (mc.player == null || mc.world == null) return;

        if (!e.isSend()) switch (e.getPacket()) {
            case ItemPickupAnimationS2CPacket item -> {
                if (item.getCollectorEntityId() == mc.player.getId() &&
                        mc.world.getEntityById(item.getEntityId()) instanceof ItemEntity entity) {
                    ItemStack itemStack = entity.getStack();
                    ContainerComponent component = itemStack.get(DataComponentTypes.CONTAINER);
                    if (component == null) {
                        Text itemText = itemStack.getName();
                        if (itemText.getContent().toString().equals("empty")) {
                            MutableText text = Text.empty().append(itemText);
                            if (itemStack.getCount() > 1) {
                                text.append(Formatting.RESET + " [" + Formatting.RED + itemStack.getCount() + Formatting.GRAY + "x" + Formatting.RESET + "]");
                            }
                            stacks.add(new Stack(TypePickUp.INVENTORY, text));
                        }
                    } else {
                        component.stream().filter(s -> s.getName().getContent().toString().equals("empty")).forEach(stack -> {
                            MutableText text = Text.empty().append(stack.getName());
                            if (stack.getCount() > 1) {
                                text.append(Formatting.RESET + " [" + Formatting.RED + stack.getCount() + Formatting.GRAY + "x" + Formatting.RESET + "]");
                            }
                            stacks.add(new Stack(TypePickUp.SHULKER, text));
                        });
                    }
                }
            }
            case ScreenHandlerSlotUpdateS2CPacket slot -> {
                int slotId = slot.getSlot();
                ContainerComponent updatedContainer = slot.getStack().get(DataComponentTypes.CONTAINER);
                if (updatedContainer != null && slotId < mc.player.currentScreenHandler.slots.size() && slot.getSyncId() == 0) {
                    ContainerComponent currentContainer = mc.player.currentScreenHandler.getSlot(slotId).getStack().get(DataComponentTypes.CONTAINER);
                    if (currentContainer != null) {
                        updatedContainer.stream()
                                .filter(stack -> currentContainer.stream().noneMatch(s ->
                                        Objects.equals(s.getComponents(), stack.getComponents()) && s.toString().equals(stack.toString())))
                                .forEach(stack -> {
                                    MutableText text = Text.empty().append(stack.getName());
                                    stacks.add(new Stack(TypePickUp.SHULKER_INVENTORY, text));
                                });
                    }
                }
            }
            default -> {}
        }
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        // Apply global opacity
        alpha = HudOpacity.applyGlobalOpacity(alpha);
        // Apply global blur
        float blurQuality = HudOpacity.getGlobalBlur();
        // Glass colors
        int glassColor = ColorUtil.applyAlpha(new Color(16, 17, 18, 255).getRGB(), glassOpacity * alpha / 255);
        int outlineColor = ColorUtil.applyAlpha(new Color(255, 255, 255, 80).getRGB(), (int)(glassStrength * 2.55f * alpha / 255));

        float offsetY = 0;
        float offsetX = 6f;
        float maxWidth = 100f;

        for (Notification notification : list) {
            maxWidth = Math.max(maxWidth, Fonts.BOLD.getWidth(notification.text.getString(), 6f) + 12);
        }
        setWidth((int) maxWidth);

        float x = getX();
        float y = getY();

        for (Notification notification : list) {
            float anim = notification.anim.getOutput().floatValue();
            float width = maxWidth;
            float startY = y + offsetY;

            int notifAlpha = (int) (alpha * anim);
            if (notifAlpha <= 0) continue;

            int notifGlassColor = ColorUtil.applyAlpha(glassColor, notifAlpha);
            int notifOutlineColor = ColorUtil.applyAlpha(outlineColor, notifAlpha);

            // Blur and glass background
            Render2D.blur(x, startY, width, getHeight(), blurQuality, 3, notifGlassColor);
            Render2D.rect(x, startY, width, getHeight(), notifGlassColor, 3);
            Render2D.outline(x, startY, width, (float) getHeight(), 0.5f, notifOutlineColor, 3f, 3f, 3f, 3f);

            // Text
            Fonts.BOLD.draw(notification.text.getString(), x + offsetX, startY + 6.5f, 6f, ColorUtil.applyAlpha(-1, notifAlpha));

            offsetY += (getHeight() + 3) * anim;
        }
    }

    private void addTextIfNotEmpty(TypePickUp type, String prefix) {
        MutableText text = Text.empty();
        List<Stack> typeStacks = stacks.stream().filter(stack -> stack.type.equals(type)).toList();
        for (int i = 0, size = typeStacks.size(); i < size; i++) {
            Stack stack = typeStacks.get(i);
            if (stack.type != type) continue;
            text.append(stack.text);
            stacks.remove(stack);
            if (text.getString().length() > 150) break;
            if (i + 1 != size) text.append(" ,  ");
        }
        if (!text.equals(Text.empty())) addList(Text.empty().append(prefix).append(text), 8000);
    }

    public void addList(String text, long removeTime) {
        addList(Text.empty().append(text), removeTime, null);
    }

    public void addList(Text text, long removeTime) {
        addList(text, removeTime, null);
    }

    public void addList(String text, long removeTime, SoundEvent sound) {
        addList(Text.empty().append(text), removeTime, sound);
    }

    public void addList(Text text, long removeTime, SoundEvent sound) {
        Animation anim = new Decelerate().setMs(300).setValue(1);
        anim.setDirection(Direction.FORWARDS);
        list.add(new Notification(text, anim, System.currentTimeMillis() + removeTime));
        if (list.size() > 12) list.removeFirst();
        list.sort(Comparator.comparingDouble(notif -> -notif.removeTime));
        // Sound playback could be added here if sound system available
    }

    public record Notification(Text text, Animation anim, long removeTime) {}
    public record Stack(TypePickUp type, MutableText text) {}
    public enum TypePickUp {
        INVENTORY, SHULKER, SHULKER_INVENTORY
    }
}
