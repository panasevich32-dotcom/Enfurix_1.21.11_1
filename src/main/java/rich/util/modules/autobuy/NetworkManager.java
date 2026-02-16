package rich.util.modules.autobuy;

import net.minecraft.client.MinecraftClient;
import rich.util.string.chat.ChatMessage;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class NetworkManager {
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean stopping = new AtomicBoolean(false);
    private final ConcurrentLinkedQueue<BuyRequest> buyQueue = new ConcurrentLinkedQueue<>();


    public void start() {
        stop();
        sleep(300);

        running.set(true);
        stopping.set(false);
        buyQueue.clear();
        msg("§a[АВТОБАЙ] Запущен");
    }

    public void stop() {
        stopping.set(true);
        running.set(false);
        buyQueue.clear();
    }

    public void addBuyRequest(int price, String itemId, String displayName, int count, String loreHash, int maxPrice, int minQuantity) {
        buyQueue.add(new BuyRequest(price, itemId, displayName, count, loreHash, maxPrice, minQuantity));
    }

    public BuyRequest pollBuyRequest() {
        return buyQueue.poll();
    }

    public boolean isRunning() {
        return running.get();
    }

    private void msg(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            mc.execute(() -> ChatMessage.autobuymessage(text));
        }
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}