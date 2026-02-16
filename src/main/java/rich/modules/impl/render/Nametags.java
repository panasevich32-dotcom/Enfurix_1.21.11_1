package rich.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import rich.events.api.EventHandler;
import rich.events.impl.DrawEvent;
import rich.events.impl.TickEvent;
import rich.modules.module.ModuleStructure;
import rich.modules.module.category.ModuleCategory;
import rich.modules.module.setting.implement.BooleanSetting;
import rich.modules.module.setting.implement.ColorSetting;
import rich.modules.module.setting.implement.SliderSettings;
import rich.util.Instance;
import rich.util.math.Projection;
import rich.util.render.Render2D;
import rich.util.render.font.Fonts;
import rich.util.render.item.ItemRender;
import rich.util.repository.friend.FriendUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.awt.Color;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Nametags extends ModuleStructure {

    public static Nametags getInstance() {
        return Instance.get(Nametags.class);
    }

    List<Entity> entityList = new ArrayList<>();

    public BooleanSetting players = new BooleanSetting("Players", "Отображать неймтеги игроков").setValue(true);
    public BooleanSetting items = new BooleanSetting("Items", "Отображать неймтеги предметов").setValue(true);
    public BooleanSetting armor = new BooleanSetting("Armor", "Отображать броню игроков").setValue(true);
    public BooleanSetting health = new BooleanSetting("Health", "Отображать здоровье").setValue(true);
    public BooleanSetting background = new BooleanSetting("Background", "Фон под неймтегом").setValue(true);
    public BooleanSetting friends = new BooleanSetting("Friends", "Подсвечивать друзей").setValue(true);
    public BooleanSetting itemBackground = new BooleanSetting("Item Background", "Фон под предметами").setValue(true);
    public BooleanSetting shulkerPreview = new BooleanSetting("Shulker Preview", "Превью шалкеров").setValue(true);
    
    public SliderSettings scale = new SliderSettings("Scale", "Масштаб неймтегов")
            .setValue(1.0F).range(0.5F, 2.0F);
    
    public ColorSetting friendColor = new ColorSetting("Friend Color", "Цвет для друзей")
            .value(0xFF00FF00);
    
    public ColorSetting enemyColor = new ColorSetting("Enemy Color", "Цвет для врагов")
            .value(0xFFFF0000);

    private static final int BACKGROUND_COLOR = 0x80000000;
    private static final int WHITE_COLOR = 0xFFFFFFFF;
    private static final int GRAY_COLOR = 0xFFAAAAAA;

    public Nametags() {
        super("Nametags", "Отображение неймтегов над сущностями", ModuleCategory.RENDER);
        settings(players, items, armor, health, background, friends, itemBackground, shulkerPreview, scale, friendColor, enemyColor);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        entityList.clear();
        if (mc.world == null) return;
        
        mc.world.getEntities().forEach(entity -> {
            if (entity == mc.player) return;
            
            if (players.isValue() && entity instanceof PlayerEntity) {
                if (friends.isValue() && FriendUtils.isFriend((PlayerEntity) entity)) {
                    entityList.add(entity);
                } else {
                    entityList.add(entity);
                }
            } else if (items.isValue() && entity instanceof ItemEntity) {
                entityList.add(entity);
            }
        });
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        DrawContext context = e.getDrawContext();
        float tickDelta = e.getPartialTicks();
        float baseScale = scale.getValue();

        List<Entity> sortedEntities = entityList.stream()
                .sorted(Comparator.comparingDouble(entity -> -mc.player.getCameraPosVec(tickDelta).distanceTo(entity.getLerpedPos(tickDelta))))
                .toList();

        for (Entity entity : sortedEntities) {
            if (entity instanceof PlayerEntity player) {
                renderPlayerNametag(context, player, tickDelta, baseScale);
            } else if (entity instanceof ItemEntity item) {
                renderItemNametag(context, item, tickDelta, baseScale);
            }
        }
    }

    private void renderPlayerNametag(DrawContext context, PlayerEntity player, float tickDelta, float baseScale) {
        double interpX = MathHelper.lerp(tickDelta, player.lastX, player.getX());
        double interpY = MathHelper.lerp(tickDelta, player.lastY, player.getY());
        double interpZ = MathHelper.lerp(tickDelta, player.lastZ, player.getZ());
        
        Vec3d pos = new Vec3d(interpX, interpY + player.getBoundingBox().getLengthY() + 0.5, interpZ);
        Vec3d screen = Projection.worldSpaceToScreenSpace(pos);
        if (screen.z <= 0) return;
        
        float screenX = (float) screen.x;
        float screenY = (float) screen.y;

        float distance = (float) mc.player.getCameraPosVec(tickDelta).distanceTo(pos);
        float dynamicScale = MathHelper.clamp(1.0f - distance / 20.0f, 0.5f, 1.0f) * baseScale;

        String name = player.getDisplayName().getString();
        String healthText = health.isValue() ? " [" + (int)(player.getHealth() + player.getAbsorptionAmount()) + "]" : "";
        String fullText = name + healthText;

        boolean isFriend = friends.isValue() && FriendUtils.isFriend(player);
        int textColor = isFriend ? friendColor.getColorNoAlpha() : WHITE_COLOR;

        float textWidth = Fonts.TEST.getWidth(fullText, 5.5f * dynamicScale);
        float textHeight = Fonts.TEST.getHeight(5.5f * dynamicScale);
        
        float x = screenX - textWidth / 2;
        float y = screenY - textHeight - 2;

        if (background.isValue()) {
            int bgColor = isFriend ? (friendColor.getColorNoAlpha() & 0x00FFFFFF) | 0x80000000 : BACKGROUND_COLOR;
            Render2D.rect(x - 4, y - 1, textWidth + 8, textHeight + 2, bgColor, 2f);
        }

        Fonts.TEST.draw(fullText, x, y, 5.5f * dynamicScale, textColor);

        if (armor.isValue()) {
            renderArmor(context, player, screenX, screenY, dynamicScale);
        }
    }

    private void renderArmor(DrawContext context, PlayerEntity player, float screenX, float screenY, float scale) {
        List<ItemStack> armorItems = new ArrayList<>();
        
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                ItemStack stack = player.getEquippedStack(slot);
                if (!stack.isEmpty()) {
                    armorItems.add(stack);
                }
            }
        }
        
        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();
        if (!mainHand.isEmpty()) armorItems.add(mainHand);
        if (!offHand.isEmpty()) armorItems.add(offHand);

        if (armorItems.isEmpty()) return;

        float itemSize = 16 * scale;
        float totalWidth = armorItems.size() * (itemSize + 2) - 2;
        float startX = screenX - totalWidth / 2;
        float y = screenY - itemSize - 4;

        for (int i = 0; i < armorItems.size(); i++) {
            ItemStack stack = armorItems.get(i);
            float x = startX + i * (itemSize + 2);
            ItemRender.drawItemWithContext(context, stack, x, y, scale, 1.0F);
        }
    }

    private void renderItemNametag(DrawContext context, ItemEntity item, float tickDelta, float baseScale) {
        ItemStack stack = item.getStack();
        ContainerComponent container = stack.get(DataComponentTypes.CONTAINER);
        List<ItemStack> shulkerItems = container != null ? container.stream().toList() : List.of();

        double interpX = MathHelper.lerp(tickDelta, item.lastX, item.getX());
        double interpY = MathHelper.lerp(tickDelta, item.lastY, item.getY());
        double interpZ = MathHelper.lerp(tickDelta, item.lastZ, item.getZ());
        
        Vec3d pos = new Vec3d(interpX, interpY + item.getBoundingBox().getLengthY() + 0.5, interpZ);
        Vec3d screen = Projection.worldSpaceToScreenSpace(pos);
        if (screen.z <= 0) return;
        
        float screenX = (float) screen.x;
        float screenY = (float) screen.y;

        float distance = (float) mc.player.getCameraPosVec(tickDelta).distanceTo(pos);
        float dynamicScale = MathHelper.clamp(1.0f - distance / 20.0f, 0.5f, 1.0f) * baseScale;

        String text = stack.getName().getString();
        if (stack.getCount() > 1) {
            text += " x" + stack.getCount();
        }

        if (!shulkerItems.isEmpty() && shulkerPreview.isValue()) {
            renderShulkerPreview(context, stack, shulkerItems, screenX, screenY, dynamicScale);
        }

        float textWidth = Fonts.TEST.getWidth(text, 5.5f * dynamicScale);
        float textHeight = Fonts.TEST.getHeight(5.5f * dynamicScale);
        
        float x = screenX - textWidth / 2;
        float y = screenY - textHeight - 2;

        if (itemBackground.isValue()) {
            Render2D.rect(x - 4, y - 1, textWidth + 8, textHeight + 2, BACKGROUND_COLOR, 2f);
        }

        Fonts.TEST.draw(text, x, y, 5.5f * dynamicScale, WHITE_COLOR);
    }

    private void renderShulkerPreview(DrawContext context, ItemStack shulkerStack, List<ItemStack> items, float screenX, float screenY, float scale) {
        int columns = Math.min(items.size(), 9);
        int rows = (int) Math.ceil(items.size() / 9.0);
        
        float slotSize = 18 * scale * 0.5f;
        float padding = 2 * scale * 0.5f;
        float boxWidth = columns * slotSize + padding * 2;
        float boxHeight = rows * slotSize + padding * 2;
        
        int color = 0x80000000;
        if (shulkerStack.getItem() instanceof BlockItem blockItem) {
            color = (blockItem.getBlock().getDefaultMapColor().color & 0x00FFFFFF) | 0x80000000;
        }
        
        float x = screenX - boxWidth / 2;
        float y = screenY - boxHeight - 4;
        
        Render2D.rect(x, y, boxWidth, boxHeight, color, 2f);
        
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            int col = i % 9;
            int row = i / 9;
            
            float itemX = x + padding + col * slotSize;
            float itemY = y + padding + row * slotSize;
            
            ItemRender.drawItemWithContext(context, stack, itemX, itemY, scale * 0.5f, 1.0F);
        }
    }
}
