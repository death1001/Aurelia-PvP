package pvp.captainamerica.entity.goal;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.entity.CaptainAmericaEntity;

/**
 * 讨食行为：玩家手持能量棒时，未招募的钢铁侠会被吸引，凑过来用大肚子“顶”玩家。
 * 顶的动作伴随拍肚子动画与轻微推力，作为招募前的互动提示。
 */
public class NudgePlayerGoal extends Goal {
    private final CaptainAmericaEntity mob;
    private Player player;
    private int cooldown;

    public NudgePlayerGoal(CaptainAmericaEntity mob) {
        this.mob = mob;
    }

    private static boolean holdingChocolate(Player p) {
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
            if (s != null && s.getItem() == CaptainAmericaMod.RATION.get()) return true;
        }
        return false;
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) cooldown--;
        if (mob.isPlayerControlled() || mob.isTamed() || cooldown > 0) return false;
        for (Player p : mob.level().getEntitiesOfClass(Player.class,
                mob.getBoundingBox().inflate(10.0))) {
            if (holdingChocolate(p)) {
                this.player = p;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return player != null && player.isAlive() && !mob.isTamed()
                && mob.distanceTo(player) < 12.0 && holdingChocolate(player);
    }

    @Override
    public void stop() {
        this.player = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (player == null) return;
        double dist = mob.distanceTo(player);
        mob.getLookControl().setLookAt(player, 10.0F, mob.getMaxHeadXRot());
        if (dist > 1.9) {
            mob.getNavigation().moveTo(player, 1.0D);
        } else {
            // 顶：轻微推力 + 拍肚子动作，间隔约 1.5 秒
            mob.getNavigation().stop();
            if (cooldown <= 0) {
                Vec3 dir = player.position().subtract(mob.position());
                dir = new Vec3(dir.x, 0, dir.z).normalize();
                if (dir.lengthSqr() > 0.001) {
                    player.setDeltaMovement(player.getDeltaMovement().add(dir.scale(0.28)));
                    player.hurtMarked = true;
                }
                mob.emote("taunt");
                cooldown = 30;
            }
        }
    }
}
