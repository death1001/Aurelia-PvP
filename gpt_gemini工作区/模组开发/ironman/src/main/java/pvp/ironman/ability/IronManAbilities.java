package pvp.ironman.ability;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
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
 *  - V 火力全开：向前连续发射 8 道蓝色激光，10 秒冷却；
 *  - B 旋转激光：10 格范围旋转激光圆盘持续 3 秒，15 秒冷却；
 *  - R 导弹齐射：24 枚短距追踪微型导弹，30 秒冷却。
 * 所有能力只在“已变身”状态生效，不做动作与特效。
 */
@Mod.EventBusSubscriber(modid = IronManMod.MODID)
public final class IronManAbilities {

    private static final Set<UUID> TRANSFORMED = new HashSet<>();
    private static final Map<UUID, UUID> SESSIONS = new HashMap<>();
    /** 喷气飞行结束的游戏时间；落地前 FLIGHT_LOCK 仍锁定，不允许二次起飞。 */
    private static final Map<UUID, Long> FLIGHT_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> FLIGHT_START = new HashMap<>();
    /** 起飞后前若干 tick 服务端 onGround 尚未同步，跳过落地清除，避免刚起飞就被取消。 */
    public static final int FLIGHT_GRACE_TICKS = 8;
    private static final Set<UUID> FLIGHT_LOCK = new HashSet<>();
    /** 客户端跳跃键按住状态（由 FlightControlPacket 同步），决定喷气飞行上升或缓降。 */
    private static final Map<UUID, Boolean> FLIGHT_ASCENDING = new HashMap<>();
    private static java.lang.reflect.Field aboveGroundField;
    private static boolean aboveGroundResolved;
    private static final Map<UUID, Integer> KEYS = new HashMap<>();
    private static final Map<UUID, Long> INPUT_TICK = new HashMap<>();
    private static final Map<UUID, Vec3> THRUST = new HashMap<>();
    public static void controls(ServerPlayer p,int mask){if (!isTransformed(p) || p.isCreative() || p.isSpectator()) return; KEYS.put(p.getUUID(),mask&63);INPUT_TICK.put(p.getUUID(),p.serverLevel().getGameTime());}
    private static boolean hardStop(ServerPlayer p){
        if(p.isCreative()||p.getAbilities().flying||!p.isAlive()||p.isPassenger()||p.isSpectator()||p.isSleeping()||p.isInWaterOrBubble()||p.isInLava())return true;
        var data=p.getPersistentData();
        if(data.contains("AureliaAfterstepLastCastTick")){long age=p.server.overworld().getGameTime()-data.getLong("AureliaAfterstepLastCastTick");if(age>=0&&age<6)return true;}
        return MotionInterlock.blocked(p);
    }
    private static void stopFlight(ServerPlayer p){var id=p.getUUID();FLIGHT_UNTIL.remove(id);FLIGHT_START.remove(id);THRUST.remove(id);IronManFx.stopJetpack(p);Reactor.sync(p);}

    /** 火力全开剩余待发射激光数及下一发时间。 */
    private static final Map<UUID, Integer> FULLPOWER_QUEUE = new HashMap<>();
    private static final Map<UUID, Long> FULLPOWER_NEXT = new HashMap<>();
    /** 旋转激光圆盘剩余 tick。 */
    private static final Map<UUID, Integer> SPIN_DISC = new HashMap<>();

    public static final int FULLPOWER_BOLTS = 8;
    public static final int FULLPOWER_INTERVAL = 3;   // 每 3 tick 一道，21 tick 从首发到末发
    public static final float FULLPOWER_DAMAGE = 5.0F; // 8 发全中 = 40 点
    public static final float PALM_DAMAGE = 8.0F;
    public static final int SPIN_DISC_RADIUS = 10;
    public static final int SPIN_DISC_DAMAGE_INTERVAL = 10;
    public static final float SPIN_DISC_DAMAGE = 3.5F; // 3 秒全中 = 21 点

    private IronManAbilities() {}

