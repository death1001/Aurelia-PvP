package pvp.aureliacurios;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;
import pvp.classskills.ClassSkillCastEvent;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.core.PvpCombatUtil;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Aurelia-PvP 全部 20 件双阶饰品的统一服务端战斗、地图与联动处理器。
 */
public final class CurioCombatHandler {

    // ===== 瞬态属性固定 UUID（确保穿脱/刷新安全不叠加） =====
    private static final UUID MOD_TIMESAND_SPEED = uuid("timesand_speed");
    private static final UUID MOD_STARVAULT_SPEED = uuid("starvault_speed");
    private static final UUID MOD_STARVAULT_ASPD = uuid("starvault_aspd");
    private static final UUID MOD_WINDRIDER_SPEED = uuid("windrider_speed");
    private static final UUID MOD_ENGINE_SPEED = uuid("engine_speed");
    private static final UUID MOD_PHANTOM_SPEED = uuid("phantom_speed");
    private static final UUID MOD_BOUNTY_SPEED = uuid("bounty_speed");
    private static final UUID MOD_CONCORD_RES = uuid("concord_res");
    private static final UUID MOD_MORPH_RES = uuid("morph_res");
    private static final UUID MOD_MORPH_SPEED = uuid("morph_speed");
    private static final UUID MOD_STONES_CRIT = uuid("stones_crit");

    private static final String ATTR_CRIT_CHANCE = "playerstats:crit_chance";
    private static final String ATTR_RESISTANCE = "puffish_attributes:resistance";

    private static final Set<String> MORPH_NAMESPACES = Set.of(
        "ironman", "spiderman", "joker", "captainamerica", "witherstorm"
    );
    private static final Set<String> TACTICAL_SCROLLS = Set.of(
        "pvpbattle:teleport_scroll",
        "pvpbattle:binding_scroll",
        "pvpbattle:demon_scroll",
        "pvpbattle:revival_scroll"
    );

    // ===== 防重入锁 =====
    private static final ThreadLocal<Boolean> INTERNAL_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final ThreadLocal<Boolean> REDUCING_EFFECT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    // ===== 玩家运行时状态与冷却表（均基于主世界 gameTime） =====
    private static final class PlayerState {
        // 冷却时间戳（nextReadyTick）
        long bloodhuntCd;
        long thunderCd;
        long astralEchoCd;
        long shieldbreakerCd;
        long mirrorCd;
        long purityResistCd;
        long heartlockCd;
        long windriderCd;
        long meteorCd;
        long purifierHealCd;
        long engineHitCd;
        long engineScrollCd;
        long phantomCd;
        long concordHealCd;
        long morphKillCd;

        // 定时/窗口状态
        long vanillaCritTick;
        UUID vanillaCritTarget;

        int thunderStacks;
        long thunderLastHitTick;

        long astralEchoUntil;
        String astralEchoExcludeSkill = "";

        final Map<UUID, HitCounter> flameHits = new HashMap<>();
        final Map<UUID, Long> flameTargetCd = new HashMap<>();

        long lastStormHurtTick;
        long engineBuffUntil;
        long phantomInvulUntil;
        long lastCombatTick;

        // 瞬态移速/攻速到期时间戳
        long timesandSpeedUntil;
        long starvaultBuffUntil;
        long windriderSpeedUntil;
        long engineSpeedUntil;
        long phantomSpeedUntil;

        // 周期调度
        long nextShadowScanTick;
        long nextStarvaultPulseTick;
        long nextConcordRegenTick;
    }

    private static final class HitCounter {
        int count;
        long lastTick;
    }

    private static final Map<UUID, PlayerState> STATES = new HashMap<>();

    // 反射缓存（可选，失败自动降级）
    private static Field classSkillsCooldownsField;
    private static boolean classSkillsFieldChecked;
    private static EntityDataAccessor<Integer> grappleOwnerAccessor;
    private static boolean grappleFieldChecked;

    private static UUID uuid(String key) {
        return UUID.nameUUIDFromBytes(("aureliacurios:mod:" + key).getBytes(StandardCharsets.UTF_8));
    }

