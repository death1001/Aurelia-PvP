package pvp.spiderman.ability;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import pvp.spiderman.network.FxPacket;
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
import pvp.spiderman.SpidermanMod;
import pvp.spiderman.domain.DomainManager;
import pvp.spiderman.item.SpiderArmor;
import pvp.spiderman.network.AbilityStatePacket;
import pvp.spiderman.network.ModPackets;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家变身后的真实能力系统（作用在玩家本体；变身时强制穿上全套蜘蛛侠战甲）。
 *  - 爬墙：贴墙且移动时抵消下滑并给向上速度
 *  - 超级跳：起跳速度放大
 * 所有能力只在“已变身”状态生效。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID)
public final class SpiderAbilities {

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    /** 空中超级跳已用次数：最多 2 下（含起跳那一下），落地清零。 */
    private static final Map<UUID, Integer> JUMPS = new HashMap<>();
    public static final int MAX_JUMPS = 2;

    private static final String CD_SLOW = "spiderman_cd_slow";
    private static final String CD_PULL = "spiderman_cd_pull";
    private static final String CD_DOMAIN = "spiderman_cd_domain";


    private SpiderAbilities() {}

    // ---------- 变身状态（接入 ClassSkillsAPI 标准覆盖）----------
    public static void activateTransformed(ServerPlayer p, UUID token) {
        if (TRANSFORMED.add(p.getUUID())) FxPacket.send(p, FxPacket.WEAVE, 0);
        SESSIONS.put(p.getUUID(), token);
        syncClassSkills(p);
        ModPackets.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new AbilityStatePacket(p.getUUID(), true));
    }

    public static void deactivateTransformed(ServerPlayer p) {
        boolean had = TRANSFORMED.remove(p.getUUID());
        SESSIONS.remove(p.getUUID());
        JUMPS.remove(p.getUUID());
        DomainManager.remove(p.getUUID());
        if (had) {
            FxPacket.send(p, FxPacket.RELEASE, 0);
            ClassSkillsAPI.clearOverride(p, SpidermanMod.MODID);
            ModPackets.CHANNEL.send(
                    net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                    new AbilityStatePacket(p.getUUID(), false));
        }
    }

    public static UUID getSessionToken(Player p) {
        return SESSIONS.get(p.getUUID());
    }

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        int remSlow = (int) Math.max(0, p.getPersistentData().getLong(CD_SLOW) - now);
        int remPull = (int) Math.max(0, p.getPersistentData().getLong(CD_PULL) - now);
        int remDomain = (int) Math.max(0, p.getPersistentData().getLong(CD_DOMAIN) - now);
        ClassSkillsAPI.setOverride(p, new OverrideLoadout(SpidermanMod.MODID, List.of(
                new OverrideSlot("spiderman:web_slow", "蛛丝减速", "spiderman:textures/gui/skill_z.png", remSlow, SkillCooldowns.SLOW_TICKS),
                new OverrideSlot("spiderman:web_pull", "蛛丝拉扯", "spiderman:textures/gui/skill_x.png", remPull, SkillCooldowns.PULL_TICKS),
                new OverrideSlot("spiderman:domain", "辣条领域", "spiderman:textures/gui/skill_c.png", remDomain, SkillCooldowns.DOMAIN_TICKS)
        ), SpiderAbilities::castSlot));
    }

    private static void castSlot(ServerPlayer p, int slot) {
        UUID token = SESSIONS.get(p.getUUID());
        if (!SpiderArmor.valid(p, token)) {
            SpiderArmor.stop(p);
            return;
        }
        long now = p.serverLevel().getGameTime();
        switch (slot) {
            case 0 -> {
                if (p.getPersistentData().getLong(CD_SLOW) > now) return;
                p.getPersistentData().putLong(CD_SLOW, now + SkillCooldowns.SLOW_TICKS);
                SkillActions.execute(p, "slow");
            }
            case 1 -> {
                if (p.getPersistentData().getLong(CD_PULL) > now) return;
                p.getPersistentData().putLong(CD_PULL, now + SkillCooldowns.PULL_TICKS);
                SkillActions.execute(p, "pull");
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
            UUID token = UUID.randomUUID();
            SESSIONS.put(p.getUUID(), token);
            SpiderArmor.equipFull(p);
            activateTransformed(p, token);
        } else {
            SpiderArmor.stop(p);
        }
    }

    public static boolean isTransformed(Player p) {
        return TRANSFORMED.contains(p.getUUID());
    }

    // ---------- 超级跳（空中最多 2 下）----------
    public static void superJump(ServerPlayer p) {
        if (!isTransformed(p)) return;
        if (!p.onGround() && p.getAbilities().flying) return; // 飞行时忽略
        int used = p.onGround() ? 0 : JUMPS.getOrDefault(p.getUUID(), 0);
        if (used >= MAX_JUMPS) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§c空中最多只能跳 " + MAX_JUMPS + " 下！"), true);
            return;
        }
        JUMPS.put(p.getUUID(), used + 1);
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x * 1.3, 0.95, v.z * 1.3);
        p.hurtMarked = true; // 同步跳跃速度到客户端
        p.resetFallDistance();
        drawBurst(p);
        FxPacket.send(p, FxPacket.JUMP, used);
    }

    // ---------- 变身期间免疫摔落伤害（配合超级跳/爬墙）----------
    @SubscribeEvent
    public static void onLivingFall(net.minecraftforge.event.entity.living.LivingFallEvent evt) {
        if (!(evt.getEntity() instanceof Player p)) return;
        if (p.level().isClientSide || !isTransformed(p)) return;
        if (evt.getDistance() > 2 && p instanceof ServerPlayer sp) FxPacket.send(sp, FxPacket.LAND, (int)Math.min(12, evt.getDistance()));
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
        if (!SpiderArmor.valid(sp, token)) {
            SpiderArmor.stop(sp);
            return;
        }
        if (p.onGround()) JUMPS.remove(p.getUUID()); // 落地重置跳跃次数

        if (isClimbing(sp)) {
            tickClimb(sp);
        }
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

    private static void drawBurst(ServerPlayer p) {
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.CLOUD,
                p.getX(), p.getY(), p.getZ(), 12, 0.4, 0.1, 0.4, 0.02);
    }

    // ---------- 玩家退出清理 ----------
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent evt) {
        UUID id = evt.getEntity().getUUID();
        TRANSFORMED.remove(id);
        JUMPS.remove(id);
    }
}
