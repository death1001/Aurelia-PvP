package pvp.ironman.ability;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.ironman.AllyCheck;
import pvp.ironman.IronManMod;
import pvp.ironman.entity.RepulsorBolt;
import pvp.ironman.item.IronManArmor;
import pvp.ironman.network.AbilityStatePacket;
import pvp.ironman.network.ModPackets;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 钢铁侠变身后的能力系统（作用在玩家本体，穿上 Geckolib 钢铁侠全套盔甲）。
 *  - 双击跳跃：喷气飞行 5 秒，落地之前不能再次起飞；
 *  - 空手右键：发射蓝色激光，3 秒冷却；
 *  - V 火力全开：向前连续发射 20 道蓝色激光，10 秒冷却；
 *  - B 旋转激光：10 格范围旋转激光圆盘持续 5 秒，15 秒冷却；
 *  - R 导弹齐射：24 枚短距追踪微型导弹，30 秒冷却。
 * 所有能力只在“已变身”状态生效，不做动作与特效。
 */
@Mod.EventBusSubscriber(modid = IronManMod.MODID)
public final class IronManAbilities {

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    /** 喷气飞行结束的游戏时间；落地前 FLIGHT_LOCK 仍锁定，不允许二次起飞。 */
    private static final Map<UUID, Long> FLIGHT_UNTIL = new HashMap<>();
    private static final Set<UUID> FLIGHT_LOCK = new HashSet<>();
    /** 火力全开剩余待发射激光数及下一发时间。 */
    private static final Map<UUID, Integer> FULLPOWER_QUEUE = new HashMap<>();
    private static final Map<UUID, Long> FULLPOWER_NEXT = new HashMap<>();
    /** 旋转激光圆盘剩余 tick。 */
    private static final Map<UUID, Integer> SPIN_DISC = new HashMap<>();

    public static final int FULLPOWER_BOLTS = 20;
    public static final int FULLPOWER_INTERVAL = 2;   // 每 2 tick 一道，40 tick 内发完
    public static final float FULLPOWER_DAMAGE = 1.0F; // 20 发全中 = 20 点
    public static final float PALM_DAMAGE = 2.0F;
    public static final int SPIN_DISC_RADIUS = 10;
    public static final int SPIN_DISC_DAMAGE_INTERVAL = 5;
    public static final float SPIN_DISC_DAMAGE = 0.5F; // 5 秒全中 = 10 点

    private IronManAbilities() {}

