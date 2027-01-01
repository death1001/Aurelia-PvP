package pvp.joker.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.joker.JokerMod;
import pvp.joker.domain.DomainManager;
import pvp.joker.item.JokerArmor;
import pvp.joker.network.AbilityStatePacket;
import pvp.joker.network.ModPackets;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家变身后的真实能力系统（作用在玩家本体；变身时强制穿上全套蜘蛛侠战甲）。
 *  - 蛛丝摆荡：绳长约束 + 重力切向投影，形成钟摆；按住 G 收绳
 *  - 爬墙：贴墙且移动时抵消下滑并给向上速度
 *  - 超级跳：起跳速度放大
 * 所有能力只在“已变身”状态生效。
 */
@Mod.EventBusSubscriber(modid = JokerMod.MODID)
public final class JokerAbilities {

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    private static final Map<UUID, GrappleState> GRAPPLES = new HashMap<>();
    /** 空中超级跳已用次数：最多 2 下（含起跳那一下），落地清零。 */
    public static final int MAX_JUMPS = 2;

    private static final String CD_DANCE = "joker_cd_dance";
    private static final String CD_CARD = "joker_cd_card";
    private static final String CD_DOMAIN = "joker_cd_domain";

    private static final double MAX_ROPE = 30.0;
    private static final double GRAVITY = 0.08;
    private static final double PULL_SPEED = 0.55;   // 收绳速度
    private static final double RELEASE_BOOST = 1.15; // 松手时的切向速度增益

    private JokerAbilities() {}

