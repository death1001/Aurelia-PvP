package pvp.pvpbattle;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Short, depth-tested world outline; bounded, no camera shake or fullscreen tint. */
@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class DangerClient {
    private record Spot(double x,double y,double z){}
    private record Key(UUID caster,int seq){}
    private record Slot(Danger.Cue cue,List<Spot> path){}
    private static final LinkedHashMap<Key,Slot> slots=new LinkedHashMap<>();
    static void receive(Danger.Cue c){
        var w=Minecraft.getInstance().level;if(w==null||!w.dimension().location().toString().equals(c.dimension()))return;
        Key key=new Key(c.caster(),c.seq());Slot was=slots.get(key);if(was!=null&&c.start()<was.cue.start())return;
        if(c.area()==null){if(was!=null&&was.cue.seq()==c.seq())slots.remove(key);return;}
        long now=w.getGameTime();
        if(!c.area().valid()||c.hit()<=now||c.start()>now+20||c.hit()-c.start()<=0||c.hit()-c.start()>200)return;
        if(slots.size()>=16&&!slots.containsKey(key))slots.remove(slots.keySet().iterator().next());
        var pts=new ArrayList<Spot>();var path=c.area().outline();
        for(int i=0;i<path.size();i++){
            var b=path.get(i);
            if(i>0){var a=path.get(i-1);int n=Math.min(256,(int)Math.ceil(Math.hypot(b.x()-a.x(),b.z()-a.z())/1.25));for(int k=1;k<n;k++)pts.add(ground(w,a.x()+(b.x()-a.x())*k/n,c.area().y(),a.z()+(b.z()-a.z())*k/n));}
            pts.add(ground(w,b.x(),c.area().y(),b.z()));
        }slots.put(key,new Slot(c,pts));
    }
    private static Spot ground(Level w,double x,double y,double z){
        BlockPos top=BlockPos.containing(x,y+.95,z);if(!w.hasChunkAt(top))return null;
        for(int i=0;i<4;i++){var p=top.below(i);var shape=w.getBlockState(p).getCollisionShape(w,p);
            double floor=-Double.MAX_VALUE;for(var b:shape.toAabbs())if(x-p.getX()>=b.minX&&x-p.getX()<=b.maxX&&z-p.getZ()>=b.minZ&&z-p.getZ()<=b.maxZ&&p.getY()+b.maxY<=y+1.05)floor=Math.max(floor,p.getY()+b.maxY);
            if(floor>y-2.0)return new Spot(x,floor+.045,z);}
        return null;
    }
    @SubscribeEvent public static void notice(RenderGuiEvent.Post e){var m=Minecraft.getInstance();if(m.level==null||m.player==null||m.player.isSpectator()||m.options.hideGui||m.screen!=null||!PvpBattleConfig.SHOW_DANGER.get())return;long now=m.level.getGameTime();int y=e.getWindow().getGuiScaledHeight()/2-42,x=e.getWindow().getGuiScaledWidth()/2,count=0;String dim=m.level.dimension().location().toString();for(var s:slots.values()){var c=s.cue;if((c.area().shape()!=DangerSpec.Shape.NOTICE&&(c.area().shape()!=DangerSpec.Shape.COLUMN||m.player.getY()-c.area().y()<6))||c.hit()<=now||!dim.equals(c.dimension())||count++>=2)continue;String t="! "+c.skill()+" · "+String.format(java.util.Locale.ROOT,"%.1fs",(c.hit()-now)/20f);var g=e.getGuiGraphics();int w=m.font.width(t);g.fill(x-w/2-5,y-3,x+w/2+5,y+11,0xc31a1515);g.drawCenteredString(m.font,t,x,y,0xffffd698);y-=16;}}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){slots.clear();}
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||slots.isEmpty()||!PvpBattleConfig.SHOW_DANGER.get())return;var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null){slots.clear();return;}
        double now=mc.level.getGameTime()+e.getPartialTick();String dim=mc.level.dimension().location().toString();
        slots.values().removeIf(s->s.cue.hit()<=now||!dim.equals(s.cue.dimension()));
        var source=mc.renderBuffers().bufferSource();var type=RenderType.lines();var eye=e.getCamera().getPosition();var pose=e.getPoseStack().last();
        boolean used=false;
        for(Slot s:slots.values()){var c=s.cue;var a=c.area();if(a.shape()==DangerSpec.Shape.NOTICE)continue;if(mc.player.distanceToSqr(a.x(),a.y(),a.z())>144*144)continue;
            boolean urgent=c.hit()-now<=4,ally=c.friendly();if(ally&&!PvpBattleConfig.SHOW_FRIENDLY_DANGER.get())continue;int rgb=c.color();int r=ally?85:urgent?255:((rgb>>16)&255),g=ally?186:urgent?247:((rgb>>8)&255),b=ally?235:urgent?200:(rgb&255);
            // Short upright ivory ticks make the true boundary legible above Malga's ornate amber sigil.
            for(int j=0;j<s.path.size()-1;j+=Math.max(2,(s.path.size()-1)/16)){
                var t=s.path.get(j);if(t==null)continue;var out=source.getBuffer(type);used=true;
                float xx=(float)(t.x-eye.x),yy=(float)(t.y-eye.y),zz=(float)(t.z-eye.z);
                out.vertex(pose.pose(),xx,yy+.03f,zz).color(ally?24:72,ally?65:37,ally?80:18,ally?65:255).normal(pose.normal(),0,1,0).endVertex();
                out.vertex(pose.pose(),xx,yy+(urgent?.60f:.38f),zz).color(ally?85:255,ally?186:246,ally?235:202,ally?100:255).normal(pose.normal(),0,1,0).endVertex();
            }
            for(int i=1;i<s.path.size();i++){var u=s.path.get(i-1);var v=s.path.get(i);if(u==null||v==null||Math.abs(v.y-u.y)>.75||(!urgent&&i%4==0))continue;
                var n=new Vec3(v.x-u.x,v.y-u.y,v.z-u.z).normalize();var out=source.getBuffer(type);used=true;
                out.vertex(pose.pose(),(float)(u.x-eye.x),(float)(u.y-eye.y),(float)(u.z-eye.z)).color(r,g,b,ally?98:220).normal(pose.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
                out.vertex(pose.pose(),(float)(v.x-eye.x),(float)(v.y-eye.y),(float)(v.z-eye.z)).color(r,g,b,ally?98:220).normal(pose.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
            }
        }if(used)source.endBatch(type);
    }
}


