package pvp.captainamerica.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.captainamerica.AllyCheck;
import pvp.captainamerica.CaptainAmericaMod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 美国队长身体格斗技（V/B/R，经 ClassSkillsAPI 接管，无盾也可释放）：
 *  - V 奔袭擒抱：突进 6 格 + 命中僵直 1s + 14 点钝击伤害（大型 BOSS 免疫僵直）；
 *  - B 格斗卸力：0.6s 正面近战反制窗口，反弹部分伤害 + 击退 + 减速；未受击返还一半冷却；
 *  - R 集结号令：12 格内可见友方 10s 移速/攻击/减伤增益，敌方轻微震退。
 * 所有伤害绑定施法者并过滤友方，冷却由服务端 NBT 裁定。
 */
@Mod.EventBusSubscriber(modid = CaptainAmericaMod.MODID)
public final class BodySkills {
    public static final int RUSH_DISTANCE = 6;
    public static final float RUSH_DAMAGE = 14.0F;
    public static final int PARRY_WINDOW_TICKS = 12;
    public static final int RALLY_RADIUS = 12;
    public static final int RALLY_TICKS = 10 * 20;

    private static final Map<UUID, Long> PARRY_WINDOW = new HashMap<>();
    private static final Map<UUID, Boolean> PARRY_HIT = new HashMap<>();

    private BodySkills() {}

    public static void execute(ServerPlayer p, String action) {
        long now = p.level().getGameTime();
        if (Resonance.blocked(p) || !CaptainAmericaAbilities.isTransformed(p) || SkillCooldowns.remaining(p, action, now) > 0) return;
        switch (action) {
            case "rush" -> {
                if (!rush(p)) return;
                SkillCooldowns.use(p, action, now);
                p.displayClientMessage(Component.literal("§b【奔袭擒抱】盾牌/肩撞突进，撞击敌人！"), true);
            }
            case "parry" -> {
                if (PARRY_WINDOW.containsKey(p.getUUID())) return;
                PARRY_WINDOW.put(p.getUUID(), now + PARRY_WINDOW_TICKS);
                PARRY_HIT.put(p.getUUID(), false);
                SkillCooldowns.use(p, action, now);
                CaptainAmericaFx.playParryStart(p);
                p.displayClientMessage(Component.literal("§b【格斗卸力】正面防反 0.6 秒，成功后飞盾获得共鸣！"), true);
            }
            case "rally" -> {
                rally(p);
                Resonance.prime(p);
                SkillCooldowns.use(p, action, now);
                p.displayClientMessage(Component.literal("§6【集结号令】友军获得 10 秒攻防增益 · 飞盾共鸣已就绪！"), true);
            }
            default -> { }
        }
    }

