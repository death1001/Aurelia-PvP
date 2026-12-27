package pvp.infinitygauntlet;

import java.lang.reflect.Method;
import java.util.UUID;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/** Explicit game teams, vanilla scoreboard or optional FTB Teams; unknown FTB relation is never hostile or friendly. */
final class Teams {
    private static final boolean FTB=ModList.get().isLoaded("ftbteams");
    private static final String[] TAGS={"al_t1","al_t2","al_t3","al_t4"};
    private record Api(Method api,Method loaded,Method manager,Method same){}
    private static boolean warned;
    private static Api bind(){
        if(!FTB)return null;
        try{
            Method api=Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
            Class<?> t=api.getReturnType();Method mgr=t.getMethod("getManager");
            return new Api(api,t.getMethod("isManagerLoaded"),mgr,mgr.getReturnType().getMethod("arePlayersInSameTeam",UUID.class,UUID.class));
        }catch(ReflectiveOperationException|LinkageError e){warn(e);return null;}
    }
    private static void warn(Throwable e){if(!warned){warned=true;LogUtils.getLogger().warn("Unknown FTB team relation; protecting player targets",e);}}
    private static final Api API=bind();
    static int relation(ServerPlayer a,ServerPlayer b){
        if(a==b||a.isAlliedTo(b)||b.isAlliedTo(a))return 1;
        for(String tag:TAGS)if(a.getTags().contains(tag)&&b.getTags().contains(tag))return 1;
        if(!FTB)return -1;
        if(API==null)return 0;
        try{Object api=API.api.invoke(null);
            if(!(boolean)API.loaded.invoke(api))return 0;
            return (boolean)API.same.invoke(API.manager.invoke(api),a.getUUID(),b.getUUID())?1:-1;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){warn(e);return 0;}
    }
    static boolean ally(ServerPlayer a,ServerPlayer b){
        return a.level()==b.level()&&a.isAlive()&&b.isAlive()&&!b.isSpectator()
            &&BattleBridge.scope(a)>=0&&BattleBridge.scope(a)==BattleBridge.scope(b)&&relation(a,b)==1;
    }
    static boolean enemy(ServerPlayer a,LivingEntity e){
        if(e==a||e.level()!=a.level()||!e.isAlive()||e.isRemoved()||e.isSpectator()||e.isInvulnerable()
            ||a.isAlliedTo(e)||e.isAlliedTo(a))return false;
        if(Snap.training(a))return e.getTags().contains("aurelia_training_dummy")
            && e.getPersistentData().hasUUID("trainer") && a.getUUID().equals(e.getPersistentData().getUUID("trainer"));
        if(e instanceof ServerPlayer b)return BattleBridge.scope(a)>=0 && BattleBridge.scope(a)==BattleBridge.scope(b)
            && !b.getAbilities().invulnerable && a.server.isPvpAllowed() && a.canHarmPlayer(b) && relation(a,b)==-1;
        if(e instanceof Player)return false;
        if(e instanceof OwnableEntity pet && pet.getOwnerUUID()!=null){
            if(a.getUUID().equals(pet.getOwnerUUID()))return false;
            var owner=a.server.getPlayerList().getPlayer(pet.getOwnerUUID());
            return owner!=null && enemy(a,owner);
        }
        return !(e instanceof ArmorStand);
    }
    private Teams(){}
}
