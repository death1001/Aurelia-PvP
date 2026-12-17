package pvp.damagepop;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(DamagePopMod.MOD_ID)
public final class DamagePopMod {
    public static final String MOD_ID = "damagepop";

    public DamagePopMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DamagePopConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, DamagePopConfig.CLIENT_SPEC);
        DamagePopNetwork.register();
        MinecraftForge.EVENT_BUS.register(new DamageTrackerEvents());
    }
}
