package battleblockguard;
import java.util.*;
import java.lang.reflect.Method;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** Optional API for game mods, no client authority over damage. */
public final class GuardApi {
    public static final int API_VERSION=1;
    public enum Button { RIGHT,LEFT }
    public enum Stance { ONE_HAND,TWO_HAND,GREATSWORD,POLEARM,KATANA,DUAL_CLAW,STAFF,AXE,DUAL_SWORD,DAGGER }
    public record Profile(ResourceLocation item,Button button,Stance stance){}
    private static final Map<ResourceLocation,Profile> profiles=new HashMap<>();
    static {
        add("excalibur:excalibur",Button.RIGHT,Stance.ONE_HAND);
        add("eastaff:ea",Button.RIGHT,Stance.TWO_HAND);
        add("guandao:guandao",Button.RIGHT,Stance.POLEARM);
        add("swordmagic:lan_dao",Button.RIGHT,Stance.KATANA);
        add("alexweapon:alex_axe",Button.RIGHT,Stance.GREATSWORD);
        add("taotie:inferno_claw",Button.RIGHT,Stance.DUAL_CLAW);
        add("thegaze:gaze_staff",Button.RIGHT,Stance.STAFF);
        add("lumenstaff:piercer",Button.LEFT,Stance.STAFF);
        for(String material:List.of("wooden","stone","iron","golden","diamond","netherite")){
            add("minecraft:"+material+"_sword",Button.RIGHT,Stance.ONE_HAND);
            add("minecraft:"+material+"_axe",Button.RIGHT,Stance.AXE);
            add("epicfight:"+material+"_dagger",Button.RIGHT,Stance.DAGGER);
            add("epicfight:"+material+"_greatsword",Button.RIGHT,Stance.GREATSWORD);
            add("epicfight:"+material+"_longsword",Button.RIGHT,Stance.TWO_HAND);
            add("epicfight:"+material+"_spear",Button.RIGHT,Stance.POLEARM);
            add("epicfight:"+material+"_tachi",Button.RIGHT,Stance.KATANA);
        }
        add("epicfight:uchigatana",Button.RIGHT,Stance.KATANA);
    }
    private static void add(String id,Button b,Stance s){register(new Profile(new ResourceLocation(id),b,s));}
    public static synchronized boolean register(Profile p){
        if(p==null||p.item()==null||p.stance()==null||p.button()==null||p.item().toString().equals("eclipseking:halberd")||p.item().toString().equals("captainamerica:shield")||profiles.size()>=512&&!profiles.containsKey(p.item()))return false;
        var prior=profiles.putIfAbsent(p.item(),p);return prior==null||prior.equals(p);
    }
    public static synchronized Profile lookup(ResourceLocation id){return profiles.get(id);}
    public static Profile profile(Player p){
        if(p==null||!p.isAlive()||p.isSpectator()||p.isCreative()||!Optional.EF_VERSION||!BattleMode.isBattleMode(p))return null;
        var held=p.getMainHandItem();var other=p.getOffhandItem();
        if(held.isEmpty()||held.getItem() instanceof ShieldItem||other.getItem() instanceof ShieldItem)return null;
        var id=ForgeRegistries.ITEMS.getKey(held.getItem());Profile pr=lookup(id);
        if(pr==null||forbiddenTaotie(p,held))return null;
        if(pr.stance()==Stance.ONE_HAND&&other.getItem() instanceof SwordItem)return new Profile(id,pr.button(),Stance.DUAL_SWORD);
        return pr;
    }
    private static final class Optional {
        static final boolean EF_VERSION=ModList.get().getModContainerById("epicfight").map(c->"20.14.17".equals(c.getModInfo().getVersion().toString())).orElse(false);
        static final Method[] TAOTIE=taotie();
        static Method[] taotie(){try{
            if(!ModList.get().isLoaded("taotie"))return null;var c=Class.forName("pvp.taotie.TaotieManager");return new Method[]{c.getMethod("isTransformed",Player.class),c.getMethod("isForbiddenWeapon",ItemStack.class),c.getMethod("isDevourableCustomWeapon",ItemStack.class)};
        }catch(ReflectiveOperationException|LinkageError e){return null;}}
    }
    private static boolean forbiddenTaotie(Player p,ItemStack item){
        if(!ModList.get().isLoaded("taotie"))return false;
        // If the optional transform ABI changes, do not steal its weapon-consumption interaction.
        var m=Optional.TAOTIE;if(m==null)return false;
        try{return Boolean.TRUE.equals(m[0].invoke(null,p))&&(Boolean.TRUE.equals(m[1].invoke(null,item))||Boolean.TRUE.equals(m[2].invoke(null,item)));}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){return false;}
    }
    /** A remote client query returns tracking-synchronized authoritative state. */
    public static boolean isGuarding(Player p){
        if(p instanceof ServerPlayer sp)return GuardServer.active(sp);
        if(p==null||!p.level().isClientSide())return false;
        return DistExecutor.unsafeCallWhenOn(Dist.CLIENT,()->()->battleblockguard.client.GuardClient.active(p))==Boolean.TRUE;
    }
    /** Input ownership, not an authorization for damage; useful to mutually exclude another held skill. */
    public static boolean inputHeld(Player p){
        if(p instanceof ServerPlayer sp)return GuardServer.held(sp);
        if(p==null||!p.level().isClientSide())return false;
        return DistExecutor.unsafeCallWhenOn(Dist.CLIENT,()->()->battleblockguard.client.GuardClient.input(p))==Boolean.TRUE;
    }
    public static void cancel(ServerPlayer p){if(p!=null&&p.server.isSameThread())GuardServer.cancel(p);}
    private GuardApi(){}
}

