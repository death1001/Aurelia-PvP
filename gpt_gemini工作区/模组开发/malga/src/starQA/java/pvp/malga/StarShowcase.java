package pvp.malga;

import java.util.*;
import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import static pvp.malga.Art.*;

@Mod.EventBusSubscriber(modid="malga",value=Dist.CLIENT)
public final class StarShowcase {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static final Vec3 home=new Vec3(.5,220,.5);
    static volatile int tick;
    static Duke b;
    static final Set<String> taken=new HashSet<>();
    static final Map<String,List<Double>> frames=new LinkedHashMap<>();
    static long frame;
    static int count;
    static long cost,started,previous;
    static final long[] intervals=new long[27*139];
    static void camera(ServerPlayer p,int i){
        var w=p.serverLevel();
        if(i==1||i==2||i==3){
            p.setGameMode(GameType.SURVIVAL);p.setHealth(20);p.invulnerableTime=0;p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(w,.5,220,i==3?38.5:-12.5,i==3?180:0,i==1?-74:-12);
        }else{
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            if(i==4)p.teleportTo(w,.5,232,-103,0,-17);
            else if(i==5)p.teleportTo(w,5,223,-22,12,-37);
            else p.teleportTo(w,22,232,-98,13,-19);
        }
    }
    @SubscribeEvent public static void stage(TickEvent.ServerTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer())return;
        var players=e.getServer().getPlayerList().getPlayers();
        if(players.size()!=1)return;
        var p=players.get(0);var w=p.serverLevel();
        if(++tick==10){
            camera(p,0);
            w.setDayTime(5700);w.setWeatherParameters(100000,0,false,false);
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
            String layout=w.dimension().location()+";0.5,220,0.5";
            for(int x=-43;x<=43;x++)for(int z=-43;z<=43;z++)
                w.setBlock(new BlockPos(x,219,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),2);
            for(int j=0;j<8;j++){
                Vec3 pos=home.add(Arena.ray(j*Arena.STEP).scale(34));
                layout+=";"+pos.x+",220,"+pos.z;
                var base=BlockPos.containing(pos);
                for(int x=-1;x<2;x++)for(int z=-1;z<2;z++)for(int y=0;y<7;y++)
                    w.setBlock(base.offset(x,y,z),(y==6?Blocks.CHISELED_DEEPSLATE:Blocks.POLISHED_DEEPSLATE).defaultBlockState(),2);
            }
            Tuning.MAP.set(layout);
            int mask=Encounter.coverMask(w,Arena.resolve(layout,w.dimension().location().toString(),home,40));
            System.out.println("[AUDIT] mask="+mask);
        }
        if(tick<200)return;
        int i=(tick-200)/139,t=(tick-200)%139;
        if(tick==200)started=previous=System.nanoTime();
        if(tick>200&&tick<=200+intervals.length){
            long now=System.nanoTime();
            intervals[tick-201]=now-previous;previous=now;
            if(tick==200+intervals.length){
                Arrays.sort(intervals);
                System.out.println("[TPS] ticks="+intervals.length+" rate="+intervals.length*1e9/(now-started)+" p99_interval_ms="+intervals[(int)(intervals.length*.99)]/1e6);
            }
        }
        if(i>=27)return;
        if(t==0)camera(p,i);
        if(t==14){
            ServerPlayer target=p;
            if(i==0||i>=4){
                target=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"TrialStar"));
                target.setGameMode(GameType.SURVIVAL);target.setPos(home.add(0,0,-9));
            }
            b=Malga.DUKE.get().create(w);b.moveTo(.5,220,.5,180,0);b.yBodyRot=b.yHeadRot=180;w.addFreshEntity(b);
            b.hurt(b.damageSources().playerAttack(target),3);
            b.setNoAi(true);b.setHealth(115);b.begin(OVERLOAD,target);b.advance(24);b.advance(40);b.begin(STAR,target);
            System.out.println("[STAR] start "+i+" id="+b.getId()+" physical="+b.cast().getBoolean("physical")+" art="+of(b.cast()));
        }
        if(i==4&&t==28)p.teleportTo(w,292,233,0,0,0);
        if(i==4&&t==57)camera(p,i);
        if(i==6&&t==65){
            b.invulnerableTime=0;b.hurt(b.damageSources().playerAttack(b.party.values().iterator().next().player),5000);
            System.out.println("[CANCEL] "+of(b.cast()));
        }
        if(t>14&&t<=124&&of(b.cast())==STAR){
            int age=t-14;
            if(i==1&&age==72){
                
                try{
                    var cast=Class.forName("pvp.dodge.Server").getDeclaredMethod("cast",ServerPlayer.class,int.class,int.class);
                    var patch=cast.getDeclaringClass().getDeclaredMethod("patch",ServerPlayer.class);
                    patch.setAccessible(true);
                    Object pp=patch.invoke(null,p);
                    var stamina=pp.getClass().getMethod("getStamina");
                    System.out.println("[STAMINA] before="+stamina.invoke(pp));
                    cast.setAccessible(true);System.out.println("[DODGE] "+cast.invoke(null,p,1,0));System.out.println("[STAMINA] after="+stamina.invoke(pp));
                }catch(Exception ex){throw new RuntimeException(ex);}
            }
            boolean cover=age==72&&Inferno.sheltered(w,b.cast(),p.position());
            long start=System.nanoTime();
            b.advance(age);
            cost+=System.nanoTime()-start;count++;
            if(age==72)System.out.println("[HIT] "+i+" covered="+cover+" hp="+p.getHealth());
        }
        if(t==126){
            b.discard();
            System.out.println("[REMOVED] "+i+" cast="+of(b.cast())+" party="+b.party.size());
        }
    }
    @SubscribeEvent public static void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
        if(!OUT.isBlank()&&e.getLevel().isClientSide&&e.getEntity() instanceof Duke d)System.out.println("[TRACK] "+d.getId()+" tick="+tick);
    }
    static void photo(Minecraft mc,String name,Duke d){
        if(!taken.add(name))return;
        System.out.println("[SHOT] "+name+" age="+(d==null?-1:d.age())+" fps="+mc.getFps()+" entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles()+" hands="+(d==null?"-":Arrays.toString(DukeClient.pose(d).hand)));
        long photoStart=System.nanoTime();Screenshot.grab(new java.io.File(OUT),name+".png",mc.getMainRenderTarget(),msg->{});System.out.println("[READ] "+name+" ms="+(System.nanoTime()-photoStart)/1e6);
    }
    @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e)throws Exception{
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(mc.player==null||tick<90)return;
        int i=(tick-200)/139;
        mc.options.hideGui=i==0||i>=4;mc.options.setCameraType(CameraType.FIRST_PERSON);
        long ns=System.nanoTime();
        String label=tick<198?"idle":tick>=214&&tick<324?"single":tick>=200+5*139+14&&tick<200+5*139+124?"close":null;
        if(i>=7&&i<27)label="repeat";
        if(frame!=0&&label!=null)frames.computeIfAbsent(label,k->new ArrayList<>()).add((ns-frame)/1e6);
        if(frame!=0&&ns-frame>33000000L)System.out.println("[LONG] tick="+tick+" ms="+((ns-frame)/1e6));
        frame=ns;
        if(i>=27&&taken.add("finish")){
            for(var group:frames.entrySet())Files.write(Path.of(OUT,group.getKey()+".csv"),java.util.stream.Stream.concat(java.util.stream.Stream.of("frame_ms"),group.getValue().stream().map(Object::toString)).toList());
            System.out.println("[MEAN] advance_ms="+cost/(count*1.e6)+" count="+count);
            mc.stop();return;
        }
        if(tick<200||i>=7)return;
        if(i==6&&(tick-200)%139==74)photo(mc,"cancel",null);
        if(i==6&&(tick-200)%139==132)photo(mc,"clean",null);
        for(var actor:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(176))){
            if(of(actor.cast())!=STAR)continue;
            int[] marks=switch(i){case 0->new int[]{11,36,87,93};case 2->new int[]{68};case 5->new int[]{15};default->new int[0];};
            for(int k:marks)if(actor.age()>=k&&actor.age()<=k+2)photo(mc,"s"+i+"_"+k,actor);
        }
    }
}
