package pvp.starbolt.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.starbolt.StarboltArrowEntity;
import pvp.starbolt.StarboltMod;
import static pvp.starbolt.client.StarboltDraw.*;

/** Draw in the world pass so a visible trail survives head frustum culling. */
@Mod.EventBusSubscriber(modid=StarboltMod.ID,value=Dist.CLIENT)
public final class StarboltArrowRenderer extends EntityRenderer<StarboltArrowEntity> {
    private record Track(StarboltArrowEntity arrow,Path path) {}
    private static final Map<Integer,Track> tracks=new HashMap<>();

    public StarboltArrowRenderer(EntityRendererProvider.Context ctx){ super(ctx); }
    @Override public ResourceLocation getTextureLocation(StarboltArrowEntity arrow){ return BOLT; }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide && event.getEntity() instanceof StarboltArrowEntity arrow)
            tracks.put(arrow.getId(),new Track(arrow,new Path()));
    }
    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel().isClientSide && event.getEntity() instanceof StarboltArrowEntity arrow)
            tracks.computeIfPresent(arrow.getId(),(id,t)->t.arrow==arrow?null:t);
    }
    static boolean nearbyAnchor(pvp.starbolt.StarboltNet.S2CVfxPacket v){
        if(v.durationTicks()==8 && v.radius()==1f) return false;
        for(Track t:tracks.values()){
            var a=t.arrow;
            if(a.tickCount<=1 && a.getKind()==StarboltArrowEntity.KIND_TETHER && a.getOwner()!=null
               && a.getOwner().getId()==v.casterId() && a.getPosition(0).distanceToSqr(v.x(),v.y(),v.z())<1.44) return true;
        }
        return false;
    }
    static void clear(){ tracks.clear(); }
    static void tick(){
        tracks.values().removeIf(t->t.arrow.isRemoved() || t.arrow.level()!=net.minecraft.client.Minecraft.getInstance().level);
        for(Track t:tracks.values()) t.path.sample(t.arrow.getPosition(0));
    }
    static void draw(StarboltDraw d,float pt){
        for(Track track:tracks.values()){
            StarboltArrowEntity arrow=track.arrow;
            Vec3 p=arrow.getPosition(pt), dir=arrow.getDeltaMovement().normalize();
            if(dir.lengthSqr()<.9 || p.distanceToSqr(d.eye)>192*192) continue;
            boolean heavy=arrow.getKind()==StarboltArrowEntity.KIND_HEAVY;
            boolean anchor=arrow.getKind()==StarboltArrowEntity.KIND_TETHER;
            boolean over=arrow.isOverdrive();
            int color=heavy?GOLD:anchor?LILAC:JADE;
            double len=heavy?1.9:anchor?1.36:1.12, w=heavy?.18:anchor?.14:.095;
            double spin=(arrow.tickCount+pt)*.48;
            Vec3 tail=p.subtract(dir.scale(len)),mid=p.lerp(tail,.5);
            d.opacity=d.first && (p.distanceToSqr(d.eye)<3.24 || arrow.getOwner()==net.minecraft.client.Minecraft.getInstance().player)?.2:1;
            track.path.render(d,p,Vec3.ZERO,w*1.65,color,.91,pt);
            track.path.render(d,p,Vec3.ZERO,w*.46,WHITE,.85,pt);
            if((anchor || over) && p.distanceToSqr(d.eye)<2304){
                Vec3 prev=p;
                double distance=0;
                for(Vec3 next:track.path.points){
                    double length=prev.distanceTo(next);
                    int steps=Math.min(22,(int)Math.ceil(length/.29));
                    for(int j=0;j<steps && distance<9;j++){
                        Vec3 a=prev.lerp(next,j/(double)steps), b=prev.lerp(next,(j+1d)/steps);
                        double step=length/steps, radius=w*(1.2+distance*.04);
                        for(int s=0;s<(anchor?2:1);s++){
                            double theta=spin+distance*2.32+s*Math.PI;
                            d.beam(a.add(radial(dir,theta).scale(radius)),b.add(radial(dir,theta+step*2.32).scale(radius)),
                                .059,anchor?(s==0?JADE:LILAC):GOLD,1-distance/9,1-(distance+step)/9);
                        }
                        distance+=step;
                    }
                    prev=next;
                    if(distance>=9) break;
                }
            }
            if(over){
                track.path.render(d,p,Vec3.ZERO,w*2.9,GOLD,.45,pt);
                d.disc(Layer.BURST,tail,d.look,w*3,spin,GOLD,.95);
            }
            for(int k=0;k<2;k++){
                Vec3 axis=radial(dir,spin+k*Math.PI/2);
                d.panel(Layer.ARROW,mid,dir.scale(len*.5),axis.scale(w),color,.95);
                if(over) d.panel(Layer.ARROW,mid,dir.scale(len*.52),axis.scale(w*1.45),GOLD,.36);
                if(anchor) d.panel(Layer.SHARD,tail,dir.scale(.42),axis.scale(.24),JADE,.9);
            }
            d.gem(p.lerp(tail,.16),dir,len*.18,w*.68,spin,anchor?JADE:color,1);
            d.beam(p,tail,w*.48,WHITE,1,.9);
            if(heavy) d.disc(Layer.RING,p.lerp(tail,.38),dir,.32,spin,GOLD,.88);
            int i=0;
            for(Vec3 point:track.path.points){
                Vec3 spark=point.add(radial(dir,spin+i*2.4).scale(w*1.35));
                if(anchor){
                    Vec3 bend=spark.add(dir.scale(.24)).add(0,.12,0);
                    d.beam(spark,bend,.06,LILAC,.85,.92);
                    d.beam(bend,spark.add(dir.scale(.58)),.05,JADE,.92,.12);
                } else d.disc(Layer.BURST,spark,d.look,w*.84,spin,color,1-i*.13);
                i++;
            }
        }
    }
}


