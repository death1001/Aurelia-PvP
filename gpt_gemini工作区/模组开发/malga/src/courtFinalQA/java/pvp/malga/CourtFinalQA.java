package pvp.malga;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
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
public class CourtFinalQA {
    static final String OUT=System.getProperty("taotie.vfx.capture","");

    static volatile int tick;
    static Duke b;
    static net.minecraft.server.level.ServerPlayer target;
    static final Set<String> seen=new HashSet<>();
    @SubscribeEvent public static void stage(TickEvent.ServerTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer())return;
        var players=e.getServer().getPlayerList().getPlayers();
        if(players.size()!=1)return;
        var p=players.get(0);var w=p.serverLevel();
        if(++tick==10){
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.teleportTo(w,3,87,-9,16,18);
            w.setDayTime(18000);w.setWeatherParameters(100000,0,false,false);
            Tuning.ARENA.set(59.);Tuning.ARTS[5].range().set(59.);Tuning.ARTS[6].range().set(59.);
            Tuning.POST.set(3.45);Tuning.SKY.set(26.6);Tuning.RADIUS.set(12.4);
            String layout=w.dimension().location()+";0.5,84,0.5";
            for(int x=-59;x<=59;x++)for(int z=-59;z<=59;z++){
                w.setBlock(new BlockPos(x,83,z),(x%10==0&&z%10==0?Blocks.SHROOMLIGHT:Blocks.POLISHED_DEEPSLATE).defaultBlockState(),2);
                if(Math.abs(x)==59||Math.abs(z)==59)for(int h=84;h<133;h++)
                    w.setBlock(new BlockPos(x,h,z),Blocks.DEEPSLATE_TILES.defaultBlockState(),2);
                w.setBlock(new BlockPos(x,133,z),Blocks.DEEPSLATE_BRICKS.defaultBlockState(),2);
            }
            for(int i=0;i<8;i++){
                int dx=new int[]{45,41,0,-41,-45,-41,0,41}[i],dz=new int[]{0,31,45,31,0,-31,-45,-31}[i];
                layout+=";"+(dx+.5)+",84,"+(dz+.5);
                if(i%2==1)for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int h=0;h<49;h++)
                    if(Math.max(Math.abs(x),Math.abs(z))==3)
                        w.setBlock(new BlockPos(dx+x,84+h,dz+z),Blocks.DEEPSLATE_BRICKS.defaultBlockState(),2);
            }
            Tuning.MAP.set(layout+";court");
            System.out.println("[MASK] "+Encounter.coverMask(w,Arena.resolve(layout+";court",w.dimension().location().toString(),new Vec3(.5,84,.5),59)));
        }
        if(tick<180)return;
        if(tick>=START){
            if(b!=null){b.discard();b=null;}
            if(!QUICK)benchmark(p,tick-START);
            return;
        }
        int i=(tick-180)/160,n=(tick-180)%160;
        Art a=skills[i];
        if(n==0){
            if(b!=null)b.discard();
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.setHealth(20);
            if(i<8&&a!=CHAIN)p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(w,4,88,-10,20,20);
            if(a==CHAIN){p.setGameMode(GameType.SURVIVAL);p.teleportTo(w,.5,84,-11,0,-8);}
            if(a==RUSH)p.teleportTo(w,-9,88,-15,-46,18);
            if(a==QUAKE)p.teleportTo(w,9,92,-18,31,26);
            if(a==BLAST)p.teleportTo(w,6,90,-13,23,25);
            if(i==5)p.teleportTo(w,1,125,-8,1,78);
            if(i==6)p.teleportTo(w,10,91,-33,16,-12);
            if(i==7)p.teleportTo(w,20,87,-14,62,-27);
            if(i==8)p.teleportTo(w,.5,84,-12,0,12);
            if(i==9)p.teleportTo(w,.5,84,-14,0,-18);
            b=spawn(w,a==STAR?6.5:.5,.5,a==CHAIN?p:null,a);
        }
        if(n==12){
            target=b.party.values().iterator().next().player;
            cast(b,a,target);System.out.println("[CAST] "+i+" "+b.cast());
        }
        if(n>12&&n<=12+a.duration){b.advance(n-12);b.pulse();}
    }
    static final Art[] skills={A1,CHAIN,RUSH,QUAKE,BLAST,PILLARS,STAR,STAR,PILLARS,STAR};
    static final int START=180+skills.length*160;
    static final boolean QUICK=Boolean.getBoolean("malga.quick");
    static Duke spawn(net.minecraft.server.level.ServerLevel w,double x,double z,net.minecraft.server.level.ServerPlayer player,Art a){
        Duke caster=Malga.DUKE.get().create(w);
        caster.moveTo(x,84,z,180,0);caster.yBodyRot=caster.yHeadRot=180;
        w.addFreshEntity(caster);caster.setNoAi(true);
        if(player==null){
            player=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Sample"));
            player.setGameMode(GameType.SURVIVAL);player.setPos(x,84,z-(a==RUSH?12:5));
        }
        caster.hurt(caster.damageSources().playerAttack(player),3);caster.begin(REST,player);
        return caster;
    }
    static void cast(Duke caster,Art a,net.minecraft.server.level.ServerPlayer dummy){
        if(a==STAR){caster.setHealth(115);caster.begin(OVERLOAD,dummy);caster.advance(24);caster.advance(40);}
        caster.begin(a,dummy);
    }
    static final List<Duke> group=new ArrayList<>();
    static void benchmark(net.minecraft.server.level.ServerPlayer p,int ticks){
        var w=p.serverLevel();
        int id=ticks/600,age=ticks%600,step=age%120;
        if(ticks==0)p.teleportTo(w,10,91,-33,16,-12);
        if(step==0){
            group.forEach(Duke::discard);group.clear();
            if(id==0||id>=6||id==1&&age!=240)return;
            int count=id==5?8:id==4?4:1;
            for(int j=0;j<count;j++){
                Art art=j%2==0?STAR:PILLARS;
                var caster=spawn(w,((j%4)-1.5)*5+.5,j>=4?7:.5,null,art);
                cast(caster,art,caster.party.values().iterator().next().player);
                group.add(caster);
            }
            System.out.println("[GROUP] "+id+" "+age+" count="+group.size()+" "+of(group.get(0).cast()));
        }
        if(step>0)for(var caster:group)if(of(caster.cast())!=REST){caster.advance(step);caster.pulse();}
    }
    static long prev;
    static net.minecraft.world.entity.decoration.ArmorStand view;
    @SubscribeEvent public static void camera(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.START)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return;
        if(tick>=340&&tick<500){
            if(view==null){
                view=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,10,87.5,-6);
                view.moveTo(10,87.5,-6,87,18);
                view.yHeadRot=view.yHeadRotO=view.yBodyRot=view.yBodyRotO=87;
                view.setOldPosAndRot();
            }
            if(mc.getCameraEntity()!=view)mc.setCameraEntity(view);
        }else if(view!=null){
            mc.setCameraEntity(mc.player);view=null;
        }
    }
    static final List<String> frames=new ArrayList<>();
    @SubscribeEvent public static void capture(TickEvent.RenderTickEvent e){
        if(OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||tick<75)return;
        int n=tick,i=(n-180)/160;
        boolean third=i<8;
        mc.options.hideGui=third;
        mc.options.setCameraType(third?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
        long now=System.nanoTime();
        if(prev!=0)frames.add(n+","+(now-prev)/1e6);
        prev=now;
        if(n>=180&&n<START)for(var actor:mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(70))){
            Art a=of(actor.cast());
            if(a!=skills[i])continue;
            int dt=actor.age();
            boolean take=switch(i){
                case 5 -> dt==27||dt==35||dt==51;
                case 6 -> dt==8||dt==23||dt==49||dt==66||dt==75||dt==85;
                case 7 -> dt==41;
                case 8 -> dt==29;
                case 9 -> dt==73;
                default -> dt==a.hit+2;
            };
            if(!take)continue;
            String k="v"+i+"_"+a+"_"+dt;
            if(seen.add(k)){
                System.out.println("[SHOT] "+k+" cam="+mc.options.getCameraType()+" yaw="+mc.player.getYRot()+" pitch="+mc.player.getXRot()+" fps="+mc.getFps()+" entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles()+" "+Arrays.toString(DukeClient.pose(actor).anchors)+" chain="+Arrays.toString(DukeClient.pose(actor).hand));
                Screenshot.grab(new java.io.File(OUT),k+".png",mc.getMainRenderTarget(),msg->{});
            }
        }
        if(n>=START+(QUICK?20:3620)&&seen.add("done")){
            try{java.nio.file.Files.write(java.nio.file.Path.of(OUT,"frames.csv"),frames);}catch(Exception ex){ex.printStackTrace();}
            System.out.println("[FINISH] frames="+frames.size()+" shots="+(seen.size()-1)+" remaining="+mc.level.getEntitiesOfClass(Duke.class,mc.player.getBoundingBox().inflate(50)).size());
            mc.stop();
        }
    }
}
