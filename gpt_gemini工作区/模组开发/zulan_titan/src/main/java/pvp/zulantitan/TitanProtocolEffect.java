package pvp.zulantitan;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import pvp.zulantitan.config.ZulanConfig;
import pvp.zulantitan.entity.ZulanAnimationState;
import pvp.zulantitan.entity.ZulanAnimationState.AdaptiveArmorTracker;
import pvp.zulantitan.entity.ZulanAnimationState.DamageCategory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 击杀野生祖蓝泰坦后全队获得的 120 秒推进增益「泰坦协议」：
 * - 移速 +10%、攻速 +10%；
 * - 迷你自适应装甲：同类连续受击每层 +6% 减伤，上限 3 层 = 18%（切换伤害类型或 5 秒脱战复位）；
 * - 阵亡自动失效，不会滚成永久无法反制的雪球。
 */
public final class TitanProtocolEffect extends MobEffect {
    private static final String SPEED_UUID = "9c64b7e2-2b91-4d5e-90b5-8f57d4a1b001";
    private static final String ASPD_UUID = "9c64b7e2-2b91-4d5e-90b5-8f57d4a1b002";

    private static final Map<UUID, AdaptiveArmorTracker> PLAYER_TRACKERS = new ConcurrentHashMap<>();

    public TitanProtocolEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x16B8FF);
        this.addAttributeModifier(
            Attributes.MOVEMENT_SPEED,
            SPEED_UUID,
            0.10D,
            AttributeModifier.Operation.MULTIPLY_TOTAL
        );
        this.addAttributeModifier(
            Attributes.ATTACK_SPEED,
            ASPD_UUID,
            0.10D,
            AttributeModifier.Operation.MULTIPLY_TOTAL
        );
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 10 == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) {
            DustParticleOptions cyan = new DustParticleOptions(new Vector3f(0.08F, 0.84F, 1.0F), 0.95F);
            double a = (entity.tickCount * 0.45) % (Math.PI * 2.0);
            entity.level().addParticle(
                cyan,
                entity.getX() + Math.cos(a) * 0.65,
                entity.getY() + 1.05,
                entity.getZ() + Math.sin(a) * 0.65,
                0, 0.02, 0
            );
        }
    }

    public static void clearTracker(UUID uuid) {
        PLAYER_TRACKERS.remove(uuid);
    }

    @Mod.EventBusSubscriber(modid = ZulanTitanMod.MOD_ID)
    public static final class CombatHooks {
        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide) return;
            if (!victim.hasEffect(ZulanTitanMod.TITAN_PROTOCOL_EFFECT.get())) {
                PLAYER_TRACKERS.remove(victim.getUUID());
                return;
            }
            if (event.getAmount() <= 0.0F) return;

            AdaptiveArmorTracker tracker = PLAYER_TRACKERS.computeIfAbsent(victim.getUUID(), k -> new AdaptiveArmorTracker());
            DamageCategory cat = ZulanAnimationState.classifyDamage(event.getSource());
            double perStack = ZulanConfig.PROTOCOL_ADAPTIVE_PER_STACK.get();
            int maxStacks = ZulanConfig.PROTOCOL_ADAPTIVE_MAX_STACKS.get();
            int decayTicks = ZulanConfig.PROTOCOL_ADAPTIVE_DECAY_TICKS.get();
            AdaptiveArmorTracker.Result res = tracker.onDamage(cat, victim.level().getGameTime(), perStack, maxStacks, decayTicks);
            if (res.damageMultiplier() < 0.999F) {
                event.setAmount(event.getAmount() * res.damageMultiplier());
            }
        }
    }
}
