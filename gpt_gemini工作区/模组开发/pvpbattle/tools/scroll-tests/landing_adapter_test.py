"""Execute the exact ScrollLanding.java with a deterministic test world.
The tiny stand-ins model only the queried terrain API; they are NOT Forge mappings or a game server.
"""
from pathlib import Path
import tempfile, subprocess, shutil, sys
root=Path(__file__).resolve().parents[2]
with tempfile.TemporaryDirectory() as tmp:
    work=Path(tmp)
    def put(name,body):
        pkg,cls=name.rsplit('.',1); path=work/(name.replace('.','/')+'.java'); path.parent.mkdir(parents=True,exist_ok=True)
        path.write_text('package '+pkg+';\n'+body,encoding='utf-8')
    put('net.minecraft.core.BlockPos','public record BlockPos(int getX,int getY,int getZ) {}')
    put('net.minecraft.core.Direction','public enum Direction { UP }')
    put('net.minecraft.tags.BlockTags','public class BlockTags { public static final String FIRE="fire"; }')
    put('net.minecraft.world.level.block.Blocks','public class Blocks {'+''.join(' public static final String '+s+'="'+s.lower()+'";' for s in 'MAGMA_BLOCK CACTUS SWEET_BERRY_BUSH WITHER_ROSE CAMPFIRE SOUL_CAMPFIRE POWDER_SNOW NETHER_PORTAL END_PORTAL END_GATEWAY POINTED_DRIPSTONE COBWEB BUBBLE_COLUMN'.split())+'}')
    put('net.minecraft.world.phys.Vec3','public record Vec3(double x,double y,double z){public static final Vec3 ZERO=new Vec3(0,0,0);}')
    put('net.minecraft.world.phys.AABB','public class AABB {public final double minX,minY,minZ,maxX,maxY,maxZ;public AABB(double a,double b,double c,double d,double e,double f){minX=a;minY=b;minZ=c;maxX=d;maxY=e;maxZ=f;} public boolean intersects(AABB o){ return minX<o.maxX && maxX>o.minX && minY<o.maxY && maxY>o.minY && minZ<o.maxZ && maxZ>o.minZ;}}')
    put('net.minecraft.world.entity.Entity','public class Entity {public boolean alive=true,spect=false;public boolean isAlive(){return alive;} public boolean isSpectator(){return spect;}}')
    put('net.minecraft.world.entity.LivingEntity','public class LivingEntity extends Entity {}')
    put('net.minecraft.world.level.block.state.BlockState', """
import net.minecraft.core.*; import net.minecraft.server.level.ServerLevel;
public record BlockState(String id,boolean solid,boolean fluid){
 public boolean isFaceSturdy(ServerLevel w,BlockPos pos,Direction dir){return solid;}
 public boolean is(String s){return id.equals(s);}
 public record Fluid(boolean isEmpty){}
 public Fluid getFluidState(){return new Fluid(!fluid);}
}
""")
    put('net.minecraft.server.level.ServerLevel', """
import java.util.*; import java.util.function.Predicate; import net.minecraft.core.BlockPos; import net.minecraft.world.entity.*; import net.minecraft.world.phys.AABB; import net.minecraft.world.level.block.state.BlockState;
public class ServerLevel {
 public final Random random=new Random(882);
 public boolean loaded=true,occupied=false,spectatorOccupant=false,solidWall=false; public int reads=0,chunkChecks=0;
 public int ymin=-64,ymax=320,ground=63; public double borderSize=1e6;
 public String material="stone",feet="air"; public boolean fluidFloor,fluidFeet,support=true;
 public int getMinBuildHeight(){return ymin;}public int getMaxBuildHeight(){return ymax;}
 public ServerLevel getWorldBorder(){return this;} public double getMinX(){return -borderSize;}public double getMinZ(){return -borderSize;}public double getMaxX(){return borderSize;}public double getMaxZ(){return borderSize;}
 public ServerLevel getChunkSource(){return this;}public Object getChunkNow(int x,int z){chunkChecks++;return loaded?this:null;}
 public BlockState getBlockState(BlockPos p){if(!loaded)throw new AssertionError("read unloaded world");reads++;return p.getY()==ground ? new BlockState(material,support,fluidFloor):new BlockState(feet,false,fluidFeet);}
 public boolean noCollision(Entity actor,AABB b){if(actor!=null)throw new AssertionError("spectator passed to collision query");return !solidWall;}
 public List<Entity> getEntities(Entity excluded,AABB b,Predicate<Entity> predicate){var e=new LivingEntity();e.spect=spectatorOccupant;return occupied && predicate.test(e)? List.of(e):List.of();}
}
""")
    put('net.minecraft.server.level.ServerPlayer', """
import net.minecraft.core.BlockPos; import net.minecraft.world.entity.LivingEntity; import net.minecraft.world.phys.Vec3;
public class ServerPlayer extends LivingEntity {public ServerLevel world=new ServerLevel();public int x=0,y=64,z=0;public boolean riding=true,hurtMarked; public double fallDistance=3;public Vec3 velocity=new Vec3(1,1,1); public double dx,dy,dz; public final C connection=new C();
public class C { public void teleport(double x,double y,double z,float a,float b){dx=x;dy=y;dz=z;}}
public ServerLevel serverLevel(){return world;} public BlockPos blockPosition(){return new BlockPos(x,y,z);} public float getBbWidth(){return .6f;}public float getBbHeight(){return 1.8f;}public float getYRot(){return 0;}public float getXRot(){return 0;}public void stopRiding(){riding=false;}public void setDeltaMovement(Vec3 v){velocity=v;}
}
""")
    put('pvp.pvpbattle.ArenaBounds','class ArenaBounds {static boolean inside=true,hall=false;static boolean insideXZ(int x,int z){return inside;}static boolean insideCathedral(double x,double z){return hall;}}')
    put('pvp.pvpbattle.BattleManager','class BattleManager {static boolean circle=true;static boolean scrollCircleSafe(double x,double z,double r){return circle;}}')
    put('pvp.pvpbattle.LandingTest', """
import net.minecraft.server.level.*; import net.minecraft.world.phys.Vec3; import java.util.*;
public class LandingTest {
 static int checks; static void ok(String s,boolean p){if(!p)throw new AssertionError(s);checks++;System.out.println("PASS terrain "+s);}
 public static void main(String[] args){var a=new ServerPlayer();var t=new ServerPlayer();var w=a.world;
 var pos=ScrollLanding.find(a,t);ok("dry flat ground",pos!=null && pos.y()==64 && pos.x()*pos.x()+pos.z()*pos.z()>=4);
 w.loaded=false;w.reads=0;w.chunkChecks=0;ok("no forced read or generation",ScrollLanding.find(a,t)==null && w.reads==0 && w.chunkChecks>0);w.loaded=true;
 w.support=false;ok("void or unsupported",ScrollLanding.find(a,t)==null);w.support=true;
 w.fluidFloor=true;ok("waterlogged or lava floor",ScrollLanding.find(a,t)==null);w.fluidFloor=false;
 w.fluidFeet=true;ok("fluid at body",ScrollLanding.find(a,t)==null);w.fluidFeet=false;
 for(String id:List.of("magma_block","campfire","soul_campfire","cactus","sweet_berry_bush","powder_snow","pointed_dripstone","fire","nether_portal","end_portal","end_gateway","wither_rose","cobweb","bubble_column")){w.material=id;ok(id+" support",ScrollLanding.find(a,t)==null);w.material="stone";w.feet=id;ok(id+" body",ScrollLanding.find(a,t)==null);w.feet="air";}
 w.occupied=true;ok("occupied enemy/teammate",ScrollLanding.find(a,t)==null);w.spectatorOccupant=true;ok("spectator no physical occupancy",ScrollLanding.find(a,t)!=null);w.occupied=false;
 w.solidWall=true;ok("blocked headroom; spectator collision bypass disabled",ScrollLanding.find(a,t)==null);w.solidWall=false;
 w.borderSize=1;ok("outside world border",ScrollLanding.find(a,t)==null);w.borderSize=1e6;
 ArenaBounds.inside=false;ok("outside city",ScrollLanding.find(a,t)==null);ArenaBounds.inside=true;
 ArenaBounds.hall=true;ok("in cathedral lobby",ScrollLanding.find(a,t)==null);ArenaBounds.hall=false;
 BattleManager.circle=false;ok("storm rejects",ScrollLanding.find(a,t)==null);BattleManager.circle=true;
 w.ymax=65;ok("insufficient world height",ScrollLanding.find(a,t)==null);w.ymax=320;
 w.ymin=64;ok("outside build floor",ScrollLanding.find(a,t)==null);w.ymin=-64;
 ScrollLanding.move(t,pos);ok("centered teleport stops riding and fall velocity",!t.riding && t.fallDistance==0 && t.velocity.equals(Vec3.ZERO) && t.hurtMarked && t.dx==pos.x()+0.5 && t.dy==pos.y() && t.dz==pos.z()+0.5);
 System.out.println("TERRAIN_ASSERTIONS="+checks);}
}
""")
    sources=[str(x) for x in work.rglob('*.java')]+[str(root/'src/main/java/pvp/pvpbattle'/n) for n in ['ScrollRules.java','ScrollLanding.java']]
    compiler=['javac'] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
    r=subprocess.run(compiler+['--release','17','-encoding','UTF-8','-d',str(work),*sources],capture_output=True,text=True)
    if r.returncode and 'release version 17 not supported' in r.stderr:
        subprocess.run(compiler+['-source','17','-target','17','-encoding','UTF-8','-d',str(work),*sources],check=True)
    elif r.returncode: sys.exit(r.stderr)
    subprocess.run(['java','-ea','-cp',str(work),'pvp.pvpbattle.LandingTest'],check=True)
