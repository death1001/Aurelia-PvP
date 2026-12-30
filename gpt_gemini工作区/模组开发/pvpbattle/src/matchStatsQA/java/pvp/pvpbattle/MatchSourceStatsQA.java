package pvp.pvpbattle;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Isolated, opt-in test only; caller supplies explicit disposable legal actor and session. */
public final class MatchSourceStatsQA {
    private MatchSourceStatsQA(){}
    private static void check(boolean b,String msg){if(!b)throw new AssertionError("source stats: "+msg);System.out.println("[STATS_SOURCE_PASS] "+msg);}
    private static Field field(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    private static long activates(String id)throws Exception{
        Object session=field(MatchStats.class,"session").get(null);
        if(session==null)return 0;
        Map<?,?> map=(Map<?,?>)field(session.getClass(),"transforms").get(session);
        Object count=map.get(id);return count==null?0:((Number)field(count.getClass(),"activations").get(count)).longValue();
    }
    private static ItemStack fresh(String id){return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))));}
    private static List<ItemStack> backup(ServerPlayer p){
        var inv=p.getInventory();List<ItemStack> out=new ArrayList<>();
        for(int i=0;i<inv.getContainerSize();i++)out.add(inv.getItem(i).copy());
        return out;
    }
    private static void restore(ServerPlayer p,List<ItemStack> values){
        var inv=p.getInventory();for(int i=0;i<values.size();i++)inv.setItem(i,values.get(i));p.inventoryMenu.broadcastChanges();
    }
    private static final String HULK="hulk:morpher";
    private static void hulk(ServerPlayer p,boolean outside)throws Exception{
        if(!ModList.get().isLoaded("hulk")){System.out.println("[STATS_SOURCE_SKIP] hulk unavailable");return;}
        check(!MatchSources.transformed(p,"hulk"),"fixture begins untransformed");
        var saved=backup(p);var inv=p.getInventory();long baseline=activates(HULK);
        Class<?> armor=Class.forName("pvp.hulk.item.HulkArmor"),abilities=Class.forName("pvp.hulk.ability.HulkAbilities");
        Method toggle=armor.getMethod("toggle",ServerPlayer.class,ItemStack.class),stop=armor.getMethod("stop",ServerPlayer.class),
               command=abilities.getMethod("setCommandTransformed",ServerPlayer.class,boolean.class);
        try{
            for(int i=0;i<inv.getContainerSize();i++)inv.setItem(i,ItemStack.EMPTY);
            ItemStack device=fresh(HULK);p.setItemInHand(InteractionHand.MAIN_HAND,device);
            check(activates(HULK)==baseline&&!MatchSources.transformed(p,"hulk"),"mere possession does not count");
            device.setCount(2);toggle.invoke(null,p,device);
            check(!MatchSources.transformed(p,"hulk")&&activates(HULK)==baseline,"native invalid item activation rejected");
            device.setCount(1);
            if(!outside){
                command.invoke(null,p,true);
                check(MatchSources.transformed(p,"hulk")&&activates(HULK)==baseline,"real OP-issued state not counted as natural morph");
                command.invoke(null,p,false);p.setItemInHand(InteractionHand.MAIN_HAND,device);
            }
            toggle.invoke(null,p,device);
            check(MatchSources.transformed(p,"hulk")&&activates(HULK)==baseline+(outside?0:1),
                    outside?"real training transformation ignored":"native successful item activation recorded exactly once");
            toggle.invoke(null,p,device);
            check(!MatchSources.transformed(p,"hulk")&&activates(HULK)==baseline+(outside?0:1),"native exit is not another activation");
        }finally{
            if(MatchSources.transformed(p,"hulk"))stop.invoke(null,p);
            restore(p,saved);
        }
    }
    public static void runOutside(ServerPlayer training)throws Exception{
        check("aurelia:training_ground".equals(training.level().dimension().location().toString())
                &&!MatchStats.collecting(training),"actual training dimension excluded");
        hulk(training,true);
    }
    public static void run(ServerPlayer p)throws Exception{
        check(MatchStats.collecting(p),"isolated test actor admitted");
        hulk(p,false);
        var w=p.serverLevel();ItemStack held=p.getMainHandItem();Mob dummy=Objects.requireNonNull(EntityType.ZOMBIE.create(w));
        dummy.moveTo(p.getX()+2,p.getY(),p.getZ(),0,0);dummy.setNoAi(true);
        try{
            // Ordinary arrows do not encode which stack fired them; changed hand must not invent a source.
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
            Arrow vanilla=new Arrow(w,p);
            check(MatchSources.weapon(w.damageSources().arrow(vanilla,p),dummy,p)==null,"unknown delayed vanilla arrow not attributed to currently held sword");
            check(MatchSources.weapon(w.damageSources().playerAttack(p),dummy,p)==null,"bare fabricated generic playerAttack is not actual Player.attack call");
            if(ModList.get().isLoaded("crescentbow")){
                Class<?> c=Class.forName("pvp.crescentbow.CrescentArrowEntity");
                // Use the native persisted owner/registered projectile source rather than a currently held bow.
                Entity arrow=(Entity)c.getConstructor(Level.class,ServerPlayer.class,byte.class).newInstance(w,p,(byte)0);
                check("crescentbow:crescent_bow".equals(MatchSources.weapon(w.damageSources().arrow((net.minecraft.world.entity.projectile.AbstractArrow)arrow,p),dummy,p)),
                      "native projectile preserves bow identity with a different held item");
                arrow.discard();
            }else System.out.println("[STATS_SOURCE_SKIP] crescentbow unavailable");
            if(ModList.get().isLoaded("lumenstaff")){
                var ref=new AtomicReference<String>();UUID target=dummy.getUUID(),actor=p.getUUID();
                check(CombatReadability.subscribeSettled(new ResourceLocation("pvpbattle","qa_match_source"),s->{
                    if(s.target().getUUID().equals(target)&&s.owner()!=null&&s.owner().getUUID().equals(actor))ref.set(MatchSources.weapon(s));
                }),"test-only settlement listener installed");
                Class<?> ba=Class.forName("pvp.lumenstaff.BattleAccess");
                boolean hurt=(boolean)ba.getMethod("damage",ServerPlayer.class,LivingEntity.class,float.class).invoke(null,p,dummy,3f);
                check(hurt&&"lumenstaff:piercer".equals(ref.get()),"actual settled native delayed spell not attributed to held sword");
            }else System.out.println("[STATS_SOURCE_SKIP] lumenstaff unavailable");
        }finally{dummy.discard();p.setItemInHand(InteractionHand.MAIN_HAND,held);}
    }
}
