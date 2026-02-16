package rich.modules.impl.misc;

import rich.modules.module.ModuleStructure;
import rich.modules.module.category.ModuleCategory;
import rich.util.Instance;
import rich.util.discord.DiscordRPCManager;

/**
 * Enfurix Client Discord Rich Presence
 * Показывает статус с кнопками соцсетей
 */
public class EnfurixRPC extends ModuleStructure {

    public static EnfurixRPC getInstance() {
        return Instance.get(EnfurixRPC.class);
    }

    private DiscordRPCManager rpcManager;

    public EnfurixRPC() {
        super("EnfurixRPC", "Discord status with Telegram/Discord buttons", ModuleCategory.MISC);
    }

    @Override
    public void activate() {
        if (rpcManager == null) {
            rpcManager = new DiscordRPCManager();
        }
        rpcManager.init();
    }

    @Override
    public void deactivate() {
        if (rpcManager != null) {
            rpcManager.shutdown();
        }
    }
}
