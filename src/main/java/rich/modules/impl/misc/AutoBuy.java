package rich.modules.impl.misc;

import antidaunleak.api.annotation.Native;
import lombok.Getter;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import rich.events.api.EventHandler;
import rich.events.impl.PacketEvent;
import rich.events.impl.TickEvent;
import rich.modules.module.ModuleStructure;
import rich.modules.module.category.ModuleCategory;
import rich.modules.module.setting.implement.*;
import rich.screens.clickgui.impl.autobuy.AutoBuyableItem;
import rich.screens.clickgui.impl.autobuy.AuctionUtils;
import rich.screens.clickgui.impl.autobuy.manager.AutoBuyManager;
import rich.util.modules.autobuy.ServerManager;
import rich.util.network.TelegramUtil;
import rich.util.string.chat.ChatMessage;
import rich.util.timer.TimerUtil;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.texture.NativeImage;
import java.io.File;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonArray;

@Getter
public class AutoBuy extends ModuleStructure {
    private static AutoBuy instance;

    private final SelectSetting serverType = new SelectSetting("Сервера", "Выкл").value("Выкл", "1.16.5", "1.21.4");
    private final SliderSettings updateDelay = new SliderSettings("Задержка обновления", "").range(100, 1000).setValue(500);
    private final BooleanSetting notifications = new BooleanSetting("Уведомления", "").setValue(true);

    private final BooleanSetting telegramNotify = new BooleanSetting("Telegram Увед.", "").setValue(false);
    private final TextSetting telegramToken = new TextSetting("Bot Token", "").visible(() -> telegramNotify.isValue());
    private final TextSetting telegramChatId = new TextSetting("Chat ID", "").visible(() -> telegramNotify.isValue());

    private final AutoBuyManager autoBuyManager = AutoBuyManager.getInstance();
    private final ServerManager serverManager = new ServerManager();

    private final TimerUtil updateTimer = TimerUtil.create();
    private final TimerUtil serverSwitchTimer = TimerUtil.create();
    private final TimerUtil ahAfterJoinTimer = TimerUtil.create();
    private final TimerUtil spamTimer = TimerUtil.create();
    private final TimerUtil telegramBotTimer = TimerUtil.create();
    private final TimerUtil lastJoinAttemptTimer = TimerUtil.create();
    private long lastUpdateId = 0;
    private boolean isWaitingForBalance = false;

    private boolean notifiedEnter = false;
    private boolean isWaitingForAh = false;
    private final Set<String> boughtItems = new HashSet<>();
    private final List<PendingPurchase> pendingPurchases = new ArrayList<>();

    private static class PendingPurchase {
        ItemStack itemStack;
        String displayName;
        int price;
        long clickTimestamp;
        long firstDetectedTimestamp = -1;
        int initialCount;

        public PendingPurchase(ItemStack itemStack, String displayName, int price, int initialCount) {
            this.itemStack = itemStack.copy();
            this.displayName = displayName;
            this.price = price;
            this.initialCount = initialCount;
            this.clickTimestamp = System.currentTimeMillis();
        }
    }

    public AutoBuy() {
        super("Auto Buy", "Автоматическая покупка на аукционе", ModuleCategory.MISC);
        instance = this;

        settings(serverType, updateDelay, notifications, telegramNotify, telegramToken, telegramChatId);
    }

    public static AutoBuy getInstance() {
        return instance;
    }

    @Override
    @Native(type = Native.Type.VMProtectBeginMutation)
    public void activate() {
        super.activate();
        autoBuyManager.setEnabled(true);
        reset();
        mc.options.pauseOnLostFocus = false;
        msg("§aМодуль включён");
    }

    @Override
    @Native(type = Native.Type.VMProtectBeginMutation)
    public void deactivate() {
        super.deactivate();
        autoBuyManager.setEnabled(false);
        reset();
        msg("§cМодуль выключен");
    }

