package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.KingSync;
import java.util.*;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class RoyalVisuals {
    static final RenderType SOLID=HalberdFX.layer("royal_solid");
    static float clamp(float a){return Mth.clamp(a,0,1);}
    static float age(KingSync.SkillView v){return (float)(Minecraft.getInstance().level.getGameTime()-v.start());}
    static boolean current(KingSync.SkillView v){var mc=Minecraft.getInstance();return mc.level!=null && v.dimension().equals(mc.level.dimension().location().toString()) && age(v)>=0 && age(v)<(v.kind()==13?v.end():v.kind()==11?140:v.kind()==12?300:v.kind()==10?40:v.kind()==8?80:v.kind()==9?76:v.kind()==7?32:24);}
    static float poseFrame(KingSync.SkillView v,float dt){float t=age(v)+dt;return v.kind()==7&&v.end()>=0?23+Math.max(0,t-v.end()):t;}
    static KingSync.SkillView action(UUID id){
        for(var v:KingSync.skills())if(v.actor().equals(id)&&current(v)&&pvp.eclipseking.RoyalRecovery.active(v.kind(),v.end(),age(v)))return v;
        return null;
    }
    static Vec3 delta(Vec3 a,Vec3 b){return a.subtract(b);}
    static void translate(PoseStack p,Vec3 a){p.translate(a.x,a.y,a.z);}
    static void ring(PoseStack p,VertexConsumer b,double r,double w,double y,int alpha){HalberdFX.ring(p,b,0,360,r,w,y,0,alpha);}
    static float[] pt(double x,double y,double z){return HalberdFX.p(x,y,z);}
    static void cracks(PoseStack p,VertexConsumer b,double r,int alpha){
        for(int i=0;i<14;i++){
            double a=i*Math.PI/7, s=Math.sin(a),c=Math.cos(a);
            double x=s*r*.16,z=c*r*.16;
            for(int j=1;j<=4;j++){double n=r*(j+.3)/4.3,X=s*n+Math.cos(a)*.26*Math.sin(j*5+i),Z=c*n+Math.sin(a)*.26*Math.cos(j*3+i);
                HalberdFX.crack(p,b,x,z,X,Z,.08,alpha);x=X;z=Z;
            }
        }
    }
    static void orb(PoseStack s,VertexConsumer b,double x,double y,double z,double r,int alpha){
        HalberdFX.quad(s,b,pt(x-r,y+r,z),pt(x+r,y+r,z),pt(x+r,y-r,z),pt(x-r,y-r,z),alpha);
        HalberdFX.quad(s,b,pt(x,y+r,z-r),pt(x,y+r,z+r),pt(x,y-r,z+r),pt(x,y-r,z-r),alpha);
    }
    static void tinted(PoseStack s,VertexConsumer b,float[] p,int color,int alpha){
        b.vertex(s.last().pose(),p[0],p[1],p[2]).color(color>>16&255,color>>8&255,color&255,alpha).uv(.5f,.5f).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(s.last().normal(),0,1,0).endVertex();
    }
    static void face(PoseStack s,VertexConsumer b,float[] a,float[] c,float[] d,float[] e,int color,int alpha){tinted(s,b,a,color,alpha);tinted(s,b,c,color,alpha);tinted(s,b,d,color,alpha);tinted(s,b,e,color,alpha);}
    static void tri(PoseStack s,VertexConsumer b,float[] a,float[] c,float[] d,int color,int alpha){face(s,b,a,c,d,d,color,alpha);}
    static void lion(PoseStack s,VertexConsumer b,float alpha){
        int op=(int)alpha;int gold=0xffca56,dark=0x30202a,edge=0x956030,light=0xffe7aa;
        // Sculptural wedge mane, two-layer crown and swept ears. Apex and muzzle project
        // independently in Z, so the lion remains shaped from the side rather than a billboard.
        for(int i=0;i<12;i++){double a=i*Math.PI/6,w=(i+.5)*Math.PI/6,c=(i+1)*Math.PI/6;float[] A=pt(Math.sin(a)*.86,Math.cos(a)*.87,.32),C=pt(Math.sin(c)*.86,Math.cos(c)*.87,.32),T=pt(Math.sin(w)*1.5,Math.cos(w)*1.48,-.38),B=pt(Math.sin(w)*.83,Math.cos(w)*.82,-.80);
            tri(s,b,A,C,T,i%2==0?gold:edge,op);tri(s,b,A,T,B,dark,op);tri(s,b,C,B,T,edge,op);
        }
        float[] top=pt(0,.93,.37),nose=pt(0,-.25,1.12),jaw=pt(0,-.83,.73);
        for(int k=-1;k<=1;k+=2){float[] brow=pt(k*.66,.46,.62),cheek=pt(k*.82,-.18,.39),mouth=pt(k*.43,-.64,.83);
            tri(s,b,top,brow,nose,gold,op);tri(s,b,brow,cheek,nose,edge,op);tri(s,b,cheek,mouth,nose,dark,op);tri(s,b,mouth,jaw,nose,gold,op);
            tri(s,b,top,pt(k*.83,1.25,.06),brow,dark,op);tri(s,b,brow,pt(k*.83,1.25,.06),pt(k*.56,.76,.11),gold,op);
            face(s,b,pt(k*.11,.26,.92),pt(k*.57,.43,.69),pt(k*.49,.16,.76),pt(k*.13,.13,.98),dark,op);
            tri(s,b,pt(k*.14,.25,.95),pt(k*.51,.35,.77),pt(k*.34,.19,.88),light,op);
        }
        tri(s,b,pt(-.23,-.18,1.15),pt(.23,-.18,1.15),pt(0,-.38,1.16),dark,op);
        for(int i=0;i<9;i++){double a=i*Math.PI/4;float[] A=pt(Math.sin(a)*.66,Math.cos(a)*.65,-.82),B=pt(Math.sin(a+.78)*.66,Math.cos(a+.78)*.65,-.82);tri(s,b,A,B,pt(0,0,-1.05),dark,op);}
    }
    static void spear(PoseStack s,VertexConsumer b,double h,double width,int alpha){
        for(int i=0;i<4;i++){
            double a=i*Math.PI/2,c=(i+1)*Math.PI/2;
            HalberdFX.quad(s,b,pt(0,h-3,0),pt(Math.cos(a)*width,h-1,Math.sin(a)*width),pt(Math.cos(c)*width,h-1,Math.sin(c)*width),pt(0,h+1.2,0),alpha);
        }
    }
    
    static float skyBlend;static UUID skyId;
    static KingSync.SkillView domain(){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return null;
        Vec3 p=mc.gameRenderer.getMainCamera().getPosition();
        for(var v:KingSync.skills())if(current(v)&&v.kind()==12&&age(v)>=40&&Math.hypot(p.x-v.origin().x,p.z-v.origin().z)<=24&&Math.abs(mc.player.position().y-v.origin().y)<=12)return v;
        return null;
    }
    @SubscribeEvent public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent e){
        if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();var d=domain();
        if(mc.level!=null)KingSync.expireSkills(mc.level.dimension().location().toString(),mc.level.getGameTime());
        CourtAudio.update(mc);
        if(mc.level==null){skyBlend=0;skyId=null;return;}
        if(d==null&&skyId!=null&&KingSync.skills().stream().noneMatch(v->v.id().equals(skyId)&&current(v))){skyBlend=0;skyId=null;}
        else if(d==null)skyBlend=Math.max(0,skyBlend-1f/6);
        else{skyId=d.id();skyBlend=Math.min(clamp((age(d)-40)/20),Math.min(clamp((300-age(d))/20),skyBlend+1f/6));}
    }
    @SubscribeEvent public static void fog(ViewportEvent.ComputeFogColor e){
        if(skyBlend<=0)return;
        e.setRed(Mth.lerp(skyBlend*.50f,e.getRed(),.55f));e.setGreen(Mth.lerp(skyBlend*.50f,e.getGreen(),.15f));e.setBlue(Mth.lerp(skyBlend*.50f,e.getBlue(),.11f));
    }
    static void color(BufferBuilder b,PoseStack s,double x,double y,double z,int r,int g,int bl,int a){b.vertex(s.last().pose(),(float)x,(float)y,(float)z).color(r,g,bl,a).endVertex();}
        @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var v=domain();var mc=Minecraft.getInstance();if(mc.player==null||mc.options.hideGui)return;
        if(CrownHUD.current()!=null)return; // active participant has an integrated domain indicator
        if(v==null)return;
        int x=e.getGuiGraphics().guiWidth()/2,y=12;String str="王的领域 · "+String.format(java.util.Locale.ROOT,"%.1fs",Math.max(0,(280-age(v))/20));
        e.getGuiGraphics().drawCenteredString(mc.font,str,x,y,0xfff3bb64);
        if(!mc.level.dimensionType().hasSkyLight())e.getGuiGraphics().drawCenteredString(mc.font,"赤日结界 · 无天空",x,y+11,0xffee795a);
    }
}