    // ---------- 变身状态（接入 ClassSkillsAPI 标准覆盖）----------
    public static void activateTransformed(ServerPlayer p, UUID token) {
        TRANSFORMED.add(p.getUUID());
        SESSIONS.put(p.getUUID(), token);
        Reactor.resetSync(p);
        syncClassSkills(p);
        ModPackets.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> p),
                new AbilityStatePacket(p.getUUID(), true));
    }

    public static void cancelActiveSkills(ServerPlayer p) {
        UUID id=p.getUUID();
        if (isFlying(p)) stopFlight(p);
        KEYS.remove(id); INPUT_TICK.remove(id); FLIGHT_ASCENDING.remove(id); THRUST.remove(id);
        FULLPOWER_QUEUE.remove(id); FULLPOWER_NEXT.remove(id);
        if (SPIN_DISC.remove(id)!=null) IronManFx.playSpinStop(p);
        // Keep the landing lock, cooldowns, energy and already-released projectiles.
    }

    public static void deactivateTransformed(ServerPlayer p) {
        boolean had = TRANSFORMED.remove(p.getUUID());
        SESSIONS.remove(p.getUUID());
        FLIGHT_UNTIL.remove(p.getUUID());
        FLIGHT_START.remove(p.getUUID());
        FLIGHT_LOCK.remove(p.getUUID());
        FLIGHT_ASCENDING.remove(p.getUUID()); KEYS.remove(p.getUUID());INPUT_TICK.remove(p.getUUID());THRUST.remove(p.getUUID());Reactor.resetSync(p);
        FULLPOWER_QUEUE.remove(p.getUUID());
        FULLPOWER_NEXT.remove(p.getUUID());
        SPIN_DISC.remove(p.getUUID());
        SkillActions.clearMissileHits(p);
        if (had) {
            IronManFx.clearOwner(p);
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
        ClassSkillsAPI.setOverride(p, new OverrideLoadout(IronManMod.MODID, List.of(
                new OverrideSlot("ironman:fullpower", "火力全开", "ironman:textures/gui/fullpower.png", remFull, SkillCooldowns.FULLPOWER_TICKS),
                new OverrideSlot("ironman:spin", "旋转激光", "ironman:textures/gui/spin.png", remSpin, SkillCooldowns.SPIN_TICKS),
                new OverrideSlot("ironman:missile", "导弹齐射", "ironman:textures/gui/missile.png", remMissile, SkillCooldowns.MISSILE_TICKS)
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
        if(!Reactor.pay(p,Reactor.cost(action),true))return;
        SkillCooldowns.use(p, action, now);
        SkillActions.execute(p, action);
        syncClassSkills(p);
    }

    /** 兼容旧调用（如 GameTest / LifecycleCleanup）。 */
    public static void setTransformed(ServerPlayer p, boolean on) {
        if (on) {
            if (isTransformed(p) || !ClassSkillsAPI.canActivateForm(p, "ironman")) return;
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
        UUID token = SESSIONS.get(id);
        if (!IronManArmor.valid(p, token)) {
            IronManArmor.stop(p);
            return;
        }
        if (FLIGHT_LOCK.contains(id) || FLIGHT_UNTIL.containsKey(id)) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§c喷气飞行需落地后才能再次启动！"), true);
            return;
        }
        long now = p.serverLevel().getGameTime();
        if(hardStop(p)||!Reactor.pay(p,80,true))return;
        THRUST.put(id,new Vec3(p.getDeltaMovement().x,.38,p.getDeltaMovement().z)); INPUT_TICK.put(id,now);
        FLIGHT_START.put(id, now);
        FLIGHT_UNTIL.put(id, now + SkillCooldowns.FLIGHT_TICKS);
        FLIGHT_LOCK.add(id);
        FLIGHT_ASCENDING.put(id, true);
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 0.42, v.z);
        p.hurtMarked = true;
        p.resetFallDistance();
        IronManFx.playJetpackStart(p);
    }

    public static boolean isFlying(Player p) {
        return FLIGHT_UNTIL.containsKey(p.getUUID());
    }

    public static void setFlightAscending(UUID id, boolean ascending) {
        FLIGHT_ASCENDING.put(id, ascending);
    }

    /** 反射清零私有 aboveGroundTickCount，避免 allow-flight=false 服务器踢出短时喷气飞行玩家。 */
    private static void resetAboveGroundTicks(ServerPlayer sp) {
        if (!aboveGroundResolved) {
            aboveGroundResolved = true; // 无论成败只解析一次，避免每 tick 反复反射抛异常
            try {
                Class<?> cls = net.minecraft.server.network.ServerGamePacketListenerImpl.class;
                for (String name : new String[]{"f_9737_", "aboveGroundTickCount"}) {
                    try {
                        aboveGroundField = cls.getDeclaredField(name);
                        aboveGroundField.setAccessible(true);
                        break;
                    } catch (NoSuchFieldException ignored) { }
                }
            } catch (RuntimeException ignored) { }
        }
        if (aboveGroundField == null) return;
        try {
            aboveGroundField.setInt(sp.connection, 0);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // 字段不可写时降级为仅靠 8 tick 宽限与速度托举
        }
    }

    // ---------- 技能效果调度（由 SkillActions 调用）----------
    public static void queueFullpower(ServerPlayer p, int count) {
        FULLPOWER_QUEUE.put(p.getUUID(), count);
        FULLPOWER_NEXT.put(p.getUUID(), p.serverLevel().getGameTime());
    }

    public static void startSpinDisc(ServerPlayer p, int ticks) {
        SPIN_DISC.put(p.getUUID(), ticks);
        IronManFx.playSpinStart(p, SPIN_DISC_RADIUS, ticks);
    }

    /** 空手右键：蓝色激光，3 秒冷却。 */
    public static void firePalmLaser(ServerPlayer p) {
        if (!p.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                || !p.getItemInHand(InteractionHand.OFF_HAND).isEmpty()) return;
        UUID token = SESSIONS.get(p.getUUID());
        if (!IronManArmor.valid(p, token)) {
            IronManArmor.stop(p);
            return;
        }
        long now = p.serverLevel().getGameTime();
        if (SkillCooldowns.remaining(p, "palm", now) > 0) return;
        if(!Reactor.pay(p,Reactor.cost("palm"),true))return;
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
        // Forge 1.20.1 中该事件只在客户端触发，实际入口是 ClientInteractHandler -> PalmLaserPacket；
        // 此处保留服务端分支作为兼容保险。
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

        if(!isFlying(sp))Reactor.groundTick(sp);
        if(now%5==0)Reactor.sync(sp);
        // 落地解除飞行锁：起飞后前 8 tick 服务端 onGround 尚未同步，跳过以防刚起飞就被取消
        Long start = FLIGHT_START.get(id);
        boolean inGrace = start != null && now - start < FLIGHT_GRACE_TICKS;
        if (p.onGround() && !inGrace) {
            if (FLIGHT_UNTIL.remove(id) != null) {
                THRUST.remove(id);IronManFx.stopJetpack(sp);
            }
            FLIGHT_START.remove(id);
            FLIGHT_LOCK.remove(id);
        }

        // 喷气飞行：按住跳跃上升、松开缓降/悬停，允许玩家水平操控，持续 5 秒
        Long until = FLIGHT_UNTIL.get(id);
        if (until != null) {
            int k=now-INPUT_TICK.getOrDefault(id,-100L)<=10?KEYS.getOrDefault(id,0):0;
            if(now>=until||hardStop(sp)||now-INPUT_TICK.getOrDefault(id,-100L)>12||!Reactor.pay(sp,6,false)){
                stopFlight(sp);
            } else {
                resetAboveGroundTicks(sp);
                double yaw=Math.toRadians(sp.getYRot()), f=((k&2)!=0?1:0)-((k&4)!=0?1:0), side=((k&8)!=0?1:0)-((k&16)!=0?1:0);
                double norm=Math.max(1,Math.sqrt(f*f+side*side));
                double tx=(-Math.sin(yaw)*f+Math.cos(yaw)*side)*.72/norm,tz=(Math.cos(yaw)*f+Math.sin(yaw)*side)*.72/norm;
                Vec3 old=THRUST.getOrDefault(id,sp.getDeltaMovement());
                boolean ascending=(k&1)!=0,down=(k&32)!=0;
                double ty=down?-.48:ascending?.38:-.10;
                Vec3 desired=new Vec3(old.x+(tx-old.x)*.28,old.y+(ty-old.y)*.32,old.z+(tz-old.z)*.28);
                Vec3 move=net.minecraft.world.entity.Entity.collideBoundingBox(sp,desired,sp.getBoundingBox(),sp.level(),java.util.List.of());
                THRUST.put(id,move);sp.setDeltaMovement(move);sp.hurtMarked=true;
                IronManFx.tickJetpackTrail(sp,ascending,now);sp.resetFallDistance();
            }
        }
        // 火力全开：每 3 tick 向前连续发射一道蓝色激光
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

        // 旋转激光圆盘：半径 10 格，每 10 tick 造成 3.5 点伤害
        Integer disc = SPIN_DISC.get(id);
        if (disc != null) {
            if (disc <= 0) {
                SPIN_DISC.remove(id);
                IronManFx.playSpinStop(sp);
            } else {
                SPIN_DISC.put(id, disc - 1);
                IronManFx.tickSpinDisc(sp.serverLevel(), sp.position(), SPIN_DISC_RADIUS, now);
                if ((SkillActions.SPIN_DISC_TICKS-disc+1) % SPIN_DISC_DAMAGE_INTERVAL == 0) {
                    double r = SPIN_DISC_RADIUS;
                    AABB area = new AABB(sp.getX() - r, sp.getY() - 4.0D, sp.getZ() - r,
                            sp.getX() + r, sp.getY() + 4.0D, sp.getZ() + r);
                    for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, area)) {
                        if (e == sp || !e.isAlive() || e.isSpectator()) continue;
                        if (AllyCheck.isFriendly(sp, e) || !sp.hasLineOfSight(e)) continue;
                        double dx = e.getX() - sp.getX(), dz = e.getZ() - sp.getZ();
                        if (dx * dx + dz * dz > r * r) continue;
                        // 高频低伤多段技能：清零无敌帧避免伤害被吞，绑定施法者归属并隔离手持武器分类标签
                        e.invulnerableTime = 0;
                        var pd = sp.getPersistentData();
                        net.minecraft.nbt.Tag prevCat = pd.get("pvp_skill_damage_cat");
                        if (prevCat != null) prevCat = prevCat.copy();
                        pd.putString("pvp_skill_damage_cat", "none");
                        try {
                            e.hurt(e.damageSources().indirectMagic(sp, sp), SPIN_DISC_DAMAGE);
                        } finally {
                            if (prevCat == null) pd.remove("pvp_skill_damage_cat");
                            else pd.put("pvp_skill_damage_cat", prevCat);
                        }
                    }
                }
            }
        }
    }

    // 玩家退出/死亡/切维度统一由 IronManArmor.cleanup -> stop -> deactivateTransformed 清理，
    // 不再单独监听 PlayerLoggedOutEvent，避免与 IronManArmor.stop 重复执行导致跳过同步。
}
