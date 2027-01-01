package pvp.spiderman.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import pvp.spiderman.domain.DomainManager;
import pvp.spiderman.entity.WebProjectile;
import pvp.spiderman.network.CooldownPacket;
import pvp.spiderman.network.ModPackets;

/** 三个技能的服务端执行入口（由客户端按键包触发），带独立冷却。 */
public final class SkillActions {

    private SkillActions() {}

    public static void execute(ServerPlayer p, String action) {
        if (action==null || !WebCombat.active(p)) return;
        int cd = SkillCooldowns.ticksFor(action);
        if (cd == 0) return; // 未知动作直接忽略

        long now = p.level().getGameTime();
        long left = SkillCooldowns.remaining(p, action, now);
        if (left > 0) {
            p.displayClientMessage(Component.literal(
                    "§c技能冷却中：" + ((left + 19) / 20) + " 秒"), true);
            sendCooldown(p, action, (int) left);
            return;
        }

        switch (action) {
            case "slow" -> fireWeb(p, WebProjectile.MODE_SLOW);   // V
            case "pull" -> fireWeb(p, WebProjectile.MODE_PULL);   // B
            case "domain" -> DomainManager.activate(p);           // R
            default -> { }
        }
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, p.blockPosition(), action.equals("domain")
                ? net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE : net.minecraft.sounds.SoundEvents.FISHING_BOBBER_THROW,
                net.minecraft.sounds.SoundSource.PLAYERS, .65f, action.equals("slow") ? 1.6f : .9f);
        SkillCooldowns.use(p, action, now);
        sendCooldown(p, action, cd);
    }

    private static void sendCooldown(ServerPlayer p, String action, int ticks) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new CooldownPacket(action, ticks));
    }

    private static void fireWeb(ServerPlayer p, int mode) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 from=p.getEyePosition();
        if(mode==WebProjectile.MODE_PULL){
            var target=WebCombat.aimMark(p);
            if(target!=null && target.position().distanceToSqr(p.position())>WebCombat.NEAR*WebCombat.NEAR){
                // A marked, visible target is the remote anchor. No teleport, no wall penetration.
                WebCombat.hit(p,target,true,p); return;
            }
        }
        Vec3 velocity = look.scale(WebCombat.REACH/8.0);
        WebProjectile web = new WebProjectile(p.level(), from, velocity, p, mode);
        p.level().addFreshEntity(web);
    }
}
