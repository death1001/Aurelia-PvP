package pvp.taotie;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.classskills.core.PvpCombatUtil;

/**
 * 魔武饕餮 3 个职业技能（通过 ClassSkillsAPI 接管 V / B / R 槽位）：
 * - V (slot 0)：饕餮噬魂（12s）—— 前方 8.5m 扇形吞噬牵引 + 魔法伤害 + 60% 高额回血 + 1.5s 免控霸体
 * - B (slot 1)：魔躯焚狱（18s）—— 6s 炼狱魔躯：25% 减伤、免疫击退、+20% 移速、周围 4.5m 持续魔焰灼烧
 * - R (slot 2)：万兵归墟（45s）—— 6s 半径 9m 饕餮吞噬领域，每秒随吞噬层数成长的魔武混伤，结束坍缩引爆
 */
public final class TaotieSkills {
    public static final int CD_V_TICKS = 240; // 12s
    public static final int CD_B_TICKS = 360; // 18s
    public static final int CD_R_TICKS = 900; // 45s

    private static final String KEY_CD_V = "taotie_cd_v";
    private static final String KEY_CD_B = "taotie_cd_b";
    private static final String KEY_CD_R = "taotie_cd_r";

    public final UUID token = UUID.randomUUID();
    public final ServerPlayer player;
    public ServerLevel level;

    // 吞噬成长状态（由 TaotieManager 驱动）
    public int devourStacks = 0;
    public boolean devourHolding = false;
    public int devourTicks = 0;
    public net.minecraft.resources.ResourceLocation devourItemId = null;

    // B 技能：魔躯焚狱持续状态
    private long magmaBodyEndTick = 0L;
    private boolean magmaAttrApplied = false;

    // R 技能：万兵归墟领域状态
    private Vec3 domainCenter = null;
    private long domainEndTick = 0L;
    private int domainPulseTick = 0;

    public TaotieSkills(ServerPlayer player) {
        this.player = player;
        this.level = player.serverLevel();
    }

    private long now() {
        return player.serverLevel().getGameTime();
    }

    private int cd(String key) {
        return (int) Math.max(0L, player.getPersistentData().getLong(key) - now());
    }

    public boolean isMagmaBodyActive() {
        return now() < magmaBodyEndTick;
    }

    /** 注册/刷新覆盖到职业技能栏（V / B / R） */
    public void sync() {
        ClassSkillsAPI.setOverride(player, new OverrideLoadout(TaotieMod.MOD_ID, List.of(
            new OverrideSlot("taotie:soul_devour", "饕餮噬魂", "taotie:taotie_morpher", cd(KEY_CD_V), CD_V_TICKS),
            new OverrideSlot("taotie:magma_body", "魔躯焚狱", "taotie:taotie_chestplate", cd(KEY_CD_B), CD_B_TICKS),
            new OverrideSlot("taotie:abyss_domain", "万兵归墟", "taotie:inferno_claw", cd(KEY_CD_R), CD_R_TICKS)
        ), this::cast));
    }

    private void cast(ServerPlayer p, int slot) {
        if (!TaotieManager.valid(p, this)) return;
        long t = now();
        switch (slot) {
            case 0 -> {
                if (cd(KEY_CD_V) > 0) return;
                p.getPersistentData().putLong(KEY_CD_V, t + CD_V_TICKS);
                castSoulDevour(p);
            }
            case 1 -> {
                if (cd(KEY_CD_B) > 0) return;
                p.getPersistentData().putLong(KEY_CD_B, t + CD_B_TICKS);
                castMagmaBody(p);
            }
            case 2 -> {
                if (cd(KEY_CD_R) > 0) return;
                p.getPersistentData().putLong(KEY_CD_R, t + CD_R_TICKS);
                castAbyssDomain(p);
            }
            default -> { return; }
        }
        sync();
    }

    /** V · 饕餮噬魂：前方 8.5m 扇形牵引 + 魔法伤害 + 60% 吸血回复 + 1.5s 免控 */
    private void castSoulDevour(ServerPlayer p) {
        Vec3 origin = p.position().add(0, 1.0, 0);
        Vec3 look = p.getLookAngle().normalize();
        double range = 8.5D;
        float dmg = 9.0F + devourStacks * 0.25F;

        PvpCombatUtil.grantCcImmunity(p, 30);
        TaotieVfx.emit(p, TaotieVfx.SKILL_V_DEVOUR, origin, look, devourStacks);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.7F, 0.65F);

