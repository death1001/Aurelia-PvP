package pvp.zulantitan.client;

import mod.chloeprime.aaaparticles.api.common.AAALevel;
import mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import pvp.zulantitan.ZulanTitanMod;

/**
 * 软依赖 AAA Particles 2.2.3 (Effekseer 1.70e) 桥接器。
 *
 * 坐标约定：
 * - 本模组全部 .efkmodel 均以 Effekseer 原生坐标系 (+X 右, +Y 上, +Z 前) 导出；
 * - AAA Particles 的 rotationFromForward 会额外施加 -PI/2 X 轴俯仰（适用于 +Y 朝前模型），
 *   因此这里显式按 (+Z 前, +Y 上) 计算绕 Y 轴偏航角，确保地面法阵/震波 100% 水平贴地且前向锥体绝不翻转。
 */
public final class ZulanAaaBridge {
    private static final boolean LOADED = ModList.get().isLoaded("aaa_particles");
    private static final boolean TAOTIE_HANDLES_FABULOUS = ModList.get().isLoaded("taotie");
    private static boolean fabulousNeedsComposite = false;

    private ZulanAaaBridge() {}

    public static boolean available() {
        return LOADED;
    }

    public static boolean shouldHandleFabulousFix() {
        return LOADED && !TAOTIE_HANDLES_FABULOUS;
    }

    public static void markFabulousNeedsComposite() {
        fabulousNeedsComposite = true;
    }

    public static boolean consumeFabulousNeedsComposite() {
        if (!fabulousNeedsComposite) return false;
        fabulousNeedsComposite = false;
        return true;
    }

    public static boolean spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float rollRad, float scale) {
        if (!LOADED || level == null) return false;
        Impl.spawn(level, effectName, pos, forward, rollRad, scale);
        return true;
    }

    private static final class Impl {
        private static void spawn(Level level, String effectName, Vec3 pos, Vec3 forward, float rollRad, float scale) {
            ParticleEmitterInfo info = ParticleEmitterInfo.create(
                level, new ResourceLocation(ZulanTitanMod.MOD_ID, effectName)
            ).position(pos).scale(scale);

            if (forward != null && forward.horizontalDistanceSqr() > 1.0e-5) {
                Vec3 n = forward.normalize();
                float yaw = (float) Math.atan2(n.x, n.z);
                // 仅当存在明显垂直俯仰且非地面类特效时施加 pitch，地面环始终保持 X=0 绝对水平贴地
                boolean isGroundEffect = effectName.contains("ground_")
                    || effectName.contains("gravity_")
                    || effectName.contains("overload_")
                    || effectName.contains("wake_")
                    || effectName.contains("death_")
                    || effectName.contains("adaptive_");
                float pitch = isGroundEffect ? 0.0F : (float) Math.asin(-Math.max(-1.0, Math.min(1.0, n.y)));
                info.rotation(pitch, yaw, rollRad);
            } else if (Math.abs(rollRad) > 1.0e-4F) {
                info.rotation(0.0F, 0.0F, rollRad);
            }
            AAALevel.addParticle(level, true, info);
        }
    }
}
