package pvp.captainamerica.entity.goal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import pvp.captainamerica.entity.CaptainAmericaEntity;

import java.util.List;

/**
 * 搞笑 NPC 行为：闲着没事时随机播放滑稽动作（拍肚子/跳舞/生气/挠头/发飞牌手势）。
 * 只对 NPC 生效（玩家控制的影子实体不自动抽风）。
 */
public class FunnyEmoteGoal extends Goal {
    private final CaptainAmericaEntity mob;
    private final String[] emotes = {"taunt", "taunt", "victory", "angry", "confused"};
    private int cooldown;

    public FunnyEmoteGoal(CaptainAmericaEntity mob) {
        this.mob = mob;
        this.cooldown = 100 + mob.getRandom().nextInt(200);
    }

    @Override
    public boolean canUse() {
        if (mob.isPlayerControlled() || mob.getTarget() != null) return false;
        return --cooldown <= 0;
    }

    @Override
    public void start() {
        // 附近有玩家时更爱表演：优先朝玩家表演
        List<net.minecraft.world.entity.player.Player> nearby = mob.level().getEntitiesOfClass(
                net.minecraft.world.entity.player.Player.class,
                mob.getBoundingBox().inflate(10.0));
        if (!nearby.isEmpty()) {
            mob.getLookControl().setLookAt(nearby.get(0), 10.0F, 10.0F);
        }
        String e = emotes[mob.getRandom().nextInt(emotes.length)];
        mob.emote(e);
        this.cooldown = 200 + mob.getRandom().nextInt(300);
    }

    @Override
    public boolean isInterruptable() {
        return true; // 发现敌人可立刻中断
    }
}