    // ---------- 变身状态（接入 ClassSkillsAPI 标准覆盖）----------
    public static void activateTransformed(ServerPlayer p, UUID token) {
        TRANSFORMED.add(p.getUUID());
        SESSIONS.put(p.getUUID(), token);
        syncClassSkills(p);
        ModPackets.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new AbilityStatePacket(p.getUUID(), true));
    }

    public static void deactivateTransformed(ServerPlayer p) {
        boolean had = TRANSFORMED.remove(p.getUUID());
        SESSIONS.remove(p.getUUID());
        GRAPPLES.remove(p.getUUID());
        DomainManager.remove(p.getUUID());
        if (had) {
            ClassSkillsAPI.clearOverride(p, JokerMod.MODID);
            ModPackets.CHANNEL.send(
                    net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                    new AbilityStatePacket(p.getUUID(), false));
        }
    }

    public static UUID getSessionToken(Player p) {
        return SESSIONS.get(p.getUUID());
    }

    public static void resetCooldowns(ServerPlayer p) {
        p.getPersistentData().remove(CD_DANCE);
        p.getPersistentData().remove(CD_CARD);
        p.getPersistentData().remove(CD_DOMAIN);
        SkillCooldowns.clear(p);
        if (isTransformed(p)) syncClassSkills(p);
    }

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        int remDance = (int) Math.max(0, p.getPersistentData().getLong(CD_DANCE) - now);
        int remCard = (int) Math.max(0, p.getPersistentData().getLong(CD_CARD) - now);
        int remDomain = (int) Math.max(0, p.getPersistentData().getLong(CD_DOMAIN) - now);
        ClassSkillsAPI.setOverride(p, new OverrideLoadout(JokerMod.MODID, List.of(
                new OverrideSlot("joker:dance", "转圈舞", "joker:textures/gui/skill_z.png", remDance, SkillCooldowns.DANCE_TICKS),
                new OverrideSlot("joker:card", "发射卡牌", "joker:textures/gui/skill_x.png", remCard, SkillCooldowns.CARD_TICKS),
                new OverrideSlot("joker:domain", "巧克力领域", "joker:textures/gui/skill_c.png", remDomain, SkillCooldowns.DOMAIN_TICKS)
        ), JokerAbilities::castSlot));
    }

    private static void castSlot(ServerPlayer p, int slot) {
        UUID token = SESSIONS.get(p.getUUID());
        if (!JokerArmor.valid(p, token)) {
            JokerArmor.stop(p);
            return;
        }
        long now = p.serverLevel().getGameTime();
        switch (slot) {
            case 0 -> {
                if (p.getPersistentData().getLong(CD_DANCE) > now) return;
                p.getPersistentData().putLong(CD_DANCE, now + SkillCooldowns.DANCE_TICKS);
                SkillActions.execute(p, "dance");
            }
            case 1 -> {
                if (p.getPersistentData().getLong(CD_CARD) > now) return;
                p.getPersistentData().putLong(CD_CARD, now + SkillCooldowns.CARD_TICKS);
                SkillActions.execute(p, "card");
            }
            case 2 -> {
                if (p.getPersistentData().getLong(CD_DOMAIN) > now) return;
                p.getPersistentData().putLong(CD_DOMAIN, now + SkillCooldowns.DOMAIN_TICKS);
                SkillActions.execute(p, "domain");
            }
        }
        syncClassSkills(p);
    }

    /** 兼容旧调用（如 GameTest / LifecycleCleanup）。 */
    public static void setTransformed(ServerPlayer p, boolean on) {
        if (on) {
            if (isTransformed(p) || !ClassSkillsAPI.canActivateForm(p,"joker")) return;
            UUID token = UUID.randomUUID();
            SESSIONS.put(p.getUUID(), token);
            JokerArmor.equipFull(p);
            activateTransformed(p, token);
        } else {
            JokerArmor.stop(p);
        }
    }

    public static boolean isTransformed(Player p) {
        return TRANSFORMED.contains(p.getUUID());
    }

    // ---------- 蛛丝 ----------
    public static void startGrapple(ServerPlayer p, BlockPos target) {
        if (!isTransformed(p)) return;
        Vec3 eye = p.getEyePosition();
        Vec3 anchor = Vec3.atCenterOf(target);
        double dist = eye.distanceTo(anchor);
        if (dist > MAX_ROPE) return;
        GRAPPLES.put(p.getUUID(), new GrappleState(target, Math.max(dist, 1.5), true));
    }

    /** 松手：保留切向速度并给一点增益，让摆荡能“甩”出去。 */
    public static void detachGrapple(ServerPlayer p) {
        GrappleState g = GRAPPLES.remove(p.getUUID());
        if (g == null) return;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.scale(RELEASE_BOOST));
        p.hurtMarked = true; // 服务端->客户端同步速度，否则客户端原地不动
    }

    public static boolean isGrappling(Player p) {
        return GRAPPLES.containsKey(p.getUUID());
    }

    // ---------- 超级跳（空中最多 2 下）----------
    public static void superJump(ServerPlayer p, boolean groundIntent) {
        if (!isTransformed(p) || !JokerArmor.valid(p, SESSIONS.get(p.getUUID()))) return;
        // Intent is not authority: the ground path also requires real server support.
        if (groundIntent) {
            if (!pvp.Qinggong.tryStartGroundJump(p)) return;
        } else {
            if (!pvp.Qinggong.trySpendExtraJump(p, MAX_JUMPS-1)) return;
        }
        int used = groundIntent ? 0 : 1;
        Vec3 v = p.getDeltaMovement();
        pvp.Qinggong.applyEnhancedJump(p,new Vec3(v.x * 1.3, 0.95, v.z * 1.3));
        drawBurst(p);
    }

    // ---------- 变身期间免疫摔落伤害（配合超级跳/爬墙）----------
    @SubscribeEvent
    public static void onLivingFall(net.minecraftforge.event.entity.living.LivingFallEvent evt) {
        if (!(evt.getEntity() instanceof Player p)) return;
        if (p.level().isClientSide || !isTransformed(p)) return;
        evt.setDistance(0.0F);
        evt.setDamageMultiplier(0.0F);
        evt.setCanceled(true);
    }

    // ---------- 每 tick 物理 ----------
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END) return;
        Player p = evt.player;
        if (p.level().isClientSide || !isTransformed(p)) return;
        ServerPlayer sp = (ServerPlayer) p;
        UUID token = SESSIONS.get(sp.getUUID());
        if (!JokerArmor.valid(sp, token)) {
            JokerArmor.stop(sp);
            return;
        }

        GrappleState g = GRAPPLES.get(p.getUUID());
        if (g != null) {
            tickGrapple(sp, g);
        } else if (isClimbing(sp)) {
            tickClimb(sp);
        }
    }

    private static void tickGrapple(ServerPlayer p, GrappleState g) {
        Vec3 anchor = Vec3.atCenterOf(g.anchor);
        Vec3 eye = p.getEyePosition();
        Vec3 toAnchor = anchor.subtract(eye);
        double dist = toAnchor.length();
        if (dist < 0.001) return;
        Vec3 dir = toAnchor.scale(1.0 / dist);

        Vec3 vel = p.getDeltaMovement();

        // 收绳：缩短绳长，主动把玩家拉向锚点
        if (g.pullMode) {
            double newRope = Math.max(1.5, g.rope - PULL_SPEED / 20.0);
            g.rope = newRope;
        }

        // 重力
        vel = vel.add(0, -GRAVITY / 20.0, 0);

        // 绳长约束：超出绳长时，移除沿绳向外的径向速度分量（保留切向 => 钟摆）
        Vec3 posVec = eye.subtract(anchor);
        double curDist = posVec.length();
        if (curDist > g.rope && curDist > 0.001) {
            Vec3 outward = posVec.scale(1.0 / curDist);
            double radial = vel.dot(outward);
            if (radial > 0) {
                vel = vel.subtract(outward.scale(radial)); // 只切掉向外分量
            }
            // 位置也拉回球面，避免穿透
            Vec3 corrected = anchor.add(outward.scale(g.rope));
            Vec3 delta = corrected.subtract(eye);
            p.setPos(p.getX() + delta.x, p.getY() + delta.y, p.getZ() + delta.z);
        }

        // 轻微收绳牵引，避免完全失速吊死
        if (g.pullMode) {
            vel = vel.add(dir.scale(0.012));
        }

        p.setDeltaMovement(vel);
        p.hurtMarked = true; // 每 tick 同步摆荡速度，否则客户端被拉回
        p.resetFallDistance();

        // 蛛丝视觉：眼睛到锚点画粒子线（每 2 tick 一次，半频省流量）
        if (p.tickCount % 2 == 0) drawWeb(p, eye, anchor);
    }

    /** 贴墙且有水平移动意图时，抵消下滑并缓慢上爬。 */
    private static boolean isClimbing(Player p) {
        if (p.horizontalCollision && !p.isCrouching()) {
            Vec3 v = p.getDeltaMovement();
            return v.x * v.x + v.z * v.z > 0.02;
        }
        return false;
    }

    private static void tickClimb(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement();
        double up = v.y < 0.16 ? 0.16 : v.y; // 抵消重力下滑并缓慢上爬
        p.setDeltaMovement(v.x, up, v.z);
        p.hurtMarked = true; // 同步爬墙速度到客户端
        p.resetFallDistance();
        if (p.tickCount % 4 == 0) {
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.CRIT,
                    p.getX(), p.getY() + 0.5, p.getZ(), 1, 0, 0, 0, 0);
        }
    }

    // ---------- 粒子表现 ----------
    private static void drawWeb(ServerPlayer p, Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from).scale(1.0 / 8.0);
        for (int i = 1; i < 8; i++) {
            Vec3 at = from.add(step.scale(i));
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.WHITE_ASH,
                    at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    private static void drawBurst(ServerPlayer p) {
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.CLOUD,
                p.getX(), p.getY(), p.getZ(), 12, 0.4, 0.1, 0.4, 0.02);
    }

    // ---------- 玩家退出清理 ----------
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent evt) {
        UUID id = evt.getEntity().getUUID();
        TRANSFORMED.remove(id);
        GRAPPLES.remove(id);
    }
}
