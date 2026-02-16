package rich.util.discord;

import club.minnced.discord.rpc.*;
import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import rich.events.api.EventHandler;
import rich.events.api.EventManager;
import rich.events.impl.GameLeftEvent;
import rich.events.impl.TickEvent;
import rich.events.impl.WorldLoadEvent;

/**
 * Discord Rich Presence for Enfurix Client
 * Using club.minnced:discord-rpc
 */
@Getter
public class DiscordRPCManager {

    @Getter
    private static DiscordRPCManager instance;

    private static final String APPLICATION_ID = "1472599435987914924";

    private DiscordRPC lib;
    private DiscordEventHandlers handlers;
    private boolean connected = false;
    private long startTime;
    private boolean inGame = false;

    public DiscordRPCManager() {
        instance = this;
        this.startTime = System.currentTimeMillis() / 1000;
    }

    public void init() {
        try {
            lib = DiscordRPC.INSTANCE;
            handlers = new DiscordEventHandlers();
            
            // Проверяем, запущен ли Discord
            System.out.println("[DiscordRPC] Initializing with App ID: " + APPLICATION_ID);
            
            lib.Discord_Initialize(APPLICATION_ID, handlers, true, null);
            connected = true;
            
            System.out.println("[DiscordRPC] Enfurix Client connected!");

            EventManager.register(this);
            updatePresence();
            
            // Callback thread - чаще для стабильности
            new Thread(() -> {
                while (connected) {
                    lib.Discord_RunCallbacks();
                    try {
                        Thread.sleep(16); // 60 FPS
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }, "DiscordRPC-Callbacks").start();
            
        } catch (Exception e) {
            System.err.println("[DiscordRPC] Failed: " + e.getMessage());
            e.printStackTrace();
            connected = false;
        }
    }

    public void shutdown() {
        if (lib != null && connected) {
            connected = false;
            lib.Discord_Shutdown();
            System.out.println("[DiscordRPC] Disconnected");
        }
        EventManager.unregister(this);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!connected || lib == null) return;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        inGame = true;
        updatePresence();
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        inGame = false;
        updatePresence();
    }

    public void updatePresence() {
        if (!connected || lib == null) return;
        try {
            DiscordRichPresence presence = new DiscordRichPresence();
            presence.startTimestamp = startTime;
            presence.details = "t.me/enfurixclient";
            presence.state = inGame ? "Играет с фуриком :>" : "В главном меню";
            presence.largeImageKey = "logo";
            presence.largeImageText = "Enfurix Client";
            presence.smallImageKey = "minecraft";
            presence.smallImageText = "Minecraft 1.21";
            lib.Discord_UpdatePresence(presence);
        } catch (Exception e) {
            System.err.println("[DiscordRPC] Update failed: " + e.getMessage());
        }
    }
}
