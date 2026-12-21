package pvp.spiderman.client;

import java.util.HashMap;
import java.util.Map;

/** 客户端技能冷却缓存：由服务端 CooldownPacket 同步，用于 HUD 图标倒计时。 */
public final class ClientCooldowns {
    private static final Map<String, Long> EXPIRE_AT = new HashMap<>();

    private ClientCooldowns() {}

    public static void set(String action, int ticks) {
        AbilityHud.flash(action, ticks);
        EXPIRE_AT.put(action, System.currentTimeMillis() + ticks * 50L);
    }

    /** 剩余秒数（向上取整）；0 表示冷却结束。 */
    public static int remainingSeconds(String action) {
        Long at = EXPIRE_AT.get(action);
        if (at == null) return 0;
        long left = at - System.currentTimeMillis();
        if (left <= 0) {
            EXPIRE_AT.remove(action);
            return 0;
        }
        return (int) ((left + 999) / 1000);
    }
}