    // ---------- 变身状态（接入 ClassSkillsAPI 标准覆盖）----------
    public static void activateTransformed(ServerPlayer p, UUID token) {
        TRANSFORMED.add(p.getUUID());
        SESSIONS.put(p.getUUID(), token);
        syncClassSkills(p);
        ModPackets.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> p),
                new AbilityStatePacket(p.getUUID(), true));
    }

    public static void deactivateTransformed(ServerPlayer p) {
        boolean had = TRANSFORMED.remove(p.getUUID());
        SESSIONS.remove(p.getUUID());
        FLIGHT_UNTIL.remove(p.getUUID());
        FLIGHT_LOCK.remove(p.getUUID());
        FULLPOWER_QUEUE.remove(p.getUUID());
        FULLPOWER_NEXT.remove(p.getUUID());
        SPIN_DISC.remove(p.getUUID());
        SkillActions.clearMissileHits(p);
        if (had) {
            ClassSkillsAPI.clearOverride(p, IronManMod.MODID);
            ModPackets.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> p),
                    new AbilityStatePacket(p.getUUID(), false));
        }
    }

    public static UUID getSessionToken(Player p) {
        return SESSIONS.get(p.getUUID());
    }

    public static void syncClassSkills(ServerPlayer p) {
        long now = p.serverLevel().getGameTime();
        int remFull = (int) SkillCooldowns.remaining(p, "fullpower", now);
        int remSpin = (int) SkillCooldowns.remaining(p, "spin", now);
        int remMissile = (int) SkillCooldowns.remaining(p, "missile", now);
        // 图标留空：用户明确要求不用图标，由职业栏只显示名称与冷却
        ClassSkillsAPI.setOverride(p, new OverrideLoadout(IronManMod.MODID, List.of(
                new OverrideSlot("ironman:fullpower", "火力全开", "", remFull, SkillCooldowns.FULLPOWER_TICKS),
                new OverrideSlot("ironman:spin", "旋转激光", "", remSpin, SkillCooldowns.SPIN_TICKS),
                new OverrideSlot("ironman:missile", "导弹齐射", "", remMissile, SkillCooldowns.MISSILE_TICKS)
        ), IronManAbilities::castSlot));
    }

    private static void castSlot(ServerPlayer p, int slot) {
        UUID token = SESSIONS.get(p.getUUID());
        if (!IronManArmor.valid(p, token)) {
            IronManArmor.stop(p);
            return;
        }
        long now = p.serverLevel().getGameTime();
        String action = switch (slot) {
            case 0 -> "fullpower";
            case 1 -> "spin";
            case 2 -> "missile";
            default -> "";
        };
        if (action.isEmpty() || SkillCooldowns.remaining(p, action, now) > 0) return;
        SkillCooldowns.use(p, action, now);
        SkillActions.execute(p, action);
        syncClassSkills(p);
    }

    /** 兼容旧调用（如 GameTest / LifecycleCleanup）。 */
    public static void setTransformed(ServerPlayer p, boolean on) {
        if (on) {
            UUID token = UUID.randomUUID();
            SESSIONS.put(p.getUUID(), token);
            IronManArmor.equipFull(p);
            activateTransformed(p, token);
        } else {
            IronManArmor.stop(p);
        }
    }

    public static boolean isTransformed(Player p) {
        return TRANSFORMED.contains(p.getUUID());
    }

    // ---------- 双击跳跃：5 秒喷气飞行，落地前不可再次起飞 ----------
    public static void startJetpackFlight(ServerPlayer p) {
        UUID id = p.getUUID();
        if (!isTransformed(p)) return;
        if (FLIGHT_LOCK.contains(id) || FLIGHT_UNTIL.containsKey(id)) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§c喷气飞行需落地后才能再次启动！"), true);
            return;
        }
        long now = p.serverLevel().getGameTime();
        FLIGHT_UNTIL.put(id, now + SkillCooldowns.FLIGHT_TICKS);
        FLIGHT_LOCK.add(id);
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x * 1.1, 0.65, v.z * 1.1);
        p.hurtMarked = true;
        p.resetFallDistance();
    }

    public static boolean isFlying(Player p) {
        return FLIGHT_UNTIL.containsKey(p.getUUID());
    }

    // ---------- 技能效果调度（由 SkillActions 调用）----------
    public static void queueFullpower(ServerPlayer p, int count) {
        FULLPOWER_QUEUE.put(p.getUUID(), count);
        FULLPOWER_NEXT.put(p.getUUID(), p.serverLevel().getGameTime());
    }

    public static void startSpinDisc(ServerPlayer p, int ticks) {
        SPIN_DISC.put(p.getUUID(), ticks);
    }

    /** 空手右键：蓝色激光，3 秒冷却。 */
    public static void firePalmLaser(ServerPlayer p) {
        UUID token = SESSIONS.get(p.getUUID());
        if (!IronManArmor.valid(p, token)) {
            IronManArmor.stop(p);
            return;
        }
        long now = p.serverLevel().getGameTime();
        if (SkillCooldowns.remaining(p, "palm", now) > 0) return;
        SkillCooldowns.use(p, "palm", now);
        SkillActions.spawnLaser(p, PALM_DAMAGE, 0.0F);
    }

    // ---------- 变换期间免疫摔落伤害（配合喷气飞行）----------
    @SubscribeEvent
    public static void onLivingFall(net.minecraftforge.event.entity.living.LivingFallEvent evt) {
        if (!(evt.getEntity() instanceof Player p)) return;
        if (p.level().isClientSide || !isTransformed(p)) return;
        evt.setDistance(0.0F);
        evt.setDamageMultiplier(0.0F);
        evt.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty evt) {
        if (!(evt.getEntity() instanceof ServerPlayer sp)) return;
        if (!isTransformed(sp)) return;
        if (!sp.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                || !sp.getItemInHand(InteractionHand.OFF_HAND).isEmpty()) return;
        firePalmLaser(sp);
    }

    // ---------- 每 tick 物理与持续技能 ----------
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END) return;
        Player p = evt.player;
        if (p.level().isClientSide || !isTransformed(p)) return;
        ServerPlayer sp = (ServerPlayer) p;
        UUID id = sp.getUUID();
        UUID token = SESSIONS.get(id);
        if (!IronManArmor.valid(sp, token)) {
            IronManArmor.stop(sp);
            return;
        }
        long now = sp.serverLevel().getGameTime();

        // 落地：解除喷气飞行锁，允许下次双击起飞
        if (p.onGround()) {
            FLIGHT_UNTIL.remove(id);
            FLIGHT_LOCK.remove(id);
        }

        // 喷气飞行：向上托举 + 保留玩家水平操控，持续 5 秒
        Long until = FLIGHT_UNTIL.get(id);
        if (until != null) {
            if (now >= until) {
                FLIGHT_UNTIL.remove(id);
            } else {
                Vec3 v = sp.getDeltaMovement();
                double hor = Math.sqrt(v.x * v.x + v.z * v.z);
                double boost = hor > 0.01 ? 1.04D : 1.0D;
                double x = Math.max(-0.55D, Math.min(0.55D, v.x * boost));
                double z = Math.max(-0.55D, Math.min(0.55D, v.z * boost));
                sp.setDeltaMovement(x, Math.max(v.y, 0.16D), z);
                sp.hurtMarked = true;
                sp.resetFallDistance();
            }
        }

        // 火力全开：每 2 tick 向前连续发射一道蓝色激光
        Integer left = FULLPOWER_QUEUE.get(id);
        if (left != null && left > 0) {
            Long next = FULLPOWER_NEXT.getOrDefault(id, 0L);
            if (now >= next) {
                SkillActions.spawnLaser(sp, FULLPOWER_DAMAGE, 1.5F);
                FULLPOWER_NEXT.put(id, now + FULLPOWER_INTERVAL);
                if (left - 1 <= 0) {
                    FULLPOWER_QUEUE.remove(id);
                    FULLPOWER_NEXT.remove(id);
                } else {
                    FULLPOWER_QUEUE.put(id, left - 1);
                }
            }
        }

        // 旋转激光圆盘：半径 10 格，每 5 tick 造成 0.5 点伤害（特效不做）
        Integer disc = SPIN_DISC.get(id);
        if (disc != null) {
            if (disc <= 1) {
                SPIN_DISC.remove(id);
            } else {
                SPIN_DISC.put(id, disc - 1);
                if (now % SPIN_DISC_DAMAGE_INTERVAL == 0) {
                    AABB area = sp.getBoundingBox().inflate(SPIN_DISC_RADIUS);
                    for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, area)) {
                        if (e == sp || !e.isAlive() || e.isSpectator()) continue;
                        if (AllyCheck.isFriendly(sp, e)) continue;
                        e.hurt(e.damageSources().magic(), SPIN_DISC_DAMAGE);
                    }
                }
            }
        }
    }

    // ---------- 玩家退出清理 ----------
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent evt) {
        UUID id = evt.getEntity().getUUID();
        TRANSFORMED.remove(id);
        SESSIONS.remove(id);
        FLIGHT_UNTIL.remove(id);
        FLIGHT_LOCK.remove(id);
        FULLPOWER_QUEUE.remove(id);
        FULLPOWER_NEXT.remove(id);
        SPIN_DISC.remove(id);
    }
}
