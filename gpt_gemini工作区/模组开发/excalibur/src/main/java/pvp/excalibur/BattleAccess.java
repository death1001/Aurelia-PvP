package pvp.excalibur;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Standalone server policy. No match, lobby, map, dimension whitelist or Epic Fight mode dependency. */
public final class BattleAccess {
    private static final String CATEGORY="pvp_skill_damage_cat";
    private static final String[] TEAM_TAGS={"al_t1","al_t2","al_t3","al_t4"};
    private BattleAccess(){}
    public static boolean canCast(ServerPlayer p){
        return p!=null && p.server.isSameThread() && p.isAlive() && !p.isRemoved() && !p.isSpectator();
    }
    /** A deployed PvP-disabled server can still use all three spells on monsters. */
    public static boolean target(ServerPlayer caster,LivingEntity e){
        if(!canCast(caster)||e==null||e.level()!=caster.level()||!e.isAlive()||e.isRemoved()
            ||e.isSpectator()||e.getUUID().equals(caster.getUUID())||e.isInvulnerable()
            ||caster.isAlliedTo(e)||e.isAlliedTo(caster))return false;
        if(e instanceof OwnableEntity pet && pet.getOwnerUUID()!=null){
            if(caster.getUUID().equals(pet.getOwnerUUID()))return false;
            var owner=caster.server.getPlayerList().getPlayer(pet.getOwnerUUID());
            return owner!=null && target(caster,owner);
        }
        if(e instanceof ServerPlayer foe){
            if(foe.getAbilities().invulnerable||!caster.server.isPvpAllowed()||!caster.canHarmPlayer(foe))return false;
            for(String tag:TEAM_TAGS)if(caster.getTags().contains(tag)&&foe.getTags().contains(tag))return false;
            return Ftb.opponents(caster.getUUID(),foe.getUUID());
        }
        if(e instanceof Player)return false;
        return !(e instanceof ArmorStand);
    }
    /** Optional adapter. Unavailable team data only protects player targets, never disables PvE. */
    private static final class Ftb {
        static final boolean present=ModList.get().isLoaded("ftbteams");
        static final AtomicBoolean warned=new AtomicBoolean();
        record Api(Method api,Method loaded,Method manager,Method same){}
        static final Api hook=bind();
        static void warn(Throwable e){if(warned.compareAndSet(false,true))
            LogUtils.getLogger().warn("FTB team status unavailable; protecting player targets, PvE unaffected",e);}
        static Api bind(){
            if(!present)return null;
            try{
                Method api=Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                Class<?> t=api.getReturnType();Method mgr=t.getMethod("getManager");
                return new Api(api,t.getMethod("isManagerLoaded"),mgr,mgr.getReturnType().getMethod("arePlayersInSameTeam",UUID.class,UUID.class));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException e){warn(e);return null;}
        }
        static boolean opponents(UUID a,UUID b){
            if(!present)return true;if(hook==null)return false;
            try{Object api=hook.api.invoke(null);
                return (boolean)hook.loaded.invoke(api) && !(boolean)hook.same.invoke(hook.manager.invoke(api),a,b);
            }catch(ReflectiveOperationException|LinkageError|RuntimeException e){warn(e);return false;}
        }
    }
    public static boolean area(ServerLevel level,Vec3 v){
        if(level==null||v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z))return false;
        var border=level.getWorldBorder();
        return v.x>=border.getMinX()&&v.x<border.getMaxX()&&v.z>=border.getMinZ()&&v.z<border.getMaxZ();
    }
    public static boolean damage(ServerPlayer caster,LivingEntity foe,float amount){
        if(!Float.isFinite(amount)||amount<=0||!target(caster,foe))return false;
        var source=caster.damageSources().indirectMagic(caster,caster);
        if(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)||source.is(DamageTypeTags.BYPASSES_COOLDOWN))return false;
        var data=caster.getPersistentData();Tag before=data.get(CATEGORY);
        if(before!=null)before=before.copy();
        data.putString(CATEGORY,"weapons");
        try{return foe.hurt(source,amount);}
        finally{if(before==null)data.remove(CATEGORY);else data.put(CATEGORY,before);}
    }
}
