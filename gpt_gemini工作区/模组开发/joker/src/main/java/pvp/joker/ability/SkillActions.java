package pvp.joker.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import pvp.joker.domain.DomainManager;
import pvp.joker.entity.CardProjectile;
import pvp.joker.network.CooldownPacket;
import pvp.joker.network.ModPackets;

/** 三个技能的服务端执行入口（由客户端按键包触发），带独立冷却。 */
public final class SkillActions {

    private SkillActions() {}

    public static void execute(ServerPlayer p, String action) {
        if (!JokerAbilities.isTransformed(p)) return;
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
            case "slow" -> fireCard(p, CardProjectile.MODE_SLOW);   // Z
            case "pull" -> fireCard(p, CardProjectile.MODE_PULL);   // X
            case "domain" -> DomainManager.activate(p);           // C
            default -> { }
        }
        SkillCooldowns.use(p, action, now);
        sendCooldown(p, action, cd);
    }

    private static void sendCooldown(ServerPlayer p, String action, int ticks) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new CooldownPacket(action, ticks));
    }

    private static void fireCard(ServerPlayer p, int mode) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 from = p.getEyePosition().add(look.scale(0.6D));
        Vec3 velocity = look.scale(1.6D);
        CardProjectile card = new CardProjectile(p.level(), from, velocity, p, mode);
        p.level().addFreshEntity(card);
    }
}
