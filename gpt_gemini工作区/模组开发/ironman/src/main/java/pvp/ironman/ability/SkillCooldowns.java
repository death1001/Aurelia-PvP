package pvp.ironman.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.ironman.IronManMod;

/** 钢铁侠变身冷却（单位 tick，20 tick = 1 秒）；冷却写入玩家 NBT，重连不可刷新。 */
@Mod.EventBusSubscriber(modid = IronManMod.MODID)
public final class SkillCooldowns {
    public static final int PALM_TICKS = 3 * 20;        // 空手右键蓝色激光：3 秒
    public static final int FULLPOWER_TICKS = 10 * 20;  // V 火力全开：10 秒
    public static final int SPIN_TICKS = 15 * 20;       // B 旋转激光：15 秒
    public static final int MISSILE_TICKS = 30 * 20;    // R 导弹齐射：30 秒
    public static final int FLIGHT_TICKS = 5 * 20;      // 双击跳跃喷气飞行：5 秒

    private static final String PREFIX = "ironman_cd_";

    private SkillCooldowns() {}

    public static int ticksFor(String action) {
        return switch (action) {
            case "palm" -> PALM_TICKS;
            case "fullpower" -> FULLPOWER_TICKS;
            case "spin" -> SPIN_TICKS;
            case "missile" -> MISSILE_TICKS;
            default -> 0;
        };
    }

    /** 返回剩余冷却 tick；0 表示可用。 */
    public static long remaining(ServerPlayer p, String action, long now) {
        return Math.max(0L, p.getPersistentData().getLong(PREFIX + action) - now);
    }

    public static void use(ServerPlayer p, String action, long now) {
        int cd = ticksFor(action);
        if (cd > 0) p.getPersistentData().putLong(PREFIX + action, now + cd);
    }

    /** 死亡重生时复制冷却，避免通过自杀刷新技能 CD。 */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone evt) {
        if (!evt.isWasDeath()) return;
        var from = evt.getOriginal().getPersistentData();
        var to = evt.getEntity().getPersistentData();
        for (String action : new String[]{"palm", "fullpower", "spin", "missile"}) {
            String key = PREFIX + action;
            if (from.contains(key)) to.putLong(key, from.getLong(key));
        }
    }
}
