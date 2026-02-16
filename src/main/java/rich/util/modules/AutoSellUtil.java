package rich.util.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import rich.util.string.chat.ChatMessage;

public class AutoSellUtil {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    public static void moveToFirstSlot(int slotIndex) {
        if (mc.player == null || mc.interactionManager == null) return;
        
        // В Minecraft слоты инвентаря: 0-8 горячая панель, 9-35 основной инвентарь
        // В SlotActionType.SWAP, параметр button это индекс слота горячей панели (0-8)
        int syncId = mc.player.currentScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, slotIndex, 0, SlotActionType.SWAP, mc.player);
    }

    public static void putBack(int fromSlot, int toSlot) {
        if (mc.player == null || mc.interactionManager == null) return;
        int syncId = mc.player.currentScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, toSlot, fromSlot, SlotActionType.SWAP, mc.player);
    }

    public static boolean isErrorMessage(String text) {
        return text.contains("Ошибка! Такого предмета не существует!");
    }

    public static void sellItem(int price, int count) {
        if (mc.player == null) return;
        mc.player.networkHandler.sendChatCommand("ah sell " + price + " " + count);
    }
}