    /** 水平突进 6 格：沿途检测脚/身/头三层方块，抬头不会飞向天空、也不会钻入矮缝卡头。 */
    private static boolean rush(ServerPlayer p) {
        Vec3 view = p.getViewVector(1.0F);
        Vec3 look = new Vec3(view.x, 0.0D, view.z);
        if (look.lengthSqr() < 1.0E-6D) {
            float rad = p.getYRot() * (float) Math.PI / 180.0F;
            look = new Vec3(-net.minecraft.util.Mth.sin(rad), 0.0D, net.minecraft.util.Mth.cos(rad));
        } else {
            look = look.normalize();
        }
        Vec3 start = p.position();
        double reach = 0;
        for (double d = 0.25D; d <= RUSH_DISTANCE; d += 0.25D) {
            Vec3 at = start.add(look.scale(d));
            AABB next=p.getBoundingBox().move(at.subtract(start));
            if(!p.level().noCollision(p,next) || !p.level().getWorldBorder().isWithinBounds(next)) break;
            reach = d;
        }
        if (reach < 0.5D) {
            p.displayClientMessage(Component.literal("§c前方障碍物阻挡，无法突进！"), true);
            return false;
        }
        Vec3 end = start.add(look.scale(reach));
        AABB path = new AABB(start, end).inflate(1.0D);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, path)) {
            if (e == p || !e.isAlive() || AllyCheck.isFriendly(p, e)) continue;
            Vec3 mid=e.getBoundingBox().getCenter(), a=start.add(0,p.getBbHeight()*.55,0), b=end.add(0,p.getBbHeight()*.55,0);
            AABB hull=e.getBoundingBox().inflate(.75D,.25D,.75D);
            if(!hull.contains(a)&&hull.clip(a,b).isEmpty()) continue;
            if(!Resonance.visible(p,a,mid) || !hurtBodySkill(p,e,RUSH_DAMAGE)) continue;
            // 大型 BOSS / 铁傀儡仅受伤害，免疫僵直
            boolean large = e.getBbWidth() > 1.4D || e.getMaxHealth() > 100.0F;
            if (!large) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 4));
        }
        p.connection.teleport(end.x,end.y,end.z,p.getYRot(),p.getXRot());
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
        p.hurtMarked = true;
        p.resetFallDistance();
        CaptainAmericaFx.playRush(p.serverLevel(), p, start, end);
        return true;
    }

    /** 12 格球形友方增益 + 敌方轻震退。 */
    private static void rally(ServerPlayer p) {
        Vec3 c = p.position();
        CaptainAmericaFx.playRally(p.serverLevel(), p, c, RALLY_RADIUS);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(c, c).inflate(RALLY_RADIUS))) {
            if (e == p || !e.isAlive() || e.isSpectator() || e.distanceToSqr(p)>RALLY_RADIUS*RALLY_RADIUS || !p.hasLineOfSight(e)) continue;
            if (AllyCheck.isFriendly(p, e)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RALLY_TICKS, 0));
                e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, RALLY_TICKS, 0));
                e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RALLY_TICKS, 0));
                CaptainAmericaFx.playRallyBuffTarget(p.serverLevel(), e);
            } else {
                Vec3 diff = e.position().subtract(c);
                Vec3 away = new Vec3(diff.x, 0.0D, diff.z).normalize();
                e.setDeltaMovement(e.getDeltaMovement().add(away.scale(0.35D)));
                e.hurtMarked = true;
            }
        }
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RALLY_TICKS, 0));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, RALLY_TICKS, 0));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RALLY_TICKS, 0));
    }

    /** 近战反制：只拦截近战实体伤害，不拦截箭矢/爆炸。 */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent evt) {
        if (!(evt.getEntity() instanceof ServerPlayer p)) return;
        if (!PARRY_WINDOW.containsKey(p.getUUID())) return;
        var src = evt.getSource();
        boolean projectile = src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile;
        boolean explosion = src.getMsgId().startsWith("explosion");
        if (explosion || projectile || !(src.getDirectEntity() instanceof LivingEntity attacker)) return;
        if (attacker == p || AllyCheck.isFriendly(p,attacker) || evt.getAmount()<=0 || p.level().getGameTime()>=PARRY_WINDOW.get(p.getUUID()) || !Resonance.inFront(p,attacker) || !p.hasLineOfSight(attacker) || Resonance.protectedSource(src)) return;
        PARRY_WINDOW.remove(p.getUUID()); // consume BEFORE reflecting; two captains cannot recurse
        PARRY_HIT.remove(p.getUUID());
        float incoming=evt.getAmount();
        evt.setAmount(incoming*.20F);
        Resonance.prime(p);
        CaptainAmericaFx.playParryCounter(p.serverLevel(),p,p.position(),attacker.position());
        if(!hurtBodySkill(p,attacker,8F+Math.min(6F,incoming*.35F))) return;
        Vec3 diff = attacker.position().subtract(p.position());
        Vec3 away = new Vec3(diff.x, 0.0D, diff.z).normalize();
        attacker.setDeltaMovement(away.scale(0.55D).add(0, 0.2D, 0));
        attacker.hurtMarked = true;
        attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));

    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent evt) {
        if (evt.phase != TickEvent.Phase.END || evt.player.level().isClientSide) return;
        if (!(evt.player instanceof ServerPlayer p)) return;
        UUID id = p.getUUID();
        Long until = PARRY_WINDOW.get(id);
        if (until == null) return;
        long now = p.level().getGameTime();
        if (now >= until) {
            PARRY_WINDOW.remove(id);
            CaptainAmericaFx.playParryEnd(p);
            if (!Boolean.TRUE.equals(PARRY_HIT.remove(id))) {
                SkillCooldowns.refundHalf(p, "parry", now); // 未受击返还一半冷却
                CaptainAmericaAbilities.syncClassSkills(p); // 同步职业栏 B 技能倒计时
            }
        }
    }

    private static final String SKILL_DAMAGE_CAT = "pvp_skill_damage_cat";

    private static boolean hurtBodySkill(ServerPlayer p, LivingEntity target, float amount) {
        var data = p.getPersistentData();
        net.minecraft.nbt.Tag before = data.get(SKILL_DAMAGE_CAT);
        if (before != null) before = before.copy();
        data.putString(SKILL_DAMAGE_CAT, "none");
        try {
            return target.hurt(target.damageSources().playerAttack(p), amount);
        } finally {
            if (before == null) data.remove(SKILL_DAMAGE_CAT);
            else data.put(SKILL_DAMAGE_CAT, before);
        }
    }

    static void cancelParry(ServerPlayer p) {
        PARRY_WINDOW.remove(p.getUUID()); PARRY_HIT.remove(p.getUUID());
    }
    public static void clear(ServerPlayer p) {
        PARRY_WINDOW.remove(p.getUUID());
        PARRY_HIT.remove(p.getUUID()); Resonance.clear(p);
    }
}