    // Keep live cooldown timestamps separate from transient practice buffs and hit counters.
    private static final Map<UUID, PlayerState> PRACTICE = new HashMap<>();
    private static final net.minecraft.resources.ResourceLocation TRAINING =
        net.minecraft.resources.ResourceLocation.parse("aurelia:training_ground");
    private static PlayerState state(ServerPlayer player) {
        return (TRAINING.equals(player.level().dimension().location()) ? PRACTICE : STATES)
            .computeIfAbsent(player.getUUID(), k -> new PlayerState());
    }
    @SubscribeEvent
    public void changedWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp &&
                (TRAINING.equals(event.getFrom().location()) || TRAINING.equals(event.getTo().location())))
            clearTraining(sp);
    }
    public static void clearTraining(ServerPlayer sp) {
        PRACTICE.remove(sp.getUUID());
        clearModifiers(sp);
    }

    private static long now(ServerPlayer sp) {
        return sp.server.overworld().getGameTime();
    }

    // ==================== Curios 佩戴查询工具 ====================
    public static boolean hasCurio(LivingEntity entity, Item item) {
        if (entity == null || item == null) return false;
        return CuriosApi.getCuriosInventory(entity)
            .map(handler -> handler.isEquipped(item))
            .orElse(false);
    }

    public static Optional<ItemStack> findCurioStack(LivingEntity entity, Item item) {
        if (entity == null || item == null) return Optional.empty();
        return CuriosApi.getCuriosInventory(entity)
            .map(handler -> handler.findFirstCurio(item).map(SlotResult::stack))
            .orElse(Optional.empty());
    }

    private static boolean isEnemyPlayer(ServerPlayer attacker, LivingEntity target) {
        if (attacker == null || !(target instanceof ServerPlayer sp)) return false;
        if (!sp.isAlive() || sp.isSpectator() || sp.isCreative()) return false;
        if (sp.getUUID().equals(attacker.getUUID())) return false;
        return !PvpCombatUtil.areAllies(attacker, sp);
    }

    private static boolean isEnemyLiving(ServerPlayer attacker, LivingEntity target) {
        if (attacker == null || target == null || !target.isAlive() || target.isSpectator()) return false;
        if (target == attacker) return false;
        if (target instanceof ServerPlayer sp && sp.isCreative()) return false;
        return !PvpCombatUtil.areAllies(attacker, target);
    }

    private static ServerPlayer resolveAttackingPlayer(DamageSource source) {
        if (source == null) return null;
        Entity actual = source.getEntity();
        if (actual instanceof ServerPlayer sp) return sp;
        Entity resolved = PvpCombatUtil.resolveOwner(actual != null ? actual : source.getDirectEntity());
        return resolved instanceof ServerPlayer sp ? sp : null;
    }

    private static boolean isStormDamage(ServerPlayer victim, DamageSource source) {
        return source != null && source.is(DamageTypes.FELL_OUT_OF_WORLD) && victim.getY() > -60.0;
    }

    private static boolean isPlayerMorphed(ServerPlayer sp) {
        for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.CHEST, EquipmentSlot.HEAD }) {
            ItemStack stack = sp.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
                if (id != null && MORPH_NAMESPACES.contains(id.getNamespace())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int countDistinctInfinityStones(ServerPlayer sp) {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ItemStack s = sp.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
            if (id != null && "infinitygauntlet".equals(id.getNamespace()) && id.getPath().endsWith("_stone")) {
                seen.add(id.getPath());
                if (seen.size() >= 6) break;
            }
        }
        return seen.size();
    }

    private static float readSkillTreeCdrFraction(ServerPlayer player) {
        int totalPct = 0;
        for (String t : player.getTags()) {
            if (t.startsWith("pvp_cdr_")) {
                String rest = t.substring("pvp_cdr_".length());
                int u = rest.indexOf('_');
                String num = u >= 0 ? rest.substring(0, u) : rest;
                try {
                    int v = Integer.parseInt(num);
                    if (v > 0) totalPct += v;
                } catch (NumberFormatException ignored) {}
            }
        }
        return Math.min(0.35f, totalPct / 100.0f);
    }

    private static void applyTransientAttr(ServerPlayer sp, Attribute attr, UUID id, String name, double value, AttributeModifier.Operation op) {
        if (sp == null || attr == null) return;
        AttributeInstance inst = sp.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(id);
        if (existing != null && Math.abs(existing.getAmount() - value) < 1e-6 && existing.getOperation() == op) {
            return;
        }
        inst.removeModifier(id);
        inst.addTransientModifier(new AttributeModifier(id, name, value, op));
    }

    private static void removeAttr(ServerPlayer sp, Attribute attr, UUID id) {
        if (sp == null || attr == null) return;
        AttributeInstance inst = sp.getAttribute(attr);
        if (inst != null && inst.getModifier(id) != null) {
            inst.removeModifier(id);
        }
    }

    private static Attribute lookupAttr(String idStr) {
        ResourceLocation rl = ResourceLocation.tryParse(idStr);
        return rl != null ? ForgeRegistries.ATTRIBUTES.getValue(rl) : null;
    }

    // ==================== 1. 职业主动技能施放联动（时砂手镯 / 星律回响镯） ====================
    @SubscribeEvent
    public void onClassSkillCast(ClassSkillCastEvent event) {
        ServerPlayer sp = event.getPlayer();
        if (sp == null || !sp.isAlive()) return;
        long t = now(sp);
        PlayerState st = state(sp);

        boolean hasTimesand = hasCurio(sp, CurioItems.TIMESAND_BRACELET.get());
        boolean hasAstral = hasCurio(sp, CurioItems.ASTRAL_ECHO_BRACELET.get());
        if (!hasTimesand && !hasAstral) return;

        // 1) 精准冷却缩减（与技能树 pvp_cdr_* 共同遵守 35% 硬上限）
        float bonusCdr = hasTimesand ? 0.12f : 0.10f;
        float treeCdr = readSkillTreeCdrFraction(sp);
        float totalCdr = Math.min(0.35f, treeCdr + bonusCdr);
        if (totalCdr > treeCdr && event.getCooldownTicks() > 0) {
            double ratio = (1.0 - totalCdr) / Math.max(0.01, 1.0 - treeCdr);
            int adjusted = Math.max(20, (int) Math.round(event.getCooldownTicks() * ratio));
            event.setCooldownTicks(adjusted);
        }

        // 2) 时砂手镯：施放职业主动技能后 2.5s 移速 +10%
        if (hasTimesand) {
            applyTransientAttr(sp, Attributes.MOVEMENT_SPEED, MOD_TIMESAND_SPEED, "AureliaCurio:timesand_spd", 0.10, AttributeModifier.Operation.MULTIPLY_BASE);
            st.timesandSpeedUntil = t + 50;
            sp.serverLevel().sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 0.9, sp.getZ(), 10, 0.35, 0.4, 0.35, 0.08);
        }

        // 3) 星律回响镯：施放职业主动后开启 4s 星爆回响窗口
        if (hasAstral) {
            st.astralEchoUntil = t + 80;
            st.astralEchoExcludeSkill = event.getSkillNodeId() == null ? "" : event.getSkillNodeId();
            sp.serverLevel().sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.1, sp.getZ(), 12, 0.4, 0.4, 0.4, 0.04);
        }
    }

    @SuppressWarnings("unchecked")
    private static void reduceOtherSkillCooldownsFixed(ServerPlayer sp, String excludeSkillId, int reduceTicks) {
        try {
            if (!classSkillsFieldChecked) {
                classSkillsFieldChecked = true;
                Field f = ClassSkillsMod.class.getDeclaredField("COOLDOWNS");
                f.setAccessible(true);
                classSkillsCooldownsField = f;
            }
            if (classSkillsCooldownsField != null) {
                Map<UUID, Map<String, long[]>> all = (Map<UUID, Map<String, long[]>>) classSkillsCooldownsField.get(null);
                Map<String, long[]> cdMap = all.get(sp.getUUID());
                if (cdMap != null && !cdMap.isEmpty()) {
                    long cur = sp.serverLevel().getGameTime();
                    boolean changed = false;
                    for (Map.Entry<String, long[]> en : cdMap.entrySet()) {
                        if (en.getKey().equals(excludeSkillId)) continue;
                        long[] cd = en.getValue();
                        if (cd != null && cd.length >= 1 && cd[0] > cur) {
                            cd[0] = Math.max(cur, cd[0] - reduceTicks);
                            changed = true;
                        }
                    }
                    if (changed) {
                        ClassSkillsMod.syncPlayer(sp);
                    }
                }
                return;
            }
        } catch (Throwable ignored) {}
        // 降级调用公共接口
        ClassSkillsMod.reduceOtherCooldowns(sp, excludeSkillId, 0.12f);
    }

    // ==================== 2. 原版跳劈暴击捕捉（供追猎血戒） ====================
    @SubscribeEvent
    public void onVanillaCriticalHit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        boolean isCrit = event.getResult() == Event.Result.ALLOW
            || (event.getResult() == Event.Result.DEFAULT && event.isVanillaCritical());
        if (!isCrit || !(event.getTarget() instanceof LivingEntity target)) return;
        PlayerState st = state(sp);
        st.vanillaCritTick = now(sp);
        st.vanillaCritTarget = target.getUUID();
    }

    // ==================== 3. 幽影替身符 1 秒短暂无敌拦截 ====================
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (isStormDamage(victim, event.getSource())) return;
        PlayerState st = state(victim);
        if (st.phantomInvulUntil > now(victim)) {
            event.setCanceled(true);
        }
    }

    // ==================== 4. 伤害前修正（星律回响 / 碎盾指虎 / 避矢银徽 / 净界抗毒 / 魔导引擎 / 猩红赏金） ====================
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0f) return;
        if (Boolean.TRUE.equals(INTERNAL_DAMAGE.get())) return;
        LivingEntity target = event.getEntity();
        if (target == null || target.level().isClientSide()) return;

        DamageSource source = event.getSource();
        float amount = event.getAmount();
        boolean modified = false;

        // ----- A. 受击方：大逃杀缩圈真伤减免（净界抗毒腰带） -----
        if (target instanceof ServerPlayer victim && isStormDamage(victim, source)) {
            if (hasCurio(victim, CurioItems.PURIFIER_BELT.get())) {
                amount *= 0.70f;
                modified = true;
                state(victim).lastStormHurtTick = now(victim);
            }
            if (modified) event.setAmount(Math.max(0f, amount));
            return;
        }

        ServerPlayer attacker = resolveAttackingPlayer(source);

        // 记录双方交战时间（供同心契印脱战判定）
        if (attacker != null && target instanceof ServerPlayer victim && !attacker.getUUID().equals(victim.getUUID())) {
            long t = now(victim);
            state(attacker).lastCombatTick = t;
            state(victim).lastCombatTick = t;
        }

        // ----- B. 攻击方饰品增益 -----
        if (attacker != null && isEnemyPlayer(attacker, target)) {
            long t = now(attacker);
            PlayerState ast = state(attacker);

            // B1. 猩红赏金符：每层 +3% 全伤（最多 5 层 = +15%）
            Optional<ItemStack> bountyStack = findCurioStack(attacker, CurioItems.CRIMSON_BOUNTY_CHARM.get());
            if (bountyStack.isPresent() && bountyStack.get().hasTag()) {
                int stacks = Math.min(5, Math.max(0, bountyStack.get().getTag().getInt("AureliaBountyStacks")));
                if (stacks > 0) {
                    amount *= (1.0f + stacks * 0.03f);
                    modified = true;
                }
            }

            // B2. 星律回响镯：施放职业技后 4s 内下一次命中 +20%（上限 +3.0）并缩减其余技能 1.5s 冷却
            if (ast.astralEchoUntil >= t && t >= ast.astralEchoCd && hasCurio(attacker, CurioItems.ASTRAL_ECHO_BRACELET.get())) {
                float bonus = Math.min(3.0f, amount * 0.20f);
                amount += bonus;
                modified = true;
                ast.astralEchoUntil = 0;
                ast.astralEchoCd = t + 200; // 10s CD
                reduceOtherSkillCooldownsFixed(attacker, ast.astralEchoExcludeSkill, 30);
                ServerLevel lvl = attacker.serverLevel();
                lvl.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 1.0, target.getZ(), 18, 0.45, 0.45, 0.45, 0.12);
                lvl.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.35f);
            }

            // B3. 魔导引擎腰带：勾爪摆荡后 2.5s 内下一次命中 +15%（上限 +3.0）
            if (ast.engineBuffUntil >= t && t >= ast.engineHitCd && hasCurio(attacker, CurioItems.ARCANE_ENGINE_BELT.get())) {
                float bonus = Math.min(3.0f, amount * 0.15f);
                amount += bonus;
                modified = true;
                ast.engineBuffUntil = 0;
                ast.engineHitCd = t + 160; // 8s CD
                ServerLevel lvl = attacker.serverLevel();
                lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), 20, 0.35, 0.4, 0.35, 0.15);
                lvl.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.85f, 1.4f);
            }

            // B4. 碎盾指虎：攻击带有吸收黄心护盾的目标 +30% 伤害并额外削减 2.0 护盾
            if (target.getAbsorptionAmount() > 0.05f && t >= ast.shieldbreakerCd && hasCurio(attacker, CurioItems.SHIELDBREAKER_KNUCKLES.get())) {
                amount *= 1.30f;
                modified = true;
                ast.shieldbreakerCd = t + 80; // 4s CD
                target.setAbsorptionAmount(Math.max(0.0f, target.getAbsorptionAmount() - 2.0f));
                ServerLevel lvl = attacker.serverLevel();
                lvl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.1, target.getZ(), 18, 0.4, 0.45, 0.4, 0.2);
                lvl.playSound(null, target.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.95f, 1.25f);
            }
        }

        // ----- C. 防守方：避矢银徽（16 格以上远程/投射物额外减免 15%） -----
        if (target instanceof ServerPlayer victim && attacker != null && isEnemyPlayer(attacker, victim)) {
            if (hasCurio(victim, CurioItems.ARROWWARD_BROOCH.get())) {
                boolean isRanged = (source.getDirectEntity() instanceof Projectile) || victim.distanceToSqr(attacker) >= 256.0;
                if (isRanged && victim.distanceToSqr(attacker) >= 256.0) {
                    amount *= 0.85f;
                    modified = true;
                    ServerLevel lvl = victim.serverLevel();
                    lvl.sendParticles(ParticleTypes.GLOW, victim.getX(), victim.getY() + 1.1, victim.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
                    lvl.playSound(null, victim.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.35f, 1.85f);
                }
            }
        }

        if (modified) {
            event.setAmount(Math.max(0f, amount));
        }
    }

    // ==================== 5. 净伤害结算后触发（追猎血戒 / 雷鸣裁决戒 / 炽链拳套 / 苍镜护心徽 / 绝境心锁链） ====================
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0f) return;
        if (Boolean.TRUE.equals(INTERNAL_DAMAGE.get())) return;
        LivingEntity target = event.getEntity();
        if (target == null || target.level().isClientSide()) return;

        DamageSource source = event.getSource();
        float netDamage = event.getAmount();
        ServerPlayer attacker = resolveAttackingPlayer(source);

        // ----- A. 攻击方命中触发 -----
        if (attacker != null && isEnemyPlayer(attacker, target)) {
            long t = now(attacker);
            PlayerState ast = state(attacker);
            ServerLevel lvl = attacker.serverLevel();

            // A1. 追猎血戒：暴击命中（原版跳劈暴击或 playerstats RPG 暴击）触发 2s 缓慢 I + 回血 1.5
            if (t >= ast.bloodhuntCd && hasCurio(attacker, CurioItems.BLOODHUNT_RING.get())) {
                boolean vanillaCrit = (ast.vanillaCritTick == t && target.getUUID().equals(ast.vanillaCritTarget));
                boolean rpgCrit = false;
                var pd = attacker.getPersistentData();
                if (pd.contains("pvp_last_crit_tick") && pd.getLong("pvp_last_crit_tick") == t) {
                    String markedTarget = pd.getString("pvp_last_crit_target");
                    rpgCrit = markedTarget.isEmpty() || markedTarget.equals(target.getUUID().toString());
                }
                if (vanillaCrit || rpgCrit) {
                    ast.bloodhuntCd = t + 100; // 5s CD
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, true, true));
                    attacker.heal(1.5f);
                    lvl.sendParticles(new DustParticleOptions(new Vector3f(0.92f, 0.10f, 0.22f), 1.25f),
                        target.getX(), target.getY() + 1.0, target.getZ(), 18, 0.4, 0.45, 0.4, 0.05);
                    lvl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85f, 1.35f);
                }
            }

            // A2. 雷鸣裁决戒：每第 4 次命中敌方玩家引落视觉雷霆 + 4.0 魔法追伤（上限目标当前血量 25%，CD 8s）
            if (hasCurio(attacker, CurioItems.THUNDER_VERDICT_RING.get())) {
                if (t - ast.thunderLastHitTick > 160) {
                    ast.thunderStacks = 0;
                }
                ast.thunderLastHitTick = t;
                ast.thunderStacks++;
                if (ast.thunderStacks >= 4 && t >= ast.thunderCd) {
                    ast.thunderStacks = 0;
                    ast.thunderCd = t + 160; // 8s CD
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(lvl);
                    if (bolt != null) {
                        bolt.moveTo(target.getX(), target.getY(), target.getZ());
                        bolt.setVisualOnly(true);
                        lvl.addFreshEntity(bolt);
                    }
                    float postHp = Math.max(1.0f, target.getHealth() - netDamage);
                    float bonusDmg = Math.min(4.0f, Math.max(0.5f, postHp * 0.25f));
                    dealInternalDamage(target, lvl.damageSources().indirectMagic(attacker, attacker), bonusDmg);
                    lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), 24, 0.5, 0.8, 0.5, 0.2);
                }
            }

            // A3. 炽链拳套：6s 内连续命中同一目标 3 次引爆炽炎挑飞 + 3s 灼烧 + 1.5s 虚弱 I（单目标 CD 14s）
            if (hasCurio(attacker, CurioItems.FLAMECHAIN_GAUNTLETS.get())) {
                UUID tid = target.getUUID();
                long readyAt = ast.flameTargetCd.getOrDefault(tid, 0L);
                if (t >= readyAt) {
                    HitCounter hc = ast.flameHits.computeIfAbsent(tid, k -> new HitCounter());
                    if (t - hc.lastTick > 120) {
                        hc.count = 0;
                    }
                    hc.lastTick = t;
                    hc.count++;
                    if (hc.count >= 3) {
                        hc.count = 0;
                        ast.flameTargetCd.put(tid, t + 280); // 14s per-target CD
                        Vec3 curV = target.getDeltaMovement();
                        target.setDeltaMovement(curV.x, Math.max(curV.y, 0.36), curV.z);
                        target.hurtMarked = true;
                        target.setSecondsOnFire(3);
                        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, false, true, true));
                        lvl.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + 0.9, target.getZ(), 26, 0.5, 0.4, 0.5, 0.12);
                        lvl.playSound(null, target.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9f, 1.15f);
                    }
                }
            }
        }

        // ----- B. 受击方触发（苍镜护心徽 / 绝境心锁链） -----
        if (target instanceof ServerPlayer victim && !isStormDamage(victim, source)) {
            long t = now(victim);
            PlayerState vst = state(victim);
            ServerLevel lvl = victim.serverLevel();

            // B1. 苍镜护心徽：单次受敌方玩家 ≥10 点净伤，反弹 30%（上限 4.5）魔法伤并震退 4 格内敌方
            if (netDamage >= 10.0f && attacker != null && isEnemyPlayer(attacker, victim)
                && t >= vst.mirrorCd && hasCurio(victim, CurioItems.AZURE_MIRROR_EMBLEM.get())) {
                vst.mirrorCd = t + 320; // 16s CD
                float reflect = Math.min(4.5f, netDamage * 0.30f);
                dealInternalDamage(attacker, lvl.damageSources().indirectMagic(victim, victim), reflect);

                // 震退 4 格内所有敌方
                AABB box = victim.getBoundingBox().inflate(4.0);
                for (LivingEntity near : lvl.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isEnemyLiving(victim, near)) continue;
                    Vec3 diff = near.position().subtract(victim.position());
                    Vec3 dir = new Vec3(diff.x, 0.0, diff.z);
                    if (dir.lengthSqr() < 1e-4) dir = new Vec3(1, 0, 0);
                    dir = dir.normalize();
                    near.setDeltaMovement(dir.x * 1.05, 0.35, dir.z * 1.05);
                    near.hurtMarked = true;
                }
                for (int i = 0; i < 24; i++) {
                    double ang = i * Math.PI * 2.0 / 24.0;
                    lvl.sendParticles(new DustParticleOptions(new Vector3f(0.18f, 0.78f, 0.98f), 1.3f),
                        victim.getX() + Math.cos(ang) * 2.2, victim.getY() + 1.0, victim.getZ() + Math.sin(ang) * 2.2,
                        2, 0.1, 0.15, 0.1, 0.02);
                }
                lvl.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.15f, 0.85f);
                victim.displayClientMessage(Component.literal(String.format("§b[苍镜护心徽] §f触发反震，反弹 §e%.1f §f魔法伤害！", reflect)), true);
            }

            // B2. 绝境心锁链：受击后生命跌破 35%（且未致死）瞬间触发护盾 + 速度 II + 净化减速/失明/黑暗
            float remainHp = victim.getHealth() - netDamage;
            if (remainHp > 0.0f && remainHp / victim.getMaxHealth() <= 0.35f
                && t >= vst.heartlockCd && hasCurio(victim, CurioItems.DESPERATION_HEARTLOCK.get())) {
                vst.heartlockCd = t + 900; // 45s CD
                PvpCombatUtil.grantTimedShield(victim, 6.0f, 100, null);
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, false, true, true));
                victim.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                victim.removeEffect(MobEffects.BLINDNESS);
                victim.removeEffect(MobEffects.DARKNESS);
                lvl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, victim.getX(), victim.getY() + 1.0, victim.getZ(), 26, 0.5, 0.7, 0.5, 0.15);
                lvl.playSound(null, victim.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.9f, 1.35f);
                victim.displayClientMessage(Component.literal("§6[绝境心锁链] §f触发金色护幕：+6 护盾、速度 II 并净化减益！"), true);
            }
        }
    }

    private static void dealInternalDamage(LivingEntity target, DamageSource src, float amount) {
        if (target == null || !target.isAlive() || amount <= 0f) return;
        INTERNAL_DAMAGE.set(Boolean.TRUE);
        try {
            int prevInvul = target.invulnerableTime;
            target.invulnerableTime = 0;
            target.hurt(src, amount);
            target.invulnerableTime = prevInvul;
        } finally {
            INTERNAL_DAMAGE.set(Boolean.FALSE);
        }
    }

    // ==================== 6. 死亡拦截与击杀成长（幽影替身符 / 猩红赏金符 / 超维变身核） ====================
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (victim.level().isClientSide()) return;

        DamageSource source = event.getSource();
        long t = now(victim);
        PlayerState vst = state(victim);
        ServerLevel lvl = victim.serverLevel();

        // A. 幽影替身符：抵挡致死伤（不抵挡缩圈真伤），CD 90s
        if (!isStormDamage(victim, source) && t >= vst.phantomCd && hasCurio(victim, CurioItems.PHANTOM_DECOY_CHARM.get())) {
            event.setCanceled(true);
            vst.phantomCd = t + 1800; // 90s CD
            vst.phantomInvulUntil = t + 20; // 1s 无敌
            victim.setHealth(2.0f);
            victim.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 50, 0, false, false, true));
            applyTransientAttr(victim, Attributes.MOVEMENT_SPEED, MOD_PHANTOM_SPEED, "AureliaCurio:phantom_spd", 0.40, AttributeModifier.Operation.MULTIPLY_BASE);
            vst.phantomSpeedUntil = t + 50; // 2.5s

            lvl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, victim.getX(), victim.getY() + 0.9, victim.getZ(), 32, 0.7, 0.7, 0.7, 0.06);
            lvl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, victim.getX(), victim.getY() + 1.0, victim.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
            lvl.playSound(null, victim.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.1f, 0.85f);
            victim.displayClientMessage(Component.literal("§6[幽影替身符] §f已发动幽影蝉蜕，隐身疾速脱战！"), true);
            return;
        }

        // B. 阵亡时清零佩戴者的猩红赏金层数与临时窗口
        findCurioStack(victim, CurioItems.CRIMSON_BOUNTY_CHARM.get()).ifPresent(stack -> {
            if (stack.hasTag() && stack.getTag().contains("AureliaBountyStacks")) {
                stack.getTag().putInt("AureliaBountyStacks", 0);
            }
        });
        vst.thunderStacks = 0;
        vst.astralEchoUntil = 0;
        vst.engineBuffUntil = 0;
        vst.flameHits.clear();

        // C. 击杀方奖励（猩红赏金符叠层 & 超维变身核变身击杀）
        ServerPlayer killer = resolveAttackingPlayer(source);
        if (killer != null && isEnemyPlayer(killer, victim)) {
            long kt = now(killer);
            PlayerState kst = state(killer);

            // C1. 猩红赏金符：每击杀 +1 层（最高 5 层）
            findCurioStack(killer, CurioItems.CRIMSON_BOUNTY_CHARM.get()).ifPresent(stack -> {
                int cur = stack.getOrCreateTag().getInt("AureliaBountyStacks");
                int next = Math.min(5, cur + 1);
                stack.getOrCreateTag().putInt("AureliaBountyStacks", next);
                killer.serverLevel().sendParticles(new DustParticleOptions(new Vector3f(0.95f, 0.08f, 0.15f), 1.35f),
                    killer.getX(), killer.getY() + 1.0, killer.getZ(), 22, 0.5, 0.6, 0.5, 0.08);
                killer.serverLevel().playSound(null, killer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.3f);
                killer.displayClientMessage(Component.literal(
                    String.format("§c[猩红赏金符] §f击杀叠层至 §e%d / 5 §7(全伤 +%d%%，移速 +%d%%)", next, next * 3, next * 2)
                ), true);
            });

            // C2. 超维变身核：变身期间击杀获 4s 力量 I + 4 点护盾（CD 12s）
            if (kt >= kst.morphKillCd && hasCurio(killer, CurioItems.HYPER_MORPH_CORE.get()) && isPlayerMorphed(killer)) {
                kst.morphKillCd = kt + 240; // 12s CD
                killer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0, false, true, true));
                PvpCombatUtil.grantTimedShield(killer, 4.0f, 80, null);
                killer.serverLevel().sendParticles(ParticleTypes.DRAGON_BREATH, killer.getX(), killer.getY() + 1.0, killer.getZ(), 24, 0.5, 0.6, 0.5, 0.08);
                killer.serverLevel().playSound(null, killer.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85f, 1.35f);
                killer.displayClientMessage(Component.literal("§6[超维变身核] §f变身共振爆发：力量 I + 4 点护盾！"), true);
            }
        }
    }

    // ==================== 7. 状态免疫与负面时长缩减（星穹王冠 / 清净吊坠） ====================
    @SubscribeEvent
    public void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        MobEffect eff = event.getEffectInstance().getEffect();
        if (eff == MobEffects.BLINDNESS || eff == MobEffects.DARKNESS || eff == MobEffects.CONFUSION) {
            if (hasCurio(sp, CurioItems.STARVAULT_CROWN.get())) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    @SubscribeEvent
    public void onEffectAdded(MobEffectEvent.Added event) {
        if (Boolean.TRUE.equals(REDUCING_EFFECT.get())) return;
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) return;
        if (!hasCurio(sp, CurioItems.PURITY_PENDANT.get())) return;

        MobEffectInstance inst = event.getEffectInstance();
        if (inst == null) return;
        MobEffect eff = inst.getEffect();
        if (eff.getCategory() != MobEffectCategory.HARMFUL) return;

        long t = now(sp);
        PlayerState st = state(sp);

        // 受重控/致盲时自动给 2s 抗性提升 I（CD 15s）
        boolean isHeavyControl = eff == MobEffects.BLINDNESS || eff == MobEffects.DARKNESS
            || (eff == MobEffects.MOVEMENT_SLOWDOWN && inst.getAmplifier() >= 1);
        if (isHeavyControl && t >= st.purityResistCd) {
            st.purityResistCd = t + 300; // 15s CD
            sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0, false, true, true));
            sp.serverLevel().sendParticles(ParticleTypes.WAX_OFF, sp.getX(), sp.getY() + 1.1, sp.getZ(), 14, 0.4, 0.5, 0.4, 0.06);
        }

        // 缩短常见有害状态时长 35%（跳过极短或无限效果）
        int dur = inst.getDuration();
        if (dur > 20 && dur < 12000 && (
            eff == MobEffects.MOVEMENT_SLOWDOWN || eff == MobEffects.WEAKNESS ||
            eff == MobEffects.POISON || eff == MobEffects.WITHER ||
            eff == MobEffects.BLINDNESS || eff == MobEffects.DARKNESS ||
            eff == MobEffects.DIG_SLOWDOWN || eff == MobEffects.CONFUSION)) {
            int reduced = Math.max(10, (int) Math.round(dur * 0.65));
            MobEffectInstance shorter = new MobEffectInstance(
                eff, reduced, inst.getAmplifier(), inst.isAmbient(), inst.isVisible(), inst.showIcon()
            );
            REDUCING_EFFECT.set(Boolean.TRUE);
            try {
                sp.removeEffect(eff);
                sp.addEffect(shorter);
            } finally {
                REDUCING_EFFECT.set(Boolean.FALSE);
            }
        }
    }

    // ==================== 8. 高空坠落与立体机动（乘风滑翔披风 / 陨星战披） ====================
    @SubscribeEvent
    public void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) return;
        float dist = event.getDistance();
        long t = now(sp);
        PlayerState st = state(sp);
        ServerLevel lvl = sp.serverLevel();

        // A. 乘风滑翔披风：摔伤 -50%，≥5 格落地给 3s 移速 +22% + 跳跃提升 I（CD 10s）
        if (hasCurio(sp, CurioItems.WINDRIDER_CAPE.get())) {
            event.setDamageMultiplier(event.getDamageMultiplier() * 0.50f);
            if (dist >= 5.0f && t >= st.windriderCd) {
                st.windriderCd = t + 200; // 10s CD
                applyTransientAttr(sp, Attributes.MOVEMENT_SPEED, MOD_WINDRIDER_SPEED, "AureliaCurio:windrider_spd", 0.22, AttributeModifier.Operation.MULTIPLY_BASE);
                st.windriderSpeedUntil = t + 60; // 3s
                sp.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, 0, false, true, true));
                lvl.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.2, sp.getZ(), 18, 0.6, 0.15, 0.6, 0.08);
                lvl.playSound(null, sp.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.65f, 1.45f);
            }
        }

        // B. 陨星战披：摔伤 -65%，≥8 格落地 5 格陨星冲击波（5.0~8.0 伤 + 浮空，CD 18s）
        if (hasCurio(sp, CurioItems.METEOR_WARCLOAK.get())) {
            event.setDamageMultiplier(event.getDamageMultiplier() * 0.35f);
            if (dist >= 8.0f && t >= st.meteorCd) {
                st.meteorCd = t + 360; // 18s CD
                float dmg = Math.min(8.0f, 5.0f + (dist - 8.0f) * 0.375f);
                AABB box = sp.getBoundingBox().inflate(5.0, 2.5, 5.0);
                int hits = 0;
                for (LivingEntity near : lvl.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isEnemyLiving(sp, near)) continue;
                    if (near.distanceToSqr(sp) > 25.0) continue;
                    dealInternalDamage(near, lvl.damageSources().playerAttack(sp), dmg);
                    Vec3 diff = near.position().subtract(sp.position());
                    Vec3 push = new Vec3(diff.x, 0.0, diff.z);
                    push = push.lengthSqr() > 1e-4 ? push.normalize() : Vec3.ZERO;
                    near.setDeltaMovement(push.x * 0.55, 0.52, push.z * 0.55);
                    near.hurtMarked = true;
                    hits++;
                }
                for (int i = 0; i < 32; i++) {
                    double ang = i * Math.PI * 2.0 / 32.0;
                    double r = 1.5 + (i % 4) * 1.05;
                    lvl.sendParticles(ParticleTypes.FLAME, sp.getX() + Math.cos(ang) * r, sp.getY() + 0.3, sp.getZ() + Math.sin(ang) * r, 2, 0.1, 0.15, 0.1, 0.04);
                    lvl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, sp.getX() + Math.cos(ang) * r, sp.getY() + 0.25, sp.getZ() + Math.sin(ang) * r, 1, 0.1, 0.1, 0.1, 0.03);
                }
                lvl.sendParticles(ParticleTypes.EXPLOSION, sp.getX(), sp.getY() + 0.4, sp.getZ(), 3, 0.8, 0.2, 0.8, 0.0);
                lvl.playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0f, 1.1f);
                if (hits > 0) {
                    sp.displayClientMessage(Component.literal(String.format("§6[陨星战披] §f天坠冲击命中 §e%d §f名敌方（%.1f 伤）！", hits, dmg)), true);
                }
            }
        }
    }

    // ==================== 9. 魔导机械勾爪 & 战术卷轴联动（魔导引擎腰带） ====================
    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity ent = event.getEntity();
        ResourceLocation typeId = ForgeRegistries.ENTITY_TYPES.getKey(ent.getType());
        if (typeId == null || !"arcanegrapple".equals(typeId.getNamespace()) || !"hook".equals(typeId.getPath())) {
            return;
        }
        // 避免刚发射 2 刻就被秒收的无效触发
        if (ent.tickCount < 4) return;
        try {
            if (!grappleFieldChecked) {
                grappleFieldChecked = true;
                Field f = ent.getClass().getField("OWNER");
                grappleOwnerAccessor = (EntityDataAccessor<Integer>) f.get(null);
            }
            if (grappleOwnerAccessor == null) return;
            int ownerId = ent.getEntityData().get(grappleOwnerAccessor);
            if (ownerId < 0) return;
            Entity owner = event.getLevel().getEntity(ownerId);
            if (!(owner instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!hasCurio(sp, CurioItems.ARCANE_ENGINE_BELT.get())) return;

            long t = now(sp);
            PlayerState st = state(sp);
            applyTransientAttr(sp, Attributes.MOVEMENT_SPEED, MOD_ENGINE_SPEED, "AureliaCurio:engine_spd", 0.20, AttributeModifier.Operation.MULTIPLY_BASE);
            st.engineSpeedUntil = t + 50; // 2.5s
            st.engineBuffUntil = t + 50;
            sp.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, sp.getX(), sp.getY() + 0.9, sp.getZ(), 14, 0.35, 0.4, 0.35, 0.12);
        } catch (Throwable ignored) {}
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !TACTICAL_SCROLLS.contains(id.toString())) return;
        if (!hasCurio(sp, CurioItems.ARCANE_ENGINE_BELT.get())) return;

        long t = now(sp);
        PlayerState st = state(sp);
        if (t >= st.engineScrollCd) {
            st.engineScrollCd = t + 200; // 10s CD
            sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0, false, true, true));
            sp.serverLevel().sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 1.0, sp.getZ(), 16, 0.45, 0.5, 0.45, 0.1);
        }
    }

    // ==================== 10. 玩家周期维护（雷达 / 王冠光环 / 同心契印 / 赏金移速 / 变身核 / 净界进圈 / 瞬态过期） ====================
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer sp) || sp.level().isClientSide()) return;
        if (!sp.isAlive() || sp.isSpectator()) return;

        long t = now(sp);
        PlayerState st = state(sp);

        // 1) 到期的瞬态属性清理（每 tick 检查，开销极低）
        if (st.timesandSpeedUntil > 0 && t >= st.timesandSpeedUntil) {
            st.timesandSpeedUntil = 0;
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_TIMESAND_SPEED);
        }
        if (st.windriderSpeedUntil > 0 && t >= st.windriderSpeedUntil) {
            st.windriderSpeedUntil = 0;
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_WINDRIDER_SPEED);
        }
        if (st.engineSpeedUntil > 0 && t >= st.engineSpeedUntil) {
            st.engineSpeedUntil = 0;
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_ENGINE_SPEED);
        }
        if (st.phantomSpeedUntil > 0 && t >= st.phantomSpeedUntil) {
            st.phantomSpeedUntil = 0;
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_PHANTOM_SPEED);
        }
        if (st.starvaultBuffUntil > 0 && t >= st.starvaultBuffUntil) {
            st.starvaultBuffUntil = 0;
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_STARVAULT_SPEED);
            removeAttr(sp, Attributes.ATTACK_SPEED, MOD_STARVAULT_ASPD);
        }

        // 每 10 ticks (0.5s) 执行一次常规巡检，确保 PvP 团战极低 CPU 占用
        if ((t + sp.getId()) % 10 != 0) return;
        ServerLevel lvl = sp.serverLevel();

        // 2) 净界抗毒腰带：吃毒后成功进入安全区回血 4.0（CD 20s）
        if (st.lastStormHurtTick > 0) {
            long delta = t - st.lastStormHurtTick;
            if (delta >= 35 && delta <= 140) {
                st.lastStormHurtTick = 0;
                if (t >= st.purifierHealCd && hasCurio(sp, CurioItems.PURIFIER_BELT.get())) {
                    st.purifierHealCd = t + 400; // 20s CD
                    sp.heal(4.0f);
                    lvl.sendParticles(ParticleTypes.HAPPY_VILLAGER, sp.getX(), sp.getY() + 1.0, sp.getZ(), 16, 0.45, 0.5, 0.45, 0.06);
                    lvl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55f, 1.5f);
                    sp.displayClientMessage(Component.literal("§a[净界抗毒腰带] §f已安全进圈，回复 4.0 点生命！"), true);
                }
            } else if (delta > 140) {
                st.lastStormHurtTick = 0;
            }
        }

        // 3) 猩红赏金符：动态移速与满层红焰微光
        Optional<ItemStack> bountyStack = findCurioStack(sp, CurioItems.CRIMSON_BOUNTY_CHARM.get());
        int bountyStacks = bountyStack.isPresent() && bountyStack.get().hasTag()
            ? Math.min(5, Math.max(0, bountyStack.get().getTag().getInt("AureliaBountyStacks")))
            : 0;
        if (bountyStacks > 0) {
            applyTransientAttr(sp, Attributes.MOVEMENT_SPEED, MOD_BOUNTY_SPEED, "AureliaCurio:bounty_spd", bountyStacks * 0.02, AttributeModifier.Operation.MULTIPLY_BASE);
            if (bountyStacks >= 5) {
                lvl.sendParticles(new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.18f), 1.0f),
                    sp.getX(), sp.getY() + 0.15, sp.getZ(), 4, 0.35, 0.08, 0.35, 0.01);
            }
        } else {
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_BOUNTY_SPEED);
        }

        // 4) 超维变身核：五大变身器共振 + 背包无限原石暴击共鸣
        Attribute critAttr = lookupAttr(ATTR_CRIT_CHANCE);
        Attribute resAttr = lookupAttr(ATTR_RESISTANCE);
        if (hasCurio(sp, CurioItems.HYPER_MORPH_CORE.get())) {
            if (isPlayerMorphed(sp)) {
                applyTransientAttr(sp, resAttr, MOD_MORPH_RES, "AureliaCurio:morph_res", 0.06, AttributeModifier.Operation.MULTIPLY_BASE);
                applyTransientAttr(sp, Attributes.MOVEMENT_SPEED, MOD_MORPH_SPEED, "AureliaCurio:morph_spd", 0.10, AttributeModifier.Operation.MULTIPLY_BASE);
            } else {
                removeAttr(sp, resAttr, MOD_MORPH_RES);
                removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_MORPH_SPEED);
            }
            int stones = countDistinctInfinityStones(sp);
            if (stones > 0) {
                applyTransientAttr(sp, critAttr, MOD_STONES_CRIT, "AureliaCurio:stones_crit", Math.min(0.09, stones * 0.015), AttributeModifier.Operation.ADDITION);
            } else {
                removeAttr(sp, critAttr, MOD_STONES_CRIT);
            }
        } else {
            removeAttr(sp, resAttr, MOD_MORPH_RES);
            removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_MORPH_SPEED);
            removeAttr(sp, critAttr, MOD_STONES_CRIT);
        }

        // 5) 窥影头环：每 6s 扫描 22 格内隐身/残血（≤40%）敌方玩家
        if (t >= st.nextShadowScanTick && hasCurio(sp, CurioItems.SHADOWSEER_CIRCLET.get())) {
            st.nextShadowScanTick = t + 120; // 6s
            int spotted = 0;
            for (ServerPlayer other : lvl.players()) {
                if (!isEnemyPlayer(sp, other)) continue;
                if (other.distanceToSqr(sp) > 22.0 * 22.0) continue;
                boolean lowHp = other.getMaxHealth() > 0 && (other.getHealth() / other.getMaxHealth() <= 0.40f);
                if (other.isInvisible() || lowHp) {
                    other.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, false, false, true));
                    spotted++;
                }
            }
            if (spotted > 0) {
                lvl.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.6, sp.getZ(), 10, 0.4, 0.25, 0.4, 0.04);
                sp.displayClientMessage(Component.literal("§d[窥影头环] §f侦测到 §e" + spotted + " §f名潜伏或残血敌方！"), true);
            }
        }

        // 6) 星穹王冠：常驻免盲兜底 + 每 12s 给 12 格内友方 4s 攻速 +10% & 移速 +8%
        if (hasCurio(sp, CurioItems.STARVAULT_CROWN.get())) {
            if (sp.hasEffect(MobEffects.BLINDNESS)) sp.removeEffect(MobEffects.BLINDNESS);
            if (sp.hasEffect(MobEffects.DARKNESS)) sp.removeEffect(MobEffects.DARKNESS);
            if (sp.hasEffect(MobEffects.CONFUSION)) sp.removeEffect(MobEffects.CONFUSION);

            if (t >= st.nextStarvaultPulseTick) {
                st.nextStarvaultPulseTick = t + 240; // 12s
                for (ServerPlayer ally : lvl.players()) {
                    if (!ally.isAlive() || ally.isSpectator()) continue;
                    if (!ally.getUUID().equals(sp.getUUID()) && !PvpCombatUtil.areAllies(sp, ally)) continue;
                    if (ally.distanceToSqr(sp) > 12.0 * 12.0) continue;
                    applyTransientAttr(ally, Attributes.MOVEMENT_SPEED, MOD_STARVAULT_SPEED, "AureliaCurio:starvault_spd", 0.08, AttributeModifier.Operation.MULTIPLY_BASE);
                    applyTransientAttr(ally, Attributes.ATTACK_SPEED, MOD_STARVAULT_ASPD, "AureliaCurio:starvault_aspd", 0.10, AttributeModifier.Operation.MULTIPLY_BASE);
                    state(ally).starvaultBuffUntil = t + 80; // 4s
                    lvl.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 2.0, ally.getZ(), 6, 0.35, 0.15, 0.35, 0.02);
                }
                lvl.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.45f);
            }
        }

        // 7) 同心契印：12 格内有存活队友 +4% 全免伤 & 脱战每 2s 回 1 血；10 格内队友 <30% 血圣光急救回 4 血（CD 25s）
        if (hasCurio(sp, CurioItems.CONCORD_SIGIL.get())) {
            boolean hasNearbyAlly = false;
            ServerPlayer urgentAlly = null;
            float lowestRatio = 0.30f;

            for (ServerPlayer other : lvl.players()) {
                if (!other.isAlive() || other.isSpectator() || other.getUUID().equals(sp.getUUID())) continue;
                if (!PvpCombatUtil.areAllies(sp, other)) continue;
                double d2 = other.distanceToSqr(sp);
                if (d2 <= 144.0) {
                    hasNearbyAlly = true;
                }
                if (d2 <= 100.0 && other.getMaxHealth() > 0) {
                    float ratio = other.getHealth() / other.getMaxHealth();
                    if (ratio < lowestRatio) {
                        lowestRatio = ratio;
                        urgentAlly = other;
                    }
                }
            }

            if (hasNearbyAlly) {
                applyTransientAttr(sp, resAttr, MOD_CONCORD_RES, "AureliaCurio:concord_res", 0.04, AttributeModifier.Operation.MULTIPLY_BASE);
                if (t - st.lastCombatTick >= 100 && t >= st.nextConcordRegenTick && sp.getHealth() < sp.getMaxHealth()) {
                    st.nextConcordRegenTick = t + 40; // 每 2s 回 1 血
                    sp.heal(1.0f);
                }
            } else {
                removeAttr(sp, resAttr, MOD_CONCORD_RES);
            }

            if (urgentAlly != null && t >= st.concordHealCd) {
                st.concordHealCd = t + 500; // 25s CD
                urgentAlly.heal(4.0f);
                spawnParticleBeam(lvl, sp.getEyePosition().add(0, -0.4, 0), urgentAlly.getEyePosition().add(0, -0.4, 0));
                lvl.playSound(null, urgentAlly.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.25f);
                sp.displayClientMessage(Component.literal("§d[同心契印] §f圣光连线已为队友 §e" + urgentAlly.getScoreboardName() + " §f回复 4.0 生命！"), true);
                urgentAlly.displayClientMessage(Component.literal("§d[同心契印] §f队友 §e" + sp.getScoreboardName() + " §f为你输送了 4.0 圣光治疗！"), true);
            }
        } else {
            removeAttr(sp, resAttr, MOD_CONCORD_RES);
        }
    }

    private static void spawnParticleBeam(ServerLevel lvl, Vec3 from, Vec3 to) {
        int steps = 16;
        for (int i = 0; i <= steps; i++) {
            double frac = i / (double) steps;
            double x = from.x + (to.x - from.x) * frac;
            double y = from.y + (to.y - from.y) * frac;
            double z = from.z + (to.z - from.z) * frac;
            lvl.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.35f), 1.15f), x, y, z, 2, 0.04, 0.04, 0.04, 0.0);
        }
    }

    // ==================== 11. 登出/清理动态属性，防残留 ====================
    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        clearTraining(sp);
    }

    private static void clearModifiers(ServerPlayer sp) {
        // 清理瞬态属性，保留 STATES 中的冷却时间戳以免重登刷冷却
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_TIMESAND_SPEED);
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_STARVAULT_SPEED);
        removeAttr(sp, Attributes.ATTACK_SPEED, MOD_STARVAULT_ASPD);
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_WINDRIDER_SPEED);
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_ENGINE_SPEED);
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_PHANTOM_SPEED);
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_BOUNTY_SPEED);
        removeAttr(sp, Attributes.MOVEMENT_SPEED, MOD_MORPH_SPEED);
        Attribute resAttr = lookupAttr(ATTR_RESISTANCE);
        Attribute critAttr = lookupAttr(ATTR_CRIT_CHANCE);
        removeAttr(sp, resAttr, MOD_CONCORD_RES);
        removeAttr(sp, resAttr, MOD_MORPH_RES);
        removeAttr(sp, critAttr, MOD_STONES_CRIT);
    }

    @SubscribeEvent
    public void onServerStopping(net.minecraftforge.event.server.ServerStoppingEvent event) {
        STATES.clear();
        PRACTICE.clear();
    }
}
