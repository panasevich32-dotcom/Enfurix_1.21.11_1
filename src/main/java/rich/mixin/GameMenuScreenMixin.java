package rich.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameMenuScreen.class)
public class GameMenuScreenMixin {

    @Unique
    private static final String DISCONNECT_TEXT = "Отключиться";
    @Unique
    private static final String HUB_TEXT = "/hub";

    @Inject(method = "init", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        GameMenuScreen screen = (GameMenuScreen) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();

        ButtonWidget disconnectButton = null;
        int disconnectButtonY = 0;

        // Find the disconnect button
        for (Drawable drawable : ((IScreen) screen).getDrawables()) {
            if (drawable instanceof ButtonWidget button) {
                String buttonMessage = button.getMessage().getString();
                if (buttonMessage.equals(DISCONNECT_TEXT) || buttonMessage.contains(DISCONNECT_TEXT)) {
                    disconnectButton = button;
                    disconnectButtonY = button.getY();
                    break;
                }
            }
        }

        if (disconnectButton != null) {
            // Remove the old disconnect button from all lists
            ((IScreen) screen).getDrawables().remove(disconnectButton);
            ((IScreen) screen).getSelectables().remove(disconnectButton);
            ((IScreen) screen).getChildren().remove(disconnectButton);

            int buttonX = disconnectButton.getX();
            int buttonWidth = disconnectButton.getWidth();
            int buttonHeight = disconnectButton.getHeight();

            // Create new /hub button at the same position
            ButtonWidget hubButton = ButtonWidget.builder(Text.literal(HUB_TEXT), (btn) -> {
                if (client.player != null) {
                    client.player.networkHandler.sendChatCommand("hub");
                }
                client.setScreen(null);
            }).dimensions(buttonX, disconnectButtonY, buttonWidth, buttonHeight).build();

            // Create new disconnect button below
//            @/D:/XboxGames/CALL/Rich-Modern/Rich-Modern/src/main/java/rich/mixin/GameMenuScreenMixin.java:63-66
            ButtonWidget newDisconnectButton = ButtonWidget.builder(Text.literal(DISCONNECT_TEXT), (btn) -> {
                client.disconnect(Text.literal("Disconnected by user"));
                client.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
            }).dimensions(buttonX, disconnectButtonY + buttonHeight + 4, buttonWidth, buttonHeight).build();
            // Add buttons using IScreen interface
            IScreen si = (IScreen) screen;
            si.getDrawables().add(hubButton);
            si.getSelectables().add(hubButton);
            si.getChildren().add(hubButton);

            si.getDrawables().add(newDisconnectButton);
            si.getSelectables().add(newDisconnectButton);
            si.getChildren().add(newDisconnectButton);
        }
    }
}
