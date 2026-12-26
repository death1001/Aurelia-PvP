package pvp.taotie;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 魔武饕餮专属技能音效注册表（CC0 1.0 实录素材，由 tools/vfx/taotie/fetch_sounds.py + gen_sounds.py 经 FFmpeg 分层混音）。 */
public final class TaotieSounds {
    private TaotieSounds() {}

    public static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, TaotieMod.MOD_ID);

    public static final RegistryObject<SoundEvent> AWAKEN = reg("awaken");
    public static final RegistryObject<SoundEvent> DEVOUR_CHANNEL = reg("devour_channel");
    public static final RegistryObject<SoundEvent> CLAW_Z_DASH = reg("claw_z_dash");
    public static final RegistryObject<SoundEvent> CLAW_X_CAST = reg("claw_x_cast");
    public static final RegistryObject<SoundEvent> CLAW_X_HIT = reg("claw_x_hit");
    public static final RegistryObject<SoundEvent> CLAW_C_START = reg("claw_c_start");
    public static final RegistryObject<SoundEvent> CLAW_C_SLASH = reg("claw_c_slash");
    public static final RegistryObject<SoundEvent> CLAW_C_SLAM = reg("claw_c_slam");
    public static final RegistryObject<SoundEvent> SKILL_V_DEVOUR = reg("skill_v_devour");
    public static final RegistryObject<SoundEvent> SKILL_B_STEP = reg("skill_b_step");
    public static final RegistryObject<SoundEvent> SKILL_R_HARVEST = reg("skill_r_harvest");
    public static final RegistryObject<SoundEvent> DEVOUR_COMPLETE = reg("devour_complete");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
            new ResourceLocation(TaotieMod.MOD_ID, name)));
    }
}
