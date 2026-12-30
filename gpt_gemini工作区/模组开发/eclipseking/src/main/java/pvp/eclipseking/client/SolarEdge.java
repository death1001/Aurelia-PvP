package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;

/** One swept blade per visible wielder. Points are sampled after both wrist solves,
 * in model space, so camera motion cannot pull the leading edge away from the OBJ. */
final class SolarEdge {
    private static final Map<AbstractClientPlayer,SolarEdge> active=new WeakHashMap<>();
    private record Slice(float time,Vector3f tip,Vector3f shaft){}
    private final ArrayDeque<Slice> history=new ArrayDeque<>(28);
    private static final float[] bands={0,.07f,.16f,.27f,.49f,.78f,.91f,1};
    private static final int[] colors={0xff8b30,0xfff0ac,0xffb333,0x9c2915,0x241321,0x100d19,0xed8123,0x360f19};
    private static final int[] opacity={0,255,255,248,241,216,177,0};
    private static final float[] widths={0,.68f,.83f,1.10f,.54f,.91f};
    private static final float[] durations={0,3.1f,3.6f,4.6f,3.2f,4.1f};
    private int move;
    static void reset(AbstractClientPlayer actor){active.remove(actor);}
    static void draw(AbstractClientPlayer actor,PoseStack root,PoseStack grip,MultiBufferSource out,
                     NativeSpearPose nativePose,KingPose pose){
        int cut=nativePose==null?0:nativePose.cut;
        if(cut==0||nativePose.elapsed<.105f||nativePose.elapsed>nativePose.contact+.24f){
            active.remove(actor);return;
        }
        float time=pose.clock();
        Matrix4f item=new Matrix4f(root.last().pose()).invertAffine().mul(grip.last().pose());
        Vector3f tip=item.transformPosition(new Vector3f(0,2.15625f,0));
        Vector3f axis=item.transformDirection(new Vector3f(0,1,0)).normalize();
        if(!tip.isFinite()||!axis.isFinite())return;
        var trail=active.computeIfAbsent(actor,k->new SolarEdge());
        trail.ridge(grip,out,cut,Mth.clamp((nativePose.contact+.20f-nativePose.elapsed)*6,0,1));
        trail.emit(root,out,cut,new Slice(time,tip,axis),nativePose.elapsed-nativePose.contact);
    }
    // The thrust can be viewed end-on. A faceted sleeve keeps a bright cutting line
    // even when the swept area projects to a single pixel.
    private void ridge(PoseStack grip,MultiBufferSource out,int cut,float fade){
        var buf=out.getBuffer(RoyalVisuals.SOLID);
        float span=cut==4?.20f:cut==3?.17f:.115f;
        for(int j=0;j<8;j++){
            double a=j*Math.PI/4,b=(j+1)*Math.PI/4;
            int color=switch(j%4){case 0->0xffda73;case 1->0x341324;case 2->0xff661f;default->0xffb328;};
            for(int k=0;k<2;k++){
                point(grip,buf,a,k,span,color,fade);point(grip,buf,b,k,span,color,fade);
                point(grip,buf,b,k+1,span,color,fade);point(grip,buf,a,k+1,span,color,fade);
            }
        }
    }
    private static void point(PoseStack s,VertexConsumer buf,double a,int k,float span,int rgb,float fade){
        float radius=k==1?span:.008f;
        buf.vertex(s.last().pose(),radius*(float)Math.cos(a),k==0?1.14f:k==1?1.79f:2.26f,radius*1.52f*(float)Math.sin(a))
            .color(rgb>>16,rgb>>8&255,rgb&255,(int)((k==0?0:k==1?225:134)*fade)).uv(.5f,.5f)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(s.last().normal(),0,1,0).endVertex();
    }
    private void emit(PoseStack stack,MultiBufferSource out,int cut,Slice head,float release){
        var last=history.peekLast();
        if(move!=cut||last==null||head.time<last.time||head.time-last.time>1.8f)history.clear();
        move=cut;
        float duration=durations[cut],fade=Mth.clamp((.24f-release)*5,0,1);
        while(!history.isEmpty()&&(head.time-history.peekFirst().time>duration||history.size()>=28))history.removeFirst();
        if(!history.isEmpty()&&head.time-history.peekLast().time<.001f)history.removeLast();
        history.addLast(head);
        var buf=out.getBuffer(RoyalVisuals.SOLID);
        Slice prev=null;
        for(Slice cur:history){
            if(prev!=null){
                float a=1-(head.time-prev.time)/duration,b=1-(head.time-cur.time)/duration;
                for(int i=0;i<bands.length-1;i++){
                    vertex(stack,buf,prev,i,a,fade);vertex(stack,buf,cur,i,b,fade);
                    vertex(stack,buf,cur,i+1,b,fade);vertex(stack,buf,prev,i+1,a,fade);
                }
            }
            prev=cur;
        }
    }
    private void vertex(PoseStack s,VertexConsumer buf,Slice p,int i,float life,float fade){
        float w=widths[move]*(.18f+.82f*life);
        float along=.065f-bands[i]*w;
        int rgb=move==3&&i==3?0xff4715:move==2&&i==6?0xff4628:colors[i];
        var t=p.tip;var d=p.shaft;
        buf.vertex(s.last().pose(),t.x+d.x*along,Math.max(.018f,t.y+d.y*along),t.z+d.z*along)
            .color(rgb>>16,rgb>>8&255,rgb&255,(int)(opacity[i]*life*(1.65f-.65f*life)*fade)).uv(.5f,.5f)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(s.last().normal(),0,1,0).endVertex();
    }
}
