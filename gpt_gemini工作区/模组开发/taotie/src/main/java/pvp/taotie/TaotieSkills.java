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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.ClassSkillsAPI.OverrideLoadout;
import pvp.classskills.ClassSkillsAPI.OverrideSlot;
import pvp.classskills.core.PvpCombatUtil;

/**
 * 魔武饕餮 3 个职业技能（通过 ClassSkillsAPI 接管 V / B / R 槽位）：
 * - V (slot 0)：饕餮噬魂（12s）—— 前方 8.5m 扇形吞噬牵引 + 魔法伤害 + 60% 高额回血 + 1.5s 免控霸体
 * - B (slot 1)：噬影·夺步（18s）：选中敌人后绕至其身后，原位留下视觉替身
 * - R (slot 2)：天饥·夺势（45s）：吞噬 9 格内敌方临时战斗增益，转化为 6 秒属性
 */
public final class TaotieSkills {
    public static final int CD_V_TICKS = 240; // 12s
    public static final int CD_B_TICKS = 360; // 18s
    public static final int CD_R_TICKS = 900; // 45s

    private static final String KEY_CD_V = "taotie_cd_v";
    private static final String KEY_CD_B = "taotie_cd_b";
    private static final String KEY_CD_R = "taotie_cd_r";

    public final UUID token;
    public final ServerPlayer player;
    public ServerLevel level;

    // 吞噬成长状态（由 TaotieManager 驱动）
    public int devourStacks = 0;
    public boolean devourHolding = false;
    public int devourTicks = 0;
    public net.minecraft.resources.ResourceLocation devourItemId = null;

    private long harvestEnds;
    boolean ordinaryReturnBound;

    public TaotieSkills(ServerPlayer player) {
        this(player, UUID.randomUUID());
    }

    TaotieSkills(ServerPlayer player, UUID token) {
        this.token = token;
        this.player = player;
        this.level = player.serverLevel();
    }

    void inheritPaidCooldowns(ServerPlayer old) {
        for (String k : List.of(KEY_CD_V, KEY_CD_B, KEY_CD_R, ClawSkills.CD_Z, ClawSkills.CD_X, ClawSkills.CD_C)) {
            long paidUntil = old.getPersistentData().getLong(k);
            if (paidUntil > player.getPersistentData().getLong(k)) player.getPersistentData().putLong(k, paidUntil);
        }
    }

    private long now() {
        return player.serverLevel().getGameTime();
    }

    private int cd(String key) {
        return (int) Math.max(0L, player.getPersistentData().getLong(key) - now());
    }

    /** 注册/刷新覆盖到职业技能栏（V / B / R） */
    static void resetCooldowns(ServerPlayer p) {
        for (String key: List.of(KEY_CD_V,KEY_CD_B,KEY_CD_R,ClawSkills.CD_Z,ClawSkills.CD_X,ClawSkills.CD_C)) p.getPersistentData().remove(key);
    }
    public void sync() {
        ClassSkillsAPI.setOverride(player, new OverrideLoadout(TaotieMod.MOD_ID, List.of(
            new OverrideSlot("taotie:soul_devour", "饕餮噬魂", "taotie:textures/gui/skills/soul_devour.png", cd(KEY_CD_V), CD_V_TICKS),
            new OverrideSlot("taotie:shadow_step", "噬影·夺步", "taotie:textures/gui/skills/shadow_step.png", cd(KEY_CD_B), CD_B_TICKS),
            new OverrideSlot("taotie:heavenly_hunger", "天饥·夺势", "taotie:textures/gui/skills/heavenly_hunger.png", cd(KEY_CD_R), CD_R_TICKS)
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
                if (cd(KEY_CD_B) > 0 || p.isSpectator() || !ShadowHunger.shadow(p)) return;
                p.getPersistentData().putLong(KEY_CD_B, t + CD_B_TICKS);
            }
            case 2 -> {
                if (cd(KEY_CD_R) > 0 || p.isSpectator()) return;
                HungerRules.Harvest gain = ShadowHunger.harvest(p);
                if (gain.removed() == 0) return;
                TaotieStats.applyHarvest(p,gain.power());
                harvestEnds = t + HungerRules.BUFF_TICKS;
                TaotieNet.sendToTracking(p, new TaotieNet.HarvestAuraS2C(p.getId(), gain.power(), HungerRules.BUFF_TICKS));
                p.getPersistentData().putLong(KEY_CD_R, t + CD_R_TICKS);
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
        p.serverLevel().playSound(null, p.blockPosition(), TaotieSounds.SKILL_V_DEVOUR.get(), SoundSource.PLAYERS, 0.95F, 1.0F);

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

    public void tick() {
        if (harvestEnds != 0 && !HungerRules.active(now(),harvestEnds)) endHarvest();
    }

    void endHarvest() {
        boolean had = harvestEnds != 0L;
        TaotieStats.clearHarvest(player);
        harvestEnds = 0L;
        if (had) {
            TaotieNet.sendToTracking(player, new TaotieNet.HarvestAuraS2C(player.getId(), 0, 0));
        }
    }

    public void close() {
        endHarvest();
        devourHolding = false;
        devourTicks = 0;
        ClawSkills.clearPlayer(player);
    }
}
