package pvp.probe;

import java.nio.file.*;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fml.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@Mod("courtprobe")
public final class CourtProbe {
    static final String out=System.getProperty("taotie.vfx.capture","");
    static final boolean verify=out.contains("installed");
    static final int X=13824,Z=-2848,Y=-7;
    static volatile int n;
    static Mob boss;
    static final Set<String> photos=new HashSet<>();
    public CourtProbe(){MinecraftForge.EVENT_BUS.register(this);}
    static Object call(String name,Object... args)throws Exception{
        for(var m:boss.getClass().getDeclaredMethods())if(m.getName().equals(name)&&m.getParameterCount()==args.length){
            m.setAccessible(true);return m.invoke(boss,args);
        }
        throw new NoSuchMethodException(name);
    }
    static void begin(String key,ServerPlayer p)throws Exception{
        Object value=Enum.valueOf((Class)Class.forName("pvp.malga.Art"),key);
        call("begin",value,p);
    }
    static void view(ServerPlayer p,int dx,int dy,int dz,float yaw,float pitch){
        p.teleportTo(p.serverLevel(),X+.5+dx,Y+dy,Z+.5+dz,yaw,pitch);
    }
    @SubscribeEvent public void step(TickEvent.ServerTickEvent event)throws Exception{
        if(out.isBlank()||event.phase!=TickEvent.Phase.END||!event.getServer().isSingleplayer())return;
        var list=event.getServer().getPlayerList().getPlayers();
        if(list.size()!=1)return;
        var p=list.get(0);var w=p.serverLevel();int t=++n;
        if(t==2){
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            view(p,0,4,17,180,4);
            for(String id:List.of("malga","aureliacombathud"))System.out.println("[MOD] "+ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion());
        }
        if(!verify&&t==20){
            for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})
                for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=0;y<26;y++){
                    if(Math.max(Math.abs(x),Math.abs(z))==4&&y!=0&&y!=2)continue;
                    w.setBlock(new BlockPos(X+sx*41+x,Y+y,Z+sz*31+z),(y==0?Blocks.DEEPSLATE_TILES:y==2?Blocks.CHISELED_POLISHED_BLACKSTONE:Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState(),2);
                }
            for(int x=-24;x<=24;x++)for(int z=-24;z<=24;z++){
                w.setBlock(new BlockPos(X+x,Y+31,Z+z),Blocks.BLACKSTONE.defaultBlockState(),2);
                if(x%8==0&&z%8==0)w.setBlock(new BlockPos(X+x,Y-1,Z+z),Blocks.SHROOMLIGHT.defaultBlockState(),2);
            }
        }
        var src=p.createCommandSourceStack().withPermission(4);
        if(t==85){
            var dispatcher=w.getServer().getCommands().getDispatcher();
            int result=dispatcher.execute("malga audit",src);
            System.out.println("[AUDIT] "+result);
            if(result!=4)throw new IllegalStateException("pillar audit");
            if(!verify)dispatcher.execute("summon malga:ashen_grand_duke 13824.5 -7 -2847.5 {Rotation:[0f,0f]}",src);
        }
        if(t==105){
            var found=w.getEntitiesOfClass(Mob.class,new AABB(X-64,Y-10,Z-64,X+64,Y+32,Z+64),m->m.getClass().getName().equals("pvp.malga.Duke"));
            boss=found.get(0);
            var tag=new CompoundTag();boss.save(tag);
            System.out.println("[BOSS] count="+found.size()+" id="+boss.getUUID()+" pos="+boss.position()+" hp="+boss.getHealth()+" state="+call("cast"));
            if(found.size()!=1||boss.getTarget()!=null||boss.isNoAi()||boss.getHealth()!=boss.getMaxHealth()||((CompoundTag)call("cast")).getInt("skill")!=0||boss.position().distanceToSqr(X+.5,Y,Z+.5)>.01)throw new IllegalStateException("neutral");
            if(!verify)NbtIo.writeCompressed(tag,Path.of(out,"neutral.dat").toFile());
        }
        if(verify){
            if(t==145)view(p,0,13,76,180,10);
            if(t==201)view(p,-76,5,0,-90,3);
            if(t==257)view(p,76,5,0,90,3);
            if(t==310)System.out.println("[CHECK] verified");
            return;
        }
        if(t==130){
            view(p,0,15,36,180,19);
            boss.setNoAi(true);begin("PILLARS",p);
        }
        if(t>130&&t<=274)call("advance",t-130);
        if(t==275){begin("OVERLOAD",p);call("advance",24);call("advance",40);view(p,0,3,35,180,-17);}
        if(t==294){begin("STAR",p);System.out.println("[CAST] "+call("cast"));}
        if(t>294&&t<=404)call("advance",t-294);
        if(t==405)System.out.println("[CHECK] tested");
    }
    @SubscribeEvent public void render(TickEvent.RenderTickEvent e){
        var mc=Minecraft.getInstance();
        if(out.isBlank()||mc.player==null||e.phase!=TickEvent.Phase.END)return;
        int t=n;
        for(int k:verify?new int[]{128,189,246,300}:new int[]{128,159,207,306,336,361,381,407}){
            if(t>=k&&t<k+4&&photos.add("t"+k)){
                System.out.println("[PHOTO] "+k+" fps="+mc.getFps());
                Screenshot.grab(new java.io.File(out),"t"+k+".png",mc.getMainRenderTarget(),msg->{});
            }
        }
        if(t>(verify?328:425)&&photos.add("done"))mc.stop();
    }
}
