package pvp.joker.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import pvp.joker.JokerMod;
import pvp.joker.domain.DomainManager;
import pvp.joker.entity.CardProjectile;
import pvp.joker.entity.JokerEntity;
import pvp.joker.network.CooldownPacket;
import pvp.joker.network.ModPackets;

/** 三个技能的服务端执行入口：Z 转圈舞 / X 发射卡牌 / C 领域。 */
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
            case "dance" -> doDance(p);                                  // Z：跳+转圈舞+50%免伤
            case "card" -> fireCard(p);                                  // X：发射卡牌
            case "domain" -> DomainManager.activate(p);                  // C：领域
            default -> { }
        }
        SkillCooldowns.use(p, action, now);
        sendCooldown(p, action, cd);
    }

    private static void sendCooldown(ServerPlayer p, String action, int ticks) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new CooldownPacket(action, ticks));
    }

    /** Z：原地起跳，获得 10 秒转圈舞（50% 免伤），附近小丑 NPC 播放 victory 转圈舞，扑克牌环绕。 */
    private static void doDance(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 1.15D, v.z);   // 跳起
        p.hurtMarked = true;
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(JokerMod.DANCE_EFFECT.get(), 10 * 20, 0));
        pvp.joker.network.ShowCue.send(p,pvp.joker.network.ShowCue.DANCE);
        p.sendSystemMessage(Component.literal("§a转圈舞！10 秒内 50% 概率免疫伤害。"));
        // 附近小丑同步跳转圈舞
        for (JokerEntity e : p.level().getEntitiesOfClass(JokerEntity.class,
                p.getBoundingBox().inflate(16.0))) {
            e.emote("victory");
        }
    }

    /** X：发射卡牌（高速、50 米内无下坠）。 */
    private static void fireCard(ServerPlayer p) {
        Vec3 look = p.getViewVector(1.0F);
        Vec3 from = p.getEyePosition();
        Vec3 velocity = look.scale(CardProjectile.SPEED / 20.0D);
        CardProjectile card = new CardProjectile(p.level(), from, velocity, p, CardProjectile.MODE_DAMAGE);
        p.level().addFreshEntity(card);
        pvp.joker.network.ShowCue.send(p,pvp.joker.network.ShowCue.DEAL,from,card.suit());
    }
}
