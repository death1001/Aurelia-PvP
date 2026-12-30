package battleblockguard;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("battleblockguard")
public final class Guard {
    private static final ForgeConfigSpec.BooleanValue ENABLED;
    private static final ForgeConfigSpec SPEC;
    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        ENABLED = builder.define("disableBlockBreakingInBattleMode", true);
        SPEC = builder.build();
    }
    public Guard() {
        GuardNet.register();
        ModLoadingContext.get().registerConfig(FMLEnvironment.dist.isClient()
            ? ModConfig.Type.CLIENT : ModConfig.Type.COMMON, SPEC);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Guard::click);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Guard::breaking);
    }
    public static boolean blocks(Player player) {
        return (!SPEC.isLoaded() || ENABLED.get()) && BattleMode.isBattleMode(player);
    }
    private static void click(LeftClickBlock event) {
        if (blocks(event.getEntity())) event.setCanceled(true);
    }
    private static void breaking(BlockEvent.BreakEvent event) {
        if (blocks(event.getPlayer())) event.setCanceled(true);
    }
}

