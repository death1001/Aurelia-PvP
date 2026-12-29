package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.*;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.GeoBone;
import static pvp.eclipseking.client.Radiance.*;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class CoronationFX {
    static int life(int kind){return kind==1?82:kind==2?24:kind==3?38:64;}
    static boolean visible(Crowning.Scene scene){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(scene.at())>2304)return false;
        if(scene.id().equals(mc.player.getUUID()))return true;
        int count=0;
        for(var entry:Crowning.scenes.values()){
            if(entry.kind()<4 && !entry.id().equals(mc.player.getUUID()) && ++count>4)return false;
            if(entry==scene)return true;
        }
        return false;
    }
    @SubscribeEvent public static void replace(RenderPlayerEvent.Pre e){
        var scene=Crowning.scenes.get(e.getEntity().getUUID());
        if(scene!=null && scene.kind()==1 && visible(scene) && scene.dimension().equals(e.getEntity().level().dimension().location().toString()) && e.getEntity().level().getGameTime()-scene.start()>=43
            && !KingSync.clientActive(scene.id()) && GeckoLibCache.getBakedModels().containsKey(KingRenderer.GEO)) e.setCanceled(true);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || Crowning.scenes.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return;
        long now=mc.level.getGameTime();
        var camera=e.getCamera().getPosition();
        var p=e.getPoseStack();
        var it=Crowning.scenes.values().iterator();
        while(it.hasNext()){
            var scene=it.next(); int k=scene.kind();
            float t=(now-scene.start())+e.getPartialTick();
            if(t>=life(k) || t< -5 || !scene.dimension().equals(mc.level.dimension().location().toString())){it.remove();continue;}
            if(camera.distanceToSqr(scene.at())>2304 || t<0)continue;
            boolean self=scene.id().equals(mc.player.getUUID());
            if(k<4 && !visible(scene))continue;
            var q=scene.at().subtract(camera);
            boolean first=mc.options.getCameraType().isFirstPerson() && (self || k>=4);
            p.pushPose();
            try {
                p.translate(q.x,q.y,q.z);
                var actor=mc.level.getPlayerByUUID(scene.id());
                float yaw=k==1 && actor!=null?actor.yBodyRot:scene.yaw();
                p.mulPose(Axis.YP.rotationDegrees(180-yaw));
                int color=k==5?ICE:GOLD;
                double opacity=smooth(t/6)*smooth((life(k)-t)/10);
                if(k==1){
                    var disk=batch.getBuffer(RoyalVisuals.SOLID);
                    for(int j=0;j<48;j++){
                        double a=j*Math.PI/24,b=a+Math.PI/24;
                        RoyalVisuals.face(p,disk,HalberdFX.arc(a,1.14,.028),HalberdFX.arc(b,1.14,.028),
                            HalberdFX.arc(b,1.79,.028),HalberdFX.arc(a,1.79,.028),0x180d1a,(int)(opacity*178));
                    }
                    seal(p,0,.048,0,2.35-.65*smooth(t/23),t,GOLD,opacity);
                    ring(p,1.76,.065,.09,t,GOLD,opacity,48);
                    if(!first){
                        if(t>=17 && t<61){
                            p.pushPose();p.translate(0,2.61,1.25);p.scale(.83f,.83f,.83f);p.mulPose(Axis.YP.rotationDegrees(180));
                            RoyalVisuals.lion(p,batch.getBuffer(RoyalVisuals.SOLID),(float)(164*smooth((t-17)/9)*smooth((61-t)/13)));
                            p.popPose();
                        }
                        if(t>=20){p.pushPose();p.scale(KingScale.BODY,KingScale.BODY,KingScale.BODY);armor(p,t);p.popPose();}
                        if(t>=58){
                            p.pushPose();
                            p.translate(KingScale.body(.87),KingScale.body(1.37)+4.4*(1-smooth((t-58)/18)),0);p.scale(KingScale.BODY,KingScale.BODY,KingScale.BODY);
                            p.mulPose(Axis.ZP.rotation(-.33f));p.mulPose(Axis.YP.rotation(1.46f));
                            mc.getItemRenderer().renderStatic(new ItemStack(EclipseKing.WEAPON.get()),ItemDisplayContext.NONE,
                                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,p,batch,mc.level,0);
                            p.popPose();
                        }
                    }
                } else if(k==2){
                    ring(p,.45+4.6*smooth(t/24),.09,.19,t,color,opacity,64);
                    ash(p,1.6,2.35,t,color,opacity,1);
                } else {
                    if(k>=4) {
                        seal(p,0,.056,0,2.8,t,color,opacity);
                        ring(p,2.6,.12,.14,t,color,opacity,48);
                    }
                    for(int i=0;i<8;i++){
                        double angle=i*Math.PI/4+t*.024;
                        double r=k==3?.8+2.7*t/38:2.18;
                        double x=r*Math.cos(angle),z=r*Math.sin(angle);
                        double y=k==3?Math.max(.09,2.44+.67*Math.sin(angle)+.08*t-.005*t*t):.25+2.9*smooth((t-i*2)/45);
                        if(k==3 || k==5) {
                            p.pushPose();p.translate(x,y,z);
                            p.mulPose(Axis.ZP.rotation((float)(angle+t*.08)));
                            var b=batch.getBuffer(RoyalVisuals.SOLID);
                            for(int j=0;j<4;j++){
                                double a=j*Math.PI/2;
                                var left=RoyalVisuals.pt(Math.cos(a)*.11,0,Math.sin(a)*.11);
                                var right=RoyalVisuals.pt(-Math.sin(a)*.11,0,Math.cos(a)*.11);
                                RoyalVisuals.tri(p,b,left,right,RoyalVisuals.pt(0,.36,0),color,(int)(240*opacity));
                                RoyalVisuals.tri(p,b,left,right,RoyalVisuals.pt(0,-.26,0),k==3?0x764126:BLUE,(int)(230*opacity));
                            }
                            p.popPose();
                        }
                        cross(p,STAR,x,y,z,.36,angle,color,opacity*.32);
                        if(k==4)spire(p,x,0,z,.13,y,t,color,opacity*.32,1);
                    }
                }
            } finally {p.popPose();}
        }
        end();
    }
    static void armor(PoseStack p,float t){
        var model=GeckoLibCache.getBakedModels().get(KingRenderer.GEO);
        if(model==null)return;
        var b=batch.getBuffer(RenderType.entityCutoutNoCull(KingRenderer.BASE));
        for(var root:model.topLevelBones()) piece(p,b,root,t);
    }
    static void piece(PoseStack p,VertexConsumer out,GeoBone bone,float t){
        String n=bone.getName();
        int start=switch(n){
            case "leg_l"->20;case "leg_r"->24;case "body"->32;case "arm_r"->36;case "arm_l"->38;
            case "head"->42;case "lion_crown"->45;case "cape"->49;
            default->n.startsWith("sun_shard_")?42+4*(n.charAt(n.length()-1)-'0'):0;
        };
        if(t<start)return;
        p.pushPose();
        if(n.equals("arm_r"))p.translate(1.125,0,0);
        if(n.equals("arm_l"))p.translate(-1.125,0,0);
        if(start>0){
            double s=1-smooth((t-start)/8);
            if(n.startsWith("sun_shard_")) p.translate(s*bone.getPivotX()/16,s*(bone.getPivotY()-40)/16,s*.65);
            else p.translate(0,s*.58,0);
        }
        KingRenderer.compactOrnaments(p,bone);
        KingRenderer.INSTANCE.renderCubesOfBone(p,bone,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,1,1,1);
        for(var child:bone.getChildBones())piece(p,out,child,t);
        p.popPose();
    }
}
