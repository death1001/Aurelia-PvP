package pvp.pvpbattle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.pvpbattle.CombatReadabilityClient;
import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.UUID;

/**
 * Thin true-width rim added to existing beam vertices; no invented beam, independent cue tracker,
 * target finder, new packet, world-space prediction or through-wall layer. Optional Saiyan 1.0.0.
 */
@Pseudo
@Mixin(targets="pvp.saiyan.client.SaiyanVfxRenderer",remap=false)
public abstract class SaiyanBeamReadabilityMixin {
    @Unique private static Object aurelia$cue;
    @Unique private static Field aurelia$type,aurelia$radius,aurelia$caster;
    @Unique private static boolean aurelia$rimsDisabled;
    @Unique private static long aurelia$rimDraws; // Rendered-beam observation used by the isolated QA only.

    @Inject(method="onRenderLevel",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$start(RenderLevelStageEvent e,CallbackInfo ci){aurelia$cue=null;}
    // Pass through the exact original iterator element; do not call next a second time or alter the list.
    @Redirect(method="onRenderLevel",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",remap=false),
               require=0,remap=false)
    private static Object aurelia$record(Iterator<?> iterator){Object next=iterator.next();aurelia$cue=next;return next;}
    @Inject(method="onRenderLevel",at=@At("RETURN"),require=0,remap=false)
    private static void aurelia$end(RenderLevelStageEvent e,CallbackInfo ci){aurelia$cue=null;}

    @Inject(method="renderBeam",at=@At("HEAD"),require=0,remap=false)
    private static void aurelia$beam(PoseStack poses,VertexConsumer vc,Vec3 camera,Vec3 start,Vec3 dir,float coreRadius,
            float length,float fade,float r1,float g1,float b1,float r2,float g2,float b2,float time,CallbackInfo ci){
        Object cue=aurelia$cue;aurelia$cue=null;
        if(cue==null||aurelia$rimsDisabled||length<.02f||length>256||!Float.isFinite(length)||!Float.isFinite(fade)||fade<=0)return;
        try{
            if(!CombatReadabilityClient.showWarnings())return;
            if(aurelia$type==null){
                Class<?> c=cue.getClass();if(!c.getName().equals("pvp.saiyan.client.SaiyanVfxRenderer$ActiveCue"))return;
                aurelia$radius=c.getDeclaredField("radius");aurelia$radius.setAccessible(true);
                aurelia$caster=c.getDeclaredField("casterId");aurelia$caster.setAccessible(true);
                aurelia$type=c.getDeclaredField("type");aurelia$type.setAccessible(true);
            }
            if(aurelia$type.getInt(cue)!=1)return; // only VFX_BEAM, not the separately authored scatter bolts.
            float radius=aurelia$radius.getFloat(cue);UUID id=(UUID)aurelia$caster.get(cue);
            if(!(radius>coreRadius+.03f)||radius>32||!Float.isFinite(radius)||id==null)return;
            Minecraft mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||mc.player.isSpectator())return;
            Player owner=mc.level.getPlayerByUUID(id);
            if(owner==null||!owner.isAlive()||owner.isInvisibleTo(mc.player)||
                (owner!=mc.player&&!mc.player.hasLineOfSight(owner)))return;
            // Native first-person attenuation is preserved. Its offset is already baked into start/length.
            boolean self=owner==mc.player;
            float ally=(!self&&CombatReadabilityClient.friendly(owner))?
                       Math.max(0,Math.min(1,CombatReadabilityClient.allyVfxOpacity())):1f;
            if(ally<=0)return;
            float alpha=Math.min(.54f,.54f*fade)*ally;
            if(alpha<.012f)return;
            Vec3 n=dir.normalize();if(n.lengthSqr()<.99)return;
            Vec3 u=n.cross(Math.abs(n.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
            Vec3 v=n.cross(u).normalize(),o=start.subtract(camera);
            // Entire overlay uses the native (depth-tested) translucent type/buffer. No buffer flush or GL-state change.
            float rr=.52f+.48f*r2,gg=.52f+.48f*g2,bb=.52f+.48f*b2;
            double half=Math.min(.05,radius*.055);
            var pose=poses.last();
            // Three dashed rings, not an opaque tube. Last ring never extends beyond native wall-clipped end.
            for(int j=0;j<3;j++){
                double z=length*(j==0?.04:j==1?.53:.985);Vec3 ring=o.add(n.scale(z));
                for(int i=0;i<24;i++){
                    if(i%3==2)continue;
                    double a=2*Math.PI*i/24,b=2*Math.PI*(i+1)/24;
                    Vec3 d0=u.scale(Math.cos(a)).add(v.scale(Math.sin(a))),d1=u.scale(Math.cos(b)).add(v.scale(Math.sin(b)));
                    aurelia$vertex(vc,pose,ring.add(d0.scale(radius-half)),n,rr,gg,bb,alpha);
                    aurelia$vertex(vc,pose,ring.add(d0.scale(radius+half)),n,rr,gg,bb,alpha);
                    aurelia$vertex(vc,pose,ring.add(d1.scale(radius+half)),n,rr,gg,bb,alpha);
                    aurelia$vertex(vc,pose,ring.add(d1.scale(radius-half)),n,rr,gg,bb,alpha);
                }
            }
            // Four narrow rails: establish the footprint between rings without filling first-person view.
            for(int i=0;i<4;i++){
                double a=Math.PI*.25+i*Math.PI*.5;
                Vec3 radial=u.scale(Math.cos(a)).add(v.scale(Math.sin(a))),tan=n.cross(radial).scale(half*.55);
                Vec3 p0=o.add(radial.scale(radius)),p1=p0.add(n.scale(length));
                aurelia$vertex(vc,pose,p0.subtract(tan),radial,rr,gg,bb,alpha*.56f);
                aurelia$vertex(vc,pose,p0.add(tan),radial,rr,gg,bb,alpha*.56f);
                aurelia$vertex(vc,pose,p1.add(tan),radial,rr,gg,bb,alpha*.56f);
                aurelia$vertex(vc,pose,p1.subtract(tan),radial,rr,gg,bb,alpha*.56f);
            }
            aurelia$rimDraws++;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            aurelia$rimsDisabled=true;LogUtils.getLogger().warn("Aurelia: optional Saiyan beam rim disabled; native beam preserved",ex);
        }
    }
    @Unique private static void aurelia$vertex(VertexConsumer vc,PoseStack.Pose pose,Vec3 p,Vec3 normal,float r,float g,float b,float a){
        vc.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z).color(r,g,b,a).uv(.5f,.5f)
          .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xf000f0)
          .normal(pose.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
    }
}
