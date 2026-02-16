package rich.modules.impl.misc;

import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import rich.events.api.EventHandler;
import rich.events.impl.PacketEvent;
import rich.events.impl.TickEvent;
import rich.modules.module.ModuleStructure;
import rich.modules.module.category.ModuleCategory;
import rich.modules.module.setting.implement.SliderSettings;
import rich.screens.clickgui.impl.autobuy.AuctionUtils;
import rich.util.modules.AutoSellUtil;
import rich.util.string.chat.ChatMessage;
import rich.util.timer.TimerUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AutoSell extends ModuleStructure {
    private final SliderSettings delay = new SliderSettings("Задержка", "Задержка между действиями (мс)").range(100, 2000).setValue(500);
    
    private final TimerUtil timer = TimerUtil.create();
    private SellState state = SellState.IDLE;
    
    private int currentItemSlot = -1;
    private int originalItemSlot = -1;
    private String currentItemName = "";
    private double lowestPricePerItem = Double.MAX_VALUE;
    private int minPricePerItem = 0;
    private ItemStack sellingStack = ItemStack.EMPTY;
    
    private enum SellState {
        IDLE,
        SELECTING_ITEM,
        MOVING_TO_HOTBAR,
        SEARCHING,
        WAITING_GUI,
        SCANNING,
        SELLING,
        RETURNING_ITEM
    }

    public AutoSell() {
        super("Auto Sell", "Автоматически продает предметы из инвентаря", ModuleCategory.MISC);
        settings(delay);
    }

    @Override
    public void activate() {
        super.activate();
        state = SellState.SELECTING_ITEM;
        currentItemSlot = -1;
        originalItemSlot = -1;
        timer.resetCounter();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        state = SellState.IDLE;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!isState()) return;

        if (!timer.hasTimeElapsed((long) delay.getValue())) return;

        switch (state) {
            case SELECTING_ITEM -> handleSelectingItem();
            case MOVING_TO_HOTBAR -> handleMovingToHotbar();
            case SEARCHING -> handleSearching();
            case WAITING_GUI -> handleWaitingGui();
            case SCANNING -> handleScanning();
            case SELLING -> handleSelling();
            case RETURNING_ITEM -> handleReturningItem();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof GameMessageS2CPacket packet) {
            String text = packet.content().getString();
            if (AutoSellUtil.isErrorMessage(text)) {
                if (state == SellState.WAITING_GUI || state == SellState.SEARCHING) {
                    msg("§cПредмет не распознан сервером, возвращаю...");
                    state = SellState.RETURNING_ITEM;
                    timer.resetCounter();
                }
            }
        }
    }

    private void handleSelectingItem() {
        // Перебор по всем слотам инвентаря и хотбара (0-35)
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                originalItemSlot = i;
                sellingStack = stack.copy();
                currentItemName = stack.getName().getString()
                        .replaceAll("§.", "")
                        .replace("[★]", "")
                        .replace("[⚒]", "")
                        .replace("[❄]", "")
                        .replace("[🍹]", "")
                        .trim();
                
                // Ищем минимальную цену из конфига автобая (считаем что это цена за 1 шт)
                minPricePerItem = 0;
                for (var item : rich.screens.clickgui.impl.autobuy.manager.AutoBuyManager.getInstance().getAllItems()) {
                    if (AuctionUtils.compareItem(stack, item.createItemStack())) {
                        minPricePerItem = item.getSettings().getBuyBelow();
                        break;
                    }
                }
                
                // Сразу переключаем хотбар на 1-й слот
                mc.player.getInventory().setSelectedSlot(0);

                if (i == 0) {
                    // Если предмет уже в 1-м слоте, идем сразу к поиску
                    state = SellState.SEARCHING;
                } else {
                    state = SellState.MOVING_TO_HOTBAR;
                }
                
                timer.resetCounter();
                return;
            }
        }
        
        msg("§aВсе предметы проданы!");
        switchState();
    }

    private void handleMovingToHotbar() {
        // Индекс слота в PlayerScreenHandler: 
        // 9-35: основной инвентарь (совпадает с getInventory)
        // 0-8 (хотбар в getInventory) -> 36-44 в PlayerScreenHandler
        
        int slotInHandler = originalItemSlot;
        if (originalItemSlot < 9) {
            slotInHandler = originalItemSlot + 36;
        }
        
        AutoSellUtil.moveToFirstSlot(slotInHandler);
        currentItemSlot = 0;
        state = SellState.SEARCHING;
        timer.resetCounter();
    }

    private void handleSearching() {
        mc.player.networkHandler.sendChatCommand("ah search " + currentItemName);
        state = SellState.WAITING_GUI;
        timer.resetCounter();
    }

    private void handleWaitingGui() {
        if (mc.currentScreen instanceof GenericContainerScreen screen) {
            String title = screen.getTitle().getString().toLowerCase();
            if (title.contains("аукцион") || title.contains("поиск") || title.contains("search")) {
                state = SellState.SCANNING;
                lowestPricePerItem = Double.MAX_VALUE;
                timer.resetCounter();
            }
        }
        
        // Если слишком долго ждем
        if (timer.hasTimeElapsed(5000)) {
            state = SellState.RETURNING_ITEM;
            timer.resetCounter();
        }
    }

    private void handleScanning() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            state = SellState.RETURNING_ITEM;
            return;
        }

        boolean foundAny = false;
        int slotsToCheck = Math.min(45, screen.getScreenHandler().slots.size());
        for (int i = 0; i < slotsToCheck; i++) {
            Slot slot = screen.getScreenHandler().slots.get(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) {
                // Проверяем, тот ли это предмет
                if (!AuctionUtils.compareItem(stack, sellingStack)) continue;

                int price = AuctionUtils.getPrice(stack);
                if (price > 0) {
                    double pricePerItem = (double) price / Math.max(1, stack.getCount());
                    if (pricePerItem < lowestPricePerItem) {
                        lowestPricePerItem = pricePerItem;
                        foundAny = true;
                    }
                }
            }
        }

        if (foundAny) {
            mc.player.closeHandledScreen();
            state = SellState.SELLING;
        } else {
            msg("§cТовар не найден на аукционе, возвращаю в инвентарь");
            mc.player.closeHandledScreen();
            state = SellState.RETURNING_ITEM;
        }
        timer.resetCounter();
    }

    private void handleSelling() {
        // Выбираем 1 слот хотбара
        mc.player.getInventory().setSelectedSlot(0);
        ItemStack stack = mc.player.getInventory().getStack(0);
        if (stack.isEmpty()) {
            state = SellState.SELECTING_ITEM;
            return;
        }

        int count = stack.getCount();
        
        // Вычисляем цену за весь наш стак на основе минимальной цены на аукционе
        int sellPrice = (int) (lowestPricePerItem * count) - 1;
        
        // Минимально допустимая цена за весь наш стак (на основе GUI)
        int minTotalSellPrice = minPricePerItem * count;
        
        if (sellPrice < minTotalSellPrice) {
            sellPrice = minTotalSellPrice;
        }

        if (sellPrice <= 0) sellPrice = 1;

        AutoSellUtil.sellItem(sellPrice, count);
        msg("§aВыставил §f" + currentItemName + " §7(x" + count + ") §aза §e" + sellPrice + "$");
        
        state = SellState.SELECTING_ITEM;
        timer.resetCounter();
    }

    private void handleReturningItem() {
        if (mc.currentScreen != null) mc.player.closeHandledScreen();
        
        AutoSellUtil.putBack(0, originalItemSlot);
        msg("§7Предмет §f" + currentItemName + " §7возвращен на место");
        
        state = SellState.SELECTING_ITEM;
        timer.resetCounter();
    }

    private void msg(String text) {
        ChatMessage.autobuymessage(text);
    }
}
