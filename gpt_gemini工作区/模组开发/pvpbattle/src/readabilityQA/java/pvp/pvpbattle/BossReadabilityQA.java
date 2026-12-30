package pvp.pvpbattle;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** Opt-in central disposable world only. No production registration or access from chat/commands. */
public final class BossReadabilityQA {
    private BossReadabilityQA(){}
    private static void check(boolean ok,String label){ReadabilityQA.ck(ok,"boss-adapter: "+label);}
    private static Method method(Class<?> c,String n,Class<?>...params)throws Exception{var m=c.getDeclaredMethod(n,params);m.setAccessible(true);return m;}
    private static Object call(Object e,String n,Class<?>[] sig,Object...args)throws Exception{return method(e.getClass(),n,sig).invoke(e,args);}
    private static final Class<?>[] N={},P={ServerPlayer.class},S={String.class},DBG={String.class,LivingEntity.class};
    private static final Set<UUID> spawned=new HashSet<>();
    private static Mob add(ServerPlayer p,String id,Vec3 pos){
        ServerLevel w=p.serverLevel();EntityType<?> t=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));check(t!=null,"official entity registry "+id);
        Mob m=(Mob)Objects.requireNonNull(t.create(w));m.setNoAi(true);m.moveTo(pos.x,pos.y,pos.z,0,0);check(w.addFreshEntity(m),"join "+id);spawned.add(m.getUUID());return m;
    }
    @SuppressWarnings("unchecked") private static List<CombatReadability.Warning> live(Entity e)throws Exception{
        var f=CombatReadability.class.getDeclaredField("live");f.setAccessible(true);return ((Map<Integer,CombatReadability.Warning>)f.get(null)).values()
            .stream().filter(h->h.active()&&h.caster==e).toList();
    }
    private static CombatReadability.Warning one(Entity e,ResourceLocation id)throws Exception{
        var list=live(e);check(list.size()==1&&list.get(0).skill.equals(id),"exactly one "+id);return list.get(0);
    }
    private static void pump(ServerPlayer p){BossReadabilityAdapters.tick(p.server);}
    private static Vec3 place(ServerPlayer p){
        // Look for 3 contiguous supported/air cells on a real, loaded, level sight line; no block edits.
        var w=p.serverLevel();int y=p.blockPosition().getY();int px=p.blockPosition().getX(),pz=p.blockPosition().getZ();
        for(int[] d:new int[][]{{0,-1},{-1,0},{1,0},{0,1}})
            for(int distance=7;distance>=3;distance--){int x=px+distance*d[0],z=pz+distance*d[1];boolean ok=true;
                for(int i=0;i<3&&ok;i++){var feet=new BlockPos(x-i*d[0],y,z-i*d[1]);var base=feet.below();
                    ok=w.isLoaded(feet)&&w.getBlockState(base).isFaceSturdy(w,base,Direction.UP);
                    for(int h=0;h<3&&ok;h++)ok=w.getBlockState(feet.above(h)).getCollisionShape(w,feet.above(h)).isEmpty();}
                if(ok)return new Vec3(x+.5,y,z+.5);
            }
        throw new AssertionError("No suitable supported 3-block run near the disposable test player");
    }
    @SuppressWarnings({"unchecked","rawtypes"}) public static void run(ServerPlayer p)throws Exception{
        if(System.getProperty("taotie.vfx.capture","").isBlank()||!FMLPaths.GAMEDIR.get().toString().contains(".work")||!p.server.isSameThread())
            throw new IllegalStateException("central test workspace/server-thread guard");
        final ServerLevel w=p.serverLevel();final Vec3 at=place(p);
        try{
            Mob d=add(p,"malga:ashen_grand_duke",at);Class<?> art=Class.forName("pvp.malga.Art");Class<?>[] begin={art,ServerPlayer.class};
            Object rest=Enum.valueOf((Class)art,"REST"),chain=Enum.valueOf((Class)art,"CHAIN"),quake=Enum.valueOf((Class)art,"QUAKE"),pillars=Enum.valueOf((Class)art,"PILLARS");
            check(d.hurt(p.damageSources().playerAttack(p),5)&&(boolean)call(d,"member",P,p),"real threat-table admission");
            call(d,"begin",begin,chain,p);CompoundTag t=(CompoundTag)call(d,"cast",N);pump(p);var h=one(d,new ResourceLocation("malga","chain_capture"));
            check(h.area.shape()==DangerSpec.Shape.STRIP&&Math.abs(h.area.width()-t.getDouble("width"))<1e-6&&h.hit==t.getLong("start")+16,"chain native width and hit tick");
            check(h.audience.containsKey(p.getUUID())&&!h.eligible.test(FakePlayerFactory.getMinecraft(w)),"chain is visible only to the actual locked participant");
            call(d,"begin",begin,quake,p);t=(CompoundTag)call(d,"cast",N);pump(p);var q=one(d,new ResourceLocation("malga","abyss_hammer"));
            check(!h.active()&&q.area.shape()==DangerSpec.Shape.CIRCLE&&q.area.x()==t.getDouble("centerx")&&q.area.z()==t.getDouble("centerz")&&q.area.radius()==t.getDouble("r"),"new cast closes chain; quake uses server ground anchor and radius");
            call(d,"begin",begin,pillars,p);t=(CompoundTag)call(d,"cast",N);pump(p);check(!q.active()&&live(d).isEmpty(),"pillars stay silent before native 16-tick warning window");
            // Accelerate only this QA entity's clock. Its RNG, sector layout, arena and target membership remain untouched.
            long saved=t.getLong("start");t.putLong("start",w.getGameTime()-16);pump(p);
            var wave=one(d,new ResourceLocation("malga","eight_pillars"));var a=wave.area;check(a.shape()==DangerSpec.Shape.SECTOR&&wave.hit==w.getGameTime()+16,"first native pillar wave timing");
            Method official=method(Class.forName("pvp.malga.Arena"),"danger",CompoundTag.class,int.class,Vec3.class);
            for(int i=0;i<8;i++){double ang=t.getDouble("axis")+i*Math.PI/4;Vec3 sample=new Vec3(a.x()+a.radius()*.5*Math.cos(ang),a.y(),a.z()+a.radius()*.5*Math.sin(ang));
                double dist=Math.abs(Math.atan2(Math.sin(ang-a.yaw()),Math.cos(ang-a.yaw())));
                check((dist<a.width())==(boolean)official.invoke(null,t,0,sample),"pillar sector "+i+" matches official Arena.danger");}
            t.putLong("start",saved);call(d,"begin",begin,rest,p);pump(p);check(!wave.active()&&live(d).isEmpty(),"Malga native REST removes all warnings");d.discard();
            Mob n=add(p,"white_night:vesper_cantor",at);
            check((boolean)call(n,"debugTriggerSkill",DBG,"sword_convergence",p),"native LANCE cast accepted");
            Vec3 from=(Vec3)call(n,"point",S,"a"),end=(Vec3)call(n,"point",S,"b");pump(p);var l=one(n,new ResourceLocation("white_night","lance"));
            check(from.distanceToSqr(end)>.1&&l.area.shape()==DangerSpec.Shape.STRIP&&Math.abs(l.area.radius()-Math.hypot(end.x-from.x,end.z-from.z))<1e-5&&l.area.width()==1.9,"pinned LANCE collision-clipped endpoints and width");
            check(l.hit-w.getGameTime()==29&&l.audience.containsKey(p.getUUID()),"LANCE native frame 28 mapped to next-evaluated-frame clock and visible");
            call(n,"resetToDormant",N);pump(p);check(!l.active()&&live(n).isEmpty(),"white knight authoritative interrupt clears cast");n.discard();
            Mob z=add(p,"zulan_titan:zulan_titan",at);
            check((boolean)call(z,"debugTriggerSkill",DBG,"light_sweep",p),"native Titan light sweep accepted");pump(p);
            var beam=one(z,new ResourceLocation("zulan_titan","light_sweep"));
            check(beam.area.shape()==DangerSpec.Shape.NOTICE&&beam.area.outline().isEmpty()&&beam.hit-w.getGameTime()==24&&beam.audience.containsKey(p.getUUID()),"moving beam warns of first hit without lying about wall-clipped ground footprint");
            call(z,"resetToDormant",N);pump(p);check(!beam.active()&&live(z).isEmpty(),"Titan cancel clears notice");z.discard();
        } finally {for(UUID id:spawned){var mob=w.getEntity(id);if(mob!=null)mob.discard();}spawned.clear();pump(p);}
    }
}