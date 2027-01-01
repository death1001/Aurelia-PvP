package pvp.pvpbattle;

import com.mojang.logging.LogUtils;
import java.util.*;
import java.lang.reflect.Method;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.fml.ModList;

/** Settle hero-owned inventories before the match overwrites player items.
 * Offline settlement is world-local and event-driven: never scan or edit offline player files. */
final class RoundHeroReset extends SavedData {
    private final Map<UUID,Boolean> debt=new HashMap<>();
    private static final Set<String> HERO_MODS=Set.of("spiderman","hulk","ironman","captainamerica","saiyan","thanos","taotie","joker","witherstorm");
    private static final Map<String,Method> methods=new HashMap<>();
    static RoundHeroReset get(MinecraftServer s){return s.overworld().getDataStorage().computeIfAbsent(RoundHeroReset::load,RoundHeroReset::new,"pvpbattle_round_gear_settlement");}
    static RoundHeroReset load(CompoundTag n){
        var d=new RoundHeroReset();for(Tag t:n.getList("debt",Tag.TAG_COMPOUND)){
            CompoundTag x=(CompoundTag)t;if(x.hasUUID("id"))d.debt.put(x.getUUID("id"),x.getBoolean("hall"));
        }return d;
    }
    public CompoundTag save(CompoundTag n){var l=new ListTag();debt.forEach((id,hall)->{
        CompoundTag x=new CompoundTag();x.putUUID("id",id);x.putBoolean("hall",hall);l.add(x);
    });n.put("debt",l);return n;}
    void defer(UUID id,boolean hall){debt.merge(id,hall,(a,b)->a||b);setDirty();}
    Boolean pending(UUID id){return debt.get(id);}
    void complete(UUID id){if(debt.remove(id)!=null)setDirty();}
    static boolean training(ServerPlayer p){return "aurelia:training_ground".equals(p.serverLevel().dimension().location().toString());}
    private static boolean invoke(String owner,String name,ServerPlayer p) throws ReflectiveOperationException {
        String key=owner+"#"+name;Method m=methods.get(key);
        if(m==null){m=Class.forName(owner,false,RoundHeroReset.class.getClassLoader()).getMethod(name,ServerPlayer.class);methods.put(key,m);}
        return Boolean.TRUE.equals(m.invoke(null,p));
    }
    static boolean settle(ServerPlayer p){
        if(p.isCreative()||training(p))return false;
        try{
            if(ModList.get().isLoaded("eclipseking")&&!invoke("pvp.eclipseking.Transformation","finishForRoundReset",p))throw new IllegalStateException("king escrow still open");
            if(HERO_MODS.stream().anyMatch(id->ModList.get().isLoaded(id))&&(!ModList.get().isLoaded("classskills")||
                !invoke("pvp.classskills.ClassSkillsAPI","exitHeroForms",p)))throw new IllegalStateException("hero escrow still open");
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            LogUtils.getLogger().error("Round inventory wipe withheld: cannot settle hero escrow for {}",p.getUUID(),e);return false;
        }
    }
}