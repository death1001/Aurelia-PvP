package pvp.pvpbattle;

import java.util.Map;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.registries.ForgeRegistries;

/** One court Duke per match. Uses the installed optional Malga entity, FX and live world config unchanged. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID)
public final class DukeCourtRound {
    static final ResourceLocation TYPE=new ResourceLocation("malga","ashen_grand_duke");
    static final String MANAGED="pvpbattle_managed_malga_court";
    private static final Set<UUID> LEGACY=Set.of(UUID.fromString("bfab189b-9d84-4f02-8c26-a737e1680fcd"),UUID.fromString("3482a4ea-575f-45de-99d8-4b24ba2fb085"));
    private static final Map<MinecraftServer,Slot> SLOTS=new WeakHashMap<>();
    private static final class Slot {long serial=Long.MIN_VALUE;UUID id;WeakReference<Mob> living;}
    private static final Map<MinecraftServer,Map<UUID,WeakReference<Mob>>> PRIOR=new WeakHashMap<>();
    private DukeCourtRound(){}
    // Exact config is per save; renamed/copied maps work without enrolling unrelated worlds.
    static Vec3 center(ServerLevel w) {
        var cfg=ConfigTracker.INSTANCE.fileMap().get("malga-server.toml");
        if(cfg==null||!"malga".equals(cfg.getModId())||cfg.getConfigData()==null)return null;
        Object value=cfg.getConfigData().get("arenaLayout");
        if(!(value instanceof String layout)||layout.isBlank())return null;
        String[] fields=layout.split(";",-1);
        if(fields.length!=11||!fields[0].equals(w.dimension().location().toString())||!"court".equals(fields[10]))return null;
        Vec3 center=null;
        try{
            for(int i=1;i<=9;i++){
                String[] xyz=fields[i].trim().split(",",-1);
                if(xyz.length!=3)return null;
                Vec3 v=new Vec3(Double.parseDouble(xyz[0]),Double.parseDouble(xyz[1]),Double.parseDouble(xyz[2]));
                if(!(Math.abs(v.x)<3e7&&Math.abs(v.z)<3e7&&v.y>=w.getMinBuildHeight()&&v.y<w.getMaxBuildHeight()))return null;
                if(i==1)center=v;
            }
        }catch(NumberFormatException ex){return null;}
        return w.getWorldBorder().isWithinBounds(BlockPos.containing(center))?center:null;
    }
    private static boolean duke(Entity e){return e instanceof Mob && TYPE.equals(ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));}
    private static void discard(ServerLevel w,UUID id){if(id!=null){Entity e=w.getEntity(id);if(duke(e))e.discard();}}
    static void transition(MinecraftServer s,long serial,boolean start){
        ServerLevel w=s.overworld();
        Slot slot=SLOTS.get(s);
        var type=ForgeRegistries.ENTITY_TYPES.getValue(TYPE);
        if(type==null || !TYPE.equals(ForgeRegistries.ENTITY_TYPES.getKey(type))) return;
        Vec3 at=start?center(w):null;
        if(start&&at==null){
            com.mojang.logging.LogUtils.getLogger().warn("Skipping Malga round {}: no valid overworld court in malga-server.toml", serial);
            return;
        }
        if(!start && slot==null)return;
        if(slot==null){slot=new Slot();SLOTS.put(s,slot);}
        if(serial<slot.serial||start&&serial==slot.serial)return;
        UUID previous=slot.id;
        // The entity manager intentionally hides untracked chunks from getEntity(UUID).
        // A live weak handle retires the old boss even before the first visitor reaches the court.
        Mob resident=slot.living==null?null:slot.living.get();slot.living=null;
        if(resident!=null&&!resident.isRemoved())resident.discard();
        var originals=PRIOR.remove(s);if(originals!=null)for(var ref:originals.values()){var mob=ref.get();if(mob!=null&&!mob.isRemoved())mob.discard();}
        slot.serial=serial;slot.id=null;
        discard(w,previous);
        for(UUID legacy:LEGACY)discard(w,legacy);
        if(!start)return;
        w.getChunkAt(BlockPos.containing(at));
        if(!(type.create(w) instanceof Mob boss))throw new IllegalStateException("Cannot create configured Duke");
        boss.moveTo(at.x,at.y,at.z,0,0);boss.yBodyRot=boss.yHeadRot=0;
        boss.getPersistentData().putBoolean(MANAGED,true);slot.id=boss.getUUID();slot.living=new WeakReference<>(boss);
        if(!w.addFreshEntity(boss)){slot.id=null;throw new IllegalStateException("Court Duke spawn rejected");}
    }
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!duke(e.getEntity()))return;
        Mob boss=(Mob)e.getEntity();MinecraftServer s=w.getServer();Slot slot=SLOTS.get(s);
        if(boss.getPersistentData().getBoolean(MANAGED)){
            if(w!=s.overworld() || slot==null || !boss.getUUID().equals(slot.id)||boss.isDeadOrDying())e.setCanceled(true);
            else slot.living=new WeakReference<>(boss);
        }else if(w==s.overworld()&&LEGACY.contains(boss.getUUID())){
            if(slot!=null)e.setCanceled(true);else PRIOR.computeIfAbsent(s,k->new HashMap<>()).put(boss.getUUID(),new WeakReference<>(boss));
        }
    }
}
