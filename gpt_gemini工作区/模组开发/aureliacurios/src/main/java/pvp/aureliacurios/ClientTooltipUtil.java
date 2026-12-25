package pvp.aureliacurios;

import net.minecraft.client.gui.screens.Screen;

/**
 * 仅客户端调用的安全封装，避免专用服务器加载 Screen 类。
 */
public final class ClientTooltipUtil {
    private ClientTooltipUtil() {}

    public static boolean isShiftDown() {
        return Screen.hasShiftDown();
    }
}