        AABB box = p.getBoundingBox().inflate(range);
        float totalHealed = 0F;
        for (LivingEntity target : p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive())) {
            if (PvpCombatUtil.areAllies(p, target)) continue;
            Vec3 toTarget = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin);
            double dist = toTarget.length();
            if (dist > range || dist < 0.05) continue;
            // 前方 130° 宽扇形（近身 2.5m 内全方向判定）
            if (dist > 2.5D && look.dot(toTarget.normalize()) < 0.42D) continue;

            // 强力牵引至饕餮身前 1.8m 处
            Vec3 pullDest = p.position().add(look.scale(1.8D));
            Vec3 pullVec = pullDest.subtract(target.position()).scale(0.55D);
            target.setDeltaMovement(pullVec.x, Math.max(0.18D, pullVec.y), pullVec.z);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, true, true));

            float beforeHp = target.getHealth();
            if (TaotieManager.dealTaotieDamage(p, target, true, dmg)) {
                float dealt = Math.max(2.0F, beforeHp - target.getHealth());
                totalHealed += dealt * 0.60F;
            }
        }
        if (totalHealed > 0F) {
            p.heal(Math.min(p.getMaxHealth() * 0.35F, totalHealed));
        }
    }

    /** B · 魔躯焚狱：6 秒魔躯霸体，25% 减伤 + 抗击退 + 20% 移速 + 周围灼烧 */
    private void castMagmaBody(ServerPlayer p) {
        magmaBodyEndTick = now() + 120; // 6s
        if (!magmaAttrApplied) {
            TaotieStats.setModifier(p, Attributes.MOVEMENT_SPEED, TaotieStats.MOD_MAGMA_SPEED, "taotie_magma_speed", 0.20D, AttributeModifier.Operation.MULTIPLY_BASE);
            TaotieStats.setModifier(p, Attributes.KNOCKBACK_RESISTANCE, TaotieStats.MOD_MAGMA_KB_RES, "taotie_magma_kb", 1.0D, AttributeModifier.Operation.ADDITION);
            magmaAttrApplied = true;
        }
        PvpCombatUtil.grantCcImmunity(p, 40);
        TaotieVfx.emit(p, TaotieVfx.SKILL_B_MAGMA_START, p.position().add(0, 1.0, 0), p.getLookAngle(), devourStacks);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.55F);
    }

    /** R · 万兵归墟：以自身为中心展开 6 秒、半径 9m 饕餮吞噬领域 */
    private void castAbyssDomain(ServerPlayer p) {
        domainCenter = p.position();
        domainEndTick = now() + 120; // 6s
        domainPulseTick = 0;
        TaotieVfx.emit(p, TaotieVfx.SKILL_R_DOMAIN_START, domainCenter, p.getLookAngle(), devourStacks);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 0.75F, 0.5F);
    }

    public void tick() {
        long t = now();

        // 1. 维护魔躯焚狱
        if (magmaAttrApplied) {
            if (t >= magmaBodyEndTick) {
                TaotieStats.removeModifier(player, Attributes.MOVEMENT_SPEED, TaotieStats.MOD_MAGMA_SPEED);
                TaotieStats.removeModifier(player, Attributes.KNOCKBACK_RESISTANCE, TaotieStats.MOD_MAGMA_KB_RES);
                magmaAttrApplied = false;
            } else if (t % 10 == 0) {
                // 每 0.5s 灼烧周围 4.5m 敌方
                float burnDmg = 3.0F + devourStacks * 0.10F;
                TaotieVfx.emit(player, TaotieVfx.SKILL_B_MAGMA_TICK, player.position().add(0, 0.8, 0), Vec3.ZERO, devourStacks);
                AABB burnBox = player.getBoundingBox().inflate(4.5D);
                for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class, burnBox, e -> e != player && e.isAlive())) {
                    if (PvpCombatUtil.areAllies(player, target)) continue;
                    if (target.distanceToSqr(player) <= 4.5D * 4.5D) {
                        target.setSecondsOnFire(2);
                        TaotieManager.dealTaotieDamage(player, target, true, burnDmg);
                    }
                }
            }
        }

        // 2. 维护万兵归墟领域
        if (domainCenter != null) {
            domainPulseTick++;
            double radius = 9.0D;
            if (t >= domainEndTick) {
                // 领域坍缩终结爆发
                float burstDmg = 14.0F + devourStacks * 0.40F;
                TaotieVfx.emit(player, TaotieVfx.SKILL_R_DOMAIN_BURST, domainCenter, Vec3.ZERO, devourStacks);
                player.serverLevel().playSound(null, domainCenter.x, domainCenter.y, domainCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2F, 0.65F);

                AABB box = new AABB(domainCenter, domainCenter).inflate(radius);
                for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
                    if (PvpCombatUtil.areAllies(player, target)) continue;
                    if (target.position().distanceToSqr(domainCenter) <= radius * radius) {
                        Vec3 pull = domainCenter.subtract(target.position()).normalize().scale(0.6D);
                        target.setDeltaMovement(pull.x, 0.35D, pull.z);
                        target.hurtMarked = true;
                        target.invulnerableTime = 0;
                        TaotieManager.dealTaotieDamage(player, target, true, burstDmg);
                    }
                }
                domainCenter = null;
            } else if (domainPulseTick % 20 == 0) {
                // 每秒一次领域魔武混合镇压脉冲
                float physPulse = 3.5F + devourStacks * 0.10F;
                float magicPulse = 3.5F + devourStacks * 0.10F;
                TaotieVfx.emit(player, TaotieVfx.SKILL_R_DOMAIN_TICK, domainCenter, Vec3.ZERO, devourStacks);

                AABB box = new AABB(domainCenter, domainCenter).inflate(radius);
                for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
                    if (PvpCombatUtil.areAllies(player, target)) continue;
                    if (target.position().distanceToSqr(domainCenter) <= radius * radius) {
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1, false, true, true));
                        TaotieManager.dealTaotieDamage(player, target, false, physPulse);
                        target.invulnerableTime = 0;
                        TaotieManager.dealTaotieDamage(player, target, true, magicPulse);
                    }
                }
            }
        }
    }

    public void close() {
        if (magmaAttrApplied) {
            TaotieStats.removeModifier(player, Attributes.MOVEMENT_SPEED, TaotieStats.MOD_MAGMA_SPEED);
            TaotieStats.removeModifier(player, Attributes.KNOCKBACK_RESISTANCE, TaotieStats.MOD_MAGMA_KB_RES);
            magmaAttrApplied = false;
        }
        domainCenter = null;
        devourHolding = false;
        devourTicks = 0;
        ClawSkills.clearPlayer(player);
    }
}
