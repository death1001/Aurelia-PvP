package pvp.aureliacurios;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(AureliaCuriosMod.MOD_ID)
public final class AureliaCuriosMod {
    public static final String MOD_ID = "aureliacurios";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public AureliaCuriosMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        CurioItems.register(modBus);
        MinecraftForge.EVENT_BUS.register(new CurioCombatHandler());
        LOGGER.info("Aurelia PvP Curios initialized (20 dual-tier Curios registered).");
    }
}
