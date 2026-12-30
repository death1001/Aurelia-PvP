package pvp.pvpbattle;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Invoked once by the shared isolated launcher, never installed in the formal mod. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="pvpbattle",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class MagicReadabilityQA {
    private MagicReadabilityQA(){}
    private static void test(boolean pass,String key){ReadabilityQA.ck(pass,"magic "+key);}
    private static Object f(Class<?> cls,String name,Object owner)throws Exception{
        return ReadabilityQA.field(cls,name).get(owner);
    }
    private static CombatReadability.Warning warning(ServerPlayer caster,String skill)throws Exception{
        Map<?,?> m=(Map<?,?>)f(CombatReadability.class,"live",null);
        for(Object o:m.values()){
            CombatReadability.Warning w=(CombatReadability.Warning)o;
            if(w.active()&&w.caster==caster&&w.skill.toString().equals(skill))return w;
        }
        return null;
    }
    public static void run(ServerPlayer p)throws Exception{
        MagicReadabilityAdapters.tick(p.server);
        if(ModList.get().isLoaded("saiyan"))renderRequested=true;
        if(ModList.get().isLoaded("lumenstaff"))lumen(p);else System.out.println("[MAGIC_QA_SKIP] lumenstaff not loaded");
        if(ModList.get().isLoaded("thegaze"))gaze(p);else System.out.println("[MAGIC_QA_SKIP] thegaze not loaded");
        if(ModList.get().isLoaded("eastaff")){
            test("乖离剑·门扉光剑".equals(CombatReadability.label(new ResourceLocation("eastaff","gate_sword"))),"unique gate_sword type registered");
        }
    }
    private static volatile boolean renderRequested;
    private static volatile boolean rimObserved;
    private static volatile Throwable renderFailure;
    private static Field frameCount;
    private static long frameBefore;
    private static final String RENDERER="pvp.saiyan.client.SaiyanVfxRenderer";
    // Only a fixture VFX packet is injected, via the real client entry. No claim that it is a remote PvP hit.
    @net.minecraftforge.eventbus.api.SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void beforeNativeBeam(net.minecraftforge.client.event.RenderLevelStageEvent e){
        if(!renderRequested||e.getStage()!=net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        renderRequested=false;
        try{
            var mc=net.minecraft.client.Minecraft.getInstance();var caster=mc.player;
            if(caster==null)throw new IllegalStateException("no fixture caster");
            Class<?> r=Class.forName(RENDERER),msg=Class.forName("pvp.saiyan.network.SaiyanVfxPacket");
            frameCount=ReadabilityQA.field(r,"aurelia$rimDraws");frameBefore=frameCount.getLong(null);
            var eye=caster.getEyePosition();var dir=caster.getLookAngle();
            var pkt=msg.getConstructor(int.class,UUID.class,double.class,double.class,double.class,double.class,double.class,
                        double.class,float.class,float.class,int.class,int.class,int.class)
                    .newInstance(1,caster.getUUID(),eye.x,eye.y,eye.z,dir.x,dir.y,dir.z,2.1f,30f,4,0xff62c6ff,0xffffcf4f);
            r.getMethod("addCue",msg).invoke(null,pkt);
        }catch(Throwable ex){renderFailure=ex;}
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void afterNativeBeam(net.minecraftforge.client.event.RenderLevelStageEvent e){
        if(frameCount==null||e.getStage()!=net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        try{rimObserved=frameCount.getLong(null)>frameBefore;}catch(Throwable ex){renderFailure=ex;}
        frameCount=null;
    }
    public static void verifyRender(){
        if(!ModList.get().isLoaded("saiyan")){System.out.println("[MAGIC_QA_SKIP] Saiyan rim: formal mod not loaded");return;}
        if(renderFailure!=null)throw new AssertionError("native beam rim fixture",renderFailure);
        test(rimObserved,"real client legal native VFX_BEAM executed outer geometry in renderer");
    }
    private static void lumen(ServerPlayer p)throws Exception{
        Class<?> spells=Class.forName("pvp.lumenstaff.Spells"), geom=Class.forName("pvp.lumenstaff.SpellGeometry");
        Map<?,?> states=(Map<?,?>)f(spells,"states",null), clocks=(Map<?,?>)f(spells,"clocks",null);
        test(!states.containsKey(p.getUUID())&&!clocks.containsKey(p.getUUID()),"fresh seal caster");
        var w=p.serverLevel();var floor=p.blockPosition().below();var block=w.getBlockState(floor);
        test(!block.hasBlockEntity(),"disposable floor has no block entity");
        ItemStack held=p.getMainHandItem();float pitch=p.getXRot();
        try{
            w.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Objects.requireNonNull(
                    ForgeRegistries.ITEMS.getValue(new ResourceLocation("lumenstaff","piercer")))));
            p.setXRot(89.8f);
            ReadabilityQA.method(spells,"cast",ServerPlayer.class,int.class).invoke(null,p,2);
            Object state=states.get(p.getUUID());test(state!=null,"native Spells.cast accepted");
            Vec3 c=(Vec3)f(state.getClass(),"seal",state);
            test(c!=null,"native mark on collision surface");
            double r=((Number)f(state.getClass(),"sealRadius",state)).doubleValue();
            long born=((Number)f(state.getClass(),"sealBirth",state)).longValue();
            MagicReadabilityAdapters.tick(p.server);
            var warn=warning(p,"lumenstaff:seal");test(warn!=null,"registered real seal warning");
            var area=warn.area;
            test(area.shape()==DangerSpec.Shape.COLUMN&&Math.abs(area.x()-c.x)<1e-7&&Math.abs(area.y()-c.y)<1e-7&&
                Math.abs(area.z()-c.z)<1e-7&&Math.abs(area.radius()-r)<1e-7&&area.width()==100,"actual mark position radius and height");
            int delay=((Number)f(Class.forName("pvp.lumenstaff.StaffRules"),"RUNE_DELAY",null)).intValue();
            test(warn.hit-w.getGameTime()==born+delay-p.server.overworld().getGameTime(),"actual seal deadline");
            Method inside=ReadabilityQA.method(geom,"intersectsColumn",Vec3.class,double.class,AABB.class);
            test((boolean)inside.invoke(null,c,r,new AABB(c.x+r-.01,c.y+80,c.z-.01,c.x+r+.01,c.y+81,c.z+.01))
                && !(boolean)inside.invoke(null,c,r,new AABB(c.x+r+.01,c.y+80,c.z-.01,c.x+r+.5,c.y+81,c.z+.01)),
                "actual native high-altitude column boundary inside/outside");
            ReadabilityQA.method(spells,"end",ServerPlayer.class).invoke(null,p);
            MagicReadabilityAdapters.tick(p.server);
            test(!warn.active()&&warning(p,"lumenstaff:seal")==null,"mark cancel removes warning");
        }finally{
            ReadabilityQA.method(spells,"end",ServerPlayer.class).invoke(null,p);
            clocks.remove(p.getUUID());MagicReadabilityAdapters.tick(p.server);
            p.setXRot(pitch);p.setItemInHand(InteractionHand.MAIN_HAND,held);w.setBlockAndUpdate(floor,block);
        }
    }
    private static void gaze(ServerPlayer p)throws Exception{
        Class<?> g=Class.forName("abyss.Gaze"),ctx=Class.forName("abyss.GazeDamageContext");
        var container=ModList.get().getModContainerById("thegaze").orElseThrow();
        Object instance=container.getClass().getMethod("getMod").invoke(container);
        try{
            ReadabilityQA.method(g,"release",ServerPlayer.class).invoke(null,p);MagicReadabilityAdapters.tick(p.server);
            var warn=warning(p,"thegaze:sky");test(warn!=null,"native Gaze.release arms warning");
            test(warn.area.shape()==DangerSpec.Shape.NOTICE && warn.area.x()==0&&warn.area.y()==0&&warn.area.z()==0&&
                warn.hit-p.level().getGameTime()==((Number)f(g,"HIT",null)).longValue(),"actual due and location-free notice");
            test(!warn.eligible.test(p),"caster excluded");
            var nativeMagic=p.damageSources().magic();
            test(MagicReadabilityAdapters.contextOwner(nativeMagic,p)==null,"unrelated magic has no invented caster");
            var call=ReadabilityQA.method(ctx,"run",LivingEntity.class,ServerPlayer.class,boolean.class,BooleanSupplier.class);
            test((boolean)call.invoke(null,p,p,true,(BooleanSupplier)()->MagicReadabilityAdapters.contextOwner(nativeMagic,p)==p
                    &&"天穹凝视".equals(MagicReadabilityAdapters.contextLabel(nativeMagic,p))),
                    "true native scope identifies anonymous caster and move");
            test(MagicReadabilityAdapters.contextOwner(nativeMagic,p)==null,"owner scope cleared after effect");
            ReadabilityQA.method(g,"leave",LivingEntity.class).invoke(instance,p);MagicReadabilityAdapters.tick(p.server);
            test(!warn.active()&&warning(p,"thegaze:sky")==null,"native disconnect cleanup removes global warning");
        }finally{
            ReadabilityQA.method(g,"leave",LivingEntity.class).invoke(instance,p);MagicReadabilityAdapters.tick(p.server);
        }
    }
}
