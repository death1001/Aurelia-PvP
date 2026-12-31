package pvp.damagepop;
import pvp.pvpbattle.CombatReadability;
import net.minecraft.resources.ResourceLocation;

/** Loaded only when PvPBattle exposes the required optional API. */
final class PvpBattleBridge {
    private static final ResourceLocation ID=new ResourceLocation("damagepop","display");
    static String weapon(net.minecraft.world.damagesource.DamageSource src,net.minecraft.world.entity.LivingEntity victim,net.minecraft.server.level.ServerPlayer owner){
        try{return pvp.pvpbattle.MatchSources.weapon(src,victim,owner);}catch(NoClassDefFoundError|NoSuchMethodError ignored){return null;}
    }
    static boolean active(){return CombatReadability.settlementActive(ID);}
    static void install(DamageTrackerEvents tracker){
        if(CombatReadability.API_VERSION!=1||!CombatReadability.capabilities().contains("settlement-v1"))return;
        tracker.exactSettlement(CombatReadability.subscribeSettled(ID,
            s->tracker.settled(s.target(),s.source(),s.health(),s.absorption(),s.skill(),true,s.owner())));
    }
}

