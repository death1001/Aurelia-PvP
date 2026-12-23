package pvp.captainamerica.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.captainamerica.CaptainAmericaMod;

/** 服务端 NBT 冷却：身体技 V/B/R 与盾牌技 Z/X/C 全部由服务端裁定，客户端无法篡改。 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID)
public final class SkillCooldowns {
    public static final int RUSH_TICKS = 7 * 20;       // V 奔袭擒抱
    public static final int PARRY_TICKS = 9 * 20;      // B 格斗卸力
    public static final int RALLY_TICKS = 40 * 20;     // R 集结号令
    public static final int THROW_TICKS = 30 * 20;     // Z 回旋飞盾
    public static final int WALL_TICKS = 14 * 20;      // X 壁垒护盾
    public static final int BOUNCE_TICKS = 18 * 20;    // C 振金弹跳

    private static final String PREFIX = "captainamerica_cd_";
    private static final String[] ACTIONS = {"rush", "parry", "rally", "throw", "wall", "bounce"};

    private SkillCooldowns() {}

    public static int ticksFor(String action) {
        return switch (action) {
            case "rush" -> RUSH_TICKS;
            case "parry" -> PARRY_TICKS;
            case "rally" -> RALLY_TICKS;
            case "throw" -> THROW_TICKS;
            case "wall" -> WALL_TICKS;
            case "bounce" -> BOUNCE_TICKS;
            default -> 0;
        };
    }

    public static long remaining(ServerPlayer p, String action, long now) {
        return Math.max(0L, p.getPersistentData().getLong(PREFIX + action) - now);
    }

    public static void use(ServerPlayer p, String action, long now) {
        int cd = ticksFor(action);
        if (cd > 0) p.getPersistentData().putLong(PREFIX + action, now + cd);
    }

    /** 未受击返还一半冷却（格斗卸力）。 */
    public static void refundHalf(ServerPlayer p, String action, long now) {
        String key = PREFIX + action;
        long until = p.getPersistentData().getLong(key);
        long half = ticksFor(action) / 2;
        p.getPersistentData().putLong(key, Math.min(until, now + half));
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone evt) {
        if (!evt.isWasDeath()) return;
        var from = evt.getOriginal().getPersistentData();
        var to = evt.getEntity().getPersistentData();
        for (String a : ACTIONS) {
            String key = PREFIX + a;
            if (from.contains(key)) to.putLong(key, from.getLong(key));
        }
    }
}