    private void reset() {
        notifiedEnter = false;
        boughtItems.clear();
        pendingPurchases.clear();
        updateTimer.resetCounter();
        serverSwitchTimer.resetCounter();
        serverManager.reset();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof GameMessageS2CPacket packet) {
            String text = packet.content().getString();

            // Проверка на покупку другим игроком
            if (text.contains("Этот товар уже купили") || text.contains("товар уже куплен")) {
                if (!pendingPurchases.isEmpty()) {
                    PendingPurchase last = pendingPurchases.remove(pendingPurchases.size() - 1);
                    msg("§c✘ Не куплено: §f" + last.displayName + " §7(уже купили)");
                }
            }

            // Проверка на заполненность сервера при переходе
            if (text.contains("Сервер заполнен") || text.contains("был кикнуты") || text.contains("кикнут")) {
                if (text.contains("Anarchy") || text.contains("Анархия")) {
                    // Если сообщение пришло в течение 5 секунд после попытки захода
                    if (!lastJoinAttemptTimer.hasTimeElapsed(5000)) {
                        msg("§c⚠ Ошибка захода (сервер полон), перехожу дальше...");
                        switchToNextServer();
                    }
                }
            }

            // Перехват баланса для Telegram бота
            if (isWaitingForBalance && (text.contains("Ваш баланс") || text.contains("Баланс"))) {
                TelegramUtil.sendMessage(telegramToken.getText(), telegramChatId.getText(), text);
                isWaitingForBalance = false;
            }
        }
    }

    @EventHandler
    @Native(type = Native.Type.VMProtectBeginMutation)
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!isState()) return;

        handleTelegramBot();

        if (!autoBuyManager.isEnabled()) return;

        handleServerSwitching();
        checkPendingPurchases();

        if (isWaitingForAh && ahAfterJoinTimer.hasTimeElapsed(15000)) {
            mc.player.networkHandler.sendChatCommand("ah");
            isWaitingForAh = false;
        }

        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            notifiedEnter = false;
            return;
        }

        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        int slots = screen.getScreenHandler().slots.size();

        if (title.contains("подтверждение") || title.contains("подозрительная цена") || (slots == 27 && title.contains("покупка"))) {
            confirmSuspiciousPrice(screen);
            return;
        }

        if (!title.contains("аукцион") && !title.contains("поиск")) {
            notifiedEnter = false;
            return;
        }

        if (!notifiedEnter) {
            msg("§a✓ В аукционе");
            notifiedEnter = true;
        }

        if (updateTimer.hasTimeElapsed((long) updateDelay.getValue())) {
            updateAuction(screen);
            updateTimer.reset();
        }

        scanAndBuy(screen);
    }

    private void handleServerSwitching() {
        String type = serverType.getSelected();
        if (type.equals("Выкл")) return;

        // Логика спама командами на координатах 0 70 0 (Спавн/Хаб)
        if (mc.player.getX() >= -1 && mc.player.getX() <= 1 &&
                mc.player.getY() >= 69 && mc.player.getY() <= 71 &&
                mc.player.getZ() >= -1 && mc.player.getZ() <= 1) {

            if (spamTimer.hasTimeElapsed(500)) { // Спамим раз в 500мс
                switchToRandomServer();
                spamTimer.reset();
            }
            return;
        }

        serverManager.updateHubStatus(mc.world);

        if (serverManager.shouldJoinAnarchy(type)) {
            serverManager.joinAnarchyFromHub(mc.player, type);
            serverSwitchTimer.reset();
            isWaitingForAh = true;
            ahAfterJoinTimer.reset();
            return;
        }

        if (!serverManager.isInHub() && serverSwitchTimer.hasTimeElapsed(75000L)) {
            switchToNextServer();
            serverSwitchTimer.reset();
        }
    }

    private void switchToNextServer() {
        String type = serverType.getSelected();
        List<String> servers = getServersForType(type);
        if (servers == null || servers.isEmpty()) return;

        int currentAnarchy = getCurrentAnarchyNumber();
        int nextIndex = 0;

        if (currentAnarchy != -1) {
            String currentCmd = "/an" + currentAnarchy;
            int currentIdx = servers.indexOf(currentCmd);
            if (currentIdx != -1) {
                nextIndex = (currentIdx + 1) % servers.size();
            }
        }

        String nextServerPrefix = servers.get(nextIndex);
        mc.player.networkHandler.sendChatCommand(nextServerPrefix.substring(1));
        msg("§eПерехожу на " + nextServerPrefix);

        lastJoinAttemptTimer.reset();
        isWaitingForAh = true;
        ahAfterJoinTimer.reset();
    }

    private void switchToRandomServer() {
        String type = serverType.getSelected();
        List<String> servers = getServersForType(type);
        if (servers == null || servers.isEmpty()) return;

        int currentAnarchy = getCurrentAnarchyNumber();
        List<String> filteredServers = new ArrayList<>(servers);
        if (currentAnarchy != -1) {
            filteredServers.remove("/an" + currentAnarchy);
        }

        if (filteredServers.isEmpty()) return;

        String randomServer = filteredServers.get(new Random().nextInt(filteredServers.size()));
        mc.player.networkHandler.sendChatCommand(randomServer.substring(1));
        lastJoinAttemptTimer.reset();
    }

    private int getCurrentAnarchyNumber() {
        var scoreboard = mc.world.getScoreboard();
        var objective = scoreboard.getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
        if (objective != null) {
            String displayName = objective.getDisplayName().getString();
            if (displayName.contains("Анархия-")) {
                String[] parts = displayName.split("-");
                if (parts.length > 1) {
                    try {
                        return Integer.parseInt(parts[1].trim());
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return -1;
    }

    private List<String> getServersForType(String type) {
        List<String> servers = new ArrayList<>();
        if (type.equals("1.16.5")) {
            servers.addAll(List.of("/an102", "/an103", "/an104", "/an105", "/an106", "/an107"));
            for (int i = 203; i <= 221; i++) servers.add("/an" + i);
            for (int i = 302; i <= 313; i++) servers.add("/an" + i);
            servers.addAll(List.of("/an502", "/an503", "/an504", "/an505", "/an506", "/an507", "/an602"));
        } else if (type.equals("1.21.4")) {
            // Убрали /an11 и /an21 по просьбе пользователя
            for (int i = 11; i <= 19; i++) servers.add("/an" + i);
            for (int i = 21; i <= 29; i++) servers.add("/an" + i);
            for (int i = 31; i <= 39; i++) servers.add("/an" + i);
            for (int i = 51; i <= 58; i++) servers.add("/an" + i);
            for (int i = 91; i <= 92; i++) servers.add("/an" + i);
        }
        return servers;
    }

    @Native(type = Native.Type.VMProtectBeginMutation)
    private void confirmSuspiciousPrice(GenericContainerScreen screen) {
        int syncId = screen.getScreenHandler().syncId;
        // Lime glass panels are on the left. Slot 10 is usually the center of the first 3x3 block or similar.
        // User asked to press "lime glass panel".
        mc.interactionManager.clickSlot(syncId, 10, 0, SlotActionType.PICKUP, mc.player);
        msg("§a✓ Пытаюсь подтвердить покупку...");
    }

    private void updateAuction(GenericContainerScreen screen) {
        int syncId = screen.getScreenHandler().syncId;
        mc.interactionManager.clickSlot(syncId, 49, 0, SlotActionType.QUICK_MOVE, mc.player);
    }

    private String generateLoreHash(ItemStack stack) {
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return "nolore";
        }
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Text line : lore.lines()) {
            if (count >= 3) break;
            String text = line.getString();
            if (!text.contains("$") && !text.contains("Прoдaвeц") && !text.contains("Истeкaeт") && !text.contains("Нажмите")) {
                sb.append(text.hashCode());
                count++;
            }
        }
        return sb.toString();
    }

    @Native(type = Native.Type.VMProtectBeginUltra)
    private void scanAndBuy(GenericContainerScreen screen) {
        List<AutoBuyableItem> items = autoBuyManager.getEnabledItems();
        if (items.isEmpty()) return;

        int syncId = screen.getScreenHandler().syncId;
        int slotsSize = Math.min(45, screen.getScreenHandler().slots.size());

        for (int i = 0; i < slotsSize; i++) {
            Slot slot = screen.getScreenHandler().slots.get(i);
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;

            int price = AuctionUtils.getPrice(stack);
            if (price <= 0) continue;

            if (AuctionUtils.isArmorItem(stack) && AuctionUtils.hasThornsEnchantment(stack)) continue;

            String itemId = Registries.ITEM.getId(stack.getItem()).toString();
            String loreHash = generateLoreHash(stack);
            String key = itemId + "|" + price + "|" + stack.getCount() + "|" + loreHash;

            if (boughtItems.contains(key)) continue;

            for (AutoBuyableItem item : items) {
                int maxPrice = item.getSettings().getBuyBelow();
                if (price > maxPrice) continue;

                if (item.getSettings().isCanHaveQuantity()) {
                    if (stack.getCount() < item.getSettings().getMinQuantity()) continue;
                }

                if (AuctionUtils.compareItem(stack, item.createItemStack())) {
                    ItemStack template = item.createItemStack();
                    int currentCount = getItemCount(template);

                    mc.interactionManager.clickSlot(syncId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
                    boughtItems.add(key);

                    pendingPurchases.add(new PendingPurchase(template, item.getDisplayName(), price, currentCount));
                    break;
                }
            }
        }
    }

    private void handleTelegramBot() {
        if (!telegramNotify.isValue() || !telegramBotTimer.hasTimeElapsed(2000)) return;
        telegramBotTimer.reset();

        String token = telegramToken.getText();
        String chatId = telegramChatId.getText();
        if (token == null || token.isEmpty() || chatId == null || chatId.isEmpty()) return;

        TelegramUtil.getUpdates(token, lastUpdateId).thenAccept(body -> {
            try {
                JsonObject json = JsonParser.parseString(body).getAsJsonObject();
                if (!json.has("result")) return;
                JsonArray updates = json.getAsJsonArray("result");

                for (int i = 0; i < updates.size(); i++) {
                    JsonObject update = updates.get(i).getAsJsonObject();
                    lastUpdateId = update.get("update_id").getAsLong();

                    if (!update.has("message")) continue;
                    JsonObject message = update.getAsJsonObject("message");
                    if (!message.has("text")) continue;

                    String text = message.get("text").getAsString().toLowerCase();
                    if (text.equals("!хелп")) {
                        String help = "Команды бота:\n" +
                                "!хелп - Список всех команд\n" +
                                "!скрин - Сделать скриншот игры\n" +
                                "!баланс - Проверить игровой баланс";
                        TelegramUtil.sendMessage(token, chatId, help);
                    } else if (text.equals("!скрин")) {
                        mc.execute(() -> {
                            ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), (image) -> {
                                File file = new File(mc.runDirectory, "screenshots/bot_temp.png");
                                try {
                                    if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
                                    image.writeTo(file);
                                    TelegramUtil.sendPhoto(token, chatId, file);
                                } catch (Exception ignored) {
                                } finally {
                                    image.close();
                                }
                            });
                        });
                    } else if (text.equals("!баланс")) {
                        isWaitingForBalance = true;
                        if (mc.player != null) {
                            mc.player.networkHandler.sendChatCommand("money");
                        }
                    }
                }
            } catch (Exception ignored) {}
        });
    }

    private void msg(String text) {
        if (notifications.isValue()) {
            ChatMessage.autobuymessage(text);
        }
    }

    private int getItemCount(ItemStack target) {
        if (mc.player == null) return 0;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && AuctionUtils.compareItem(stack, target)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private void checkPendingPurchases() {
        if (pendingPurchases.isEmpty()) return;

        long now = System.currentTimeMillis();
        Iterator<PendingPurchase> iterator = pendingPurchases.iterator();

        while (iterator.hasNext()) {
            PendingPurchase pending = iterator.next();
            int currentCount = getItemCount(pending.itemStack);
            boolean itemPresent = currentCount > pending.initialCount;

            if (pending.firstDetectedTimestamp == -1) {
                // Ждем появления предмета в инвентаре (увеличим таймаут до 5 секунд)
                if (itemPresent) {
                    pending.firstDetectedTimestamp = now;
                } else if (now - pending.clickTimestamp > 5000) {
                    msg("§c✘ Не куплено: §f" + pending.displayName + " §7(какая-то хуйня)");
                    iterator.remove();
                }
            } else {
                // Предмет появился, уменьшим время подтверждения до 150мс 14324
                if (now - pending.firstDetectedTimestamp >= 150) {
                    if (itemPresent) {
                        String buyMsg = "§a⚡ КУПИЛ: §f" + pending.displayName + " §aза " + pending.price + "$";
                        msg(buyMsg);

                        if (telegramNotify.isValue()) {
                            String botToken = telegramToken.getText() != null ? telegramToken.getText().trim() : "";
                            String chatId = telegramChatId.getText() != null ? telegramChatId.getText().trim() : "";

                            if (!botToken.isEmpty() && !chatId.isEmpty()) {
                                TelegramUtil.sendMessage(botToken, chatId, "Купил: " + pending.displayName + " за " + pending.price + "$");
                            }
                        }
                    } else {
                        msg("§c✘ Не куплено: §f" + pending.displayName + "");
                    }
                    iterator.remove();
                }
            }
        }
    }

    @Native(type = Native.Type.VMProtectBeginMutation)
    public boolean isFullyEnabled() {
        return isState() && autoBuyManager.isEnabled();
    }
}
