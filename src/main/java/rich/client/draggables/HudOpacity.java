package rich.client.draggables;

import rich.modules.impl.render.Hud;

public class HudOpacity {

    public static float getGlobalOpacity() {
        Hud hud = Hud.getInstance();
        if (hud != null && hud.isState()) {
            return hud.getGlobalOpacity();
        }
        return 1.0f;
    }

    public static int applyGlobalOpacity(int alpha) {
        float globalOpacity = getGlobalOpacity();
        return (int) (alpha * globalOpacity);
    }

    public static float getGlobalBlur() {
        Hud hud = Hud.getInstance();
        if (hud != null && hud.isState()) {
            return hud.getGlobalBlur();
        }
        return 12f;
    }

    public static float applyGlobalBlur(float localBlur) {
        float globalBlur = getGlobalBlur();
        if (globalBlur <= 0) return 0;
        return globalBlur;
    }
}
