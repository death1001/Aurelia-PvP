package pvp.banquet67.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** One atlas and one batch for the whole theatre. Coordinates are camera relative. */
final class BanquetHall {
    static final RenderType TYPE = RenderType.entityTranslucent(
            new ResourceLocation("banquet67","textures/gui/hall.png"));
    private final Matrix4f matrix;
    private final VertexConsumer out;
    private float x,y,z,opacity;
    private static final float TAU = Mth.TWO_PI;
    private static final int WHITE=0xffffff, HOT=0xff586a;

    BanquetHall(Matrix4f matrix, VertexConsumer out) {
        this.matrix=matrix;
        this.out=out;
    }

    private void vertex(float a,float b,float c,float u,float v,int rgb,float alpha) {
        out.vertex(matrix,x+a,y+b,z+c).color((rgb>>16)&255,(rgb>>8)&255,rgb&255,(int)(255*alpha*opacity))
            .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(0,1,0).endVertex();
    }

    // A tapered strip shared by the curtains, chandelier chains and the descending cloche.
    private void strip(int tex,float cx,float cz,float a,float b,float bottom,float top,
                       float rb,float rt,int color,float alpha) {
        float u=(tex%4)*.25F+.001F,v=(tex/4)*.25F+.001F;
        float ca=Mth.cos(a),sa=Mth.sin(a),cb=Mth.cos(b),sb=Mth.sin(b);
        vertex(cx+ca*rb,bottom,cz+sa*rb,u,v+.248F,color,alpha);
        vertex(cx+cb*rb,bottom,cz+sb*rb,u+.248F,v+.248F,color,alpha);
        vertex(cx+cb*rt,top,cz+sb*rt,u+.248F,v,color,alpha);
        vertex(cx+ca*rt,top,cz+sa*rt,u,v,color,alpha);
    }

    private void band(int t,float cx,float cz,float bottom,float top,float rb,float rt,int n,float spin,int color,float alpha) {
        for(int i=0;i<n;i++) strip(t,cx,cz,spin+TAU*i/n,spin+TAU*(i+1)/n,bottom,top,rb,rt,color,alpha);
    }

    private void flat(int t,float cx,float cy,float cz,float r,float spin,float alpha) {
        float u=t%4*.25F+.001F,v=t/4*.25F+.001F,c=Mth.cos(spin)*r,s=Mth.sin(spin)*r;
        vertex(cx-c+s,cy,cz-c-s,u,v,WHITE,alpha);
        vertex(cx+c+s,cy,cz-c+s,u+.248F,v,WHITE,alpha);
        vertex(cx+c-s,cy,cz+c+s,u+.248F,v+.248F,WHITE,alpha);
        vertex(cx-c-s,cy,cz+c-s,u,v+.248F,WHITE,alpha);
    }

    private static float ease(float t) {
        t=Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    void draw(float x,float y,float z,float r,float age,int lod) {
        this.x=x;this.y=y;this.z=z;
        opacity=ease(age/10)*ease((620-age)/17);
        if(opacity<=0)return;
        float open=ease(age/38), roof=10*open;
        int light=age>=500 && age<562 ? HOT : WHITE;
        int sides=lod==2?8:4;
        for(int i=0;i<12;i++) {
            float a=i*TAU/12,b=a+TAU/12,mid=(a+b)/2;
            float px=Mth.cos(a)*r,pz=Mth.sin(a)*r;
            float h=10*ease((age-i%3*4)/28);
            band(1,px,pz,0,h,.42F,.36F,sides,a,light,.7F);
            if(lod>0) {
                band(10,px,pz,h-.45F,h,.42F,.75F,sides,a,WHITE,.95F);
                band(10,px,pz,.04F,.62F,.65F,.43F,sides,a,WHITE,.83F);
            }
            strip(0,0,0,a,b,roof-6.8F*open,roof,r,r,light,.9F);
            strip(10,0,0,a,b,roof,roof+.23F,r,r,WHITE,.92F);
            if(i%3==0) strip(2,0,0,mid-.15F,mid+.15F,roof-4,roof+.76F,r-.85F,r-.85F,WHITE,.98F);
            if(lod==0)continue;
            float angle=mid+age*.004F;
            float dx=Mth.cos(angle)*r*.73F,dz=Mth.sin(angle)*r*.73F;
            float lift=2.95F+.37F*Mth.sin(age*.07F+i)+ease((age-500)/50)*6;
            strip(i%2==0?5:6,0,0,angle-.055F,angle+.055F,lift,lift+2.4F,r*.72F,r*.72F,light,.77F);
            if(lod==2) {
                float q=age*.029F+i;
                strip(8,dx,dz,q,q+3.14F,lift-.48F,lift+.57F,.46F,.46F,WHITE,.84F);
            }
            if(i%2==1) continue;
            float cx=Mth.cos(mid)*r*.61F,cz=Mth.sin(mid)*r*.61F;
            float lamp=roof-2.3F+.21F*Mth.sin(age*.044F+i);
            int lampColor=age<8+i*2?0x553239:light;
            band(10,cx,cz,lamp,roof,.08F,.065F,4,0,WHITE,.88F);
            band(4,cx,cz,lamp-1.63F,lamp,1.17F,1.17F,sides,age*.009F,lampColor,.94F);
            band(4,cx,cz,lamp-2.1F,lamp-.87F,.55F,.64F,sides,-age*.012F,lampColor,.94F);
            if(lod==2)band(15,cx,cz,0,lamp-.75F,2.45F,.77F,8,0,lampColor,.095F);
            float table=1.17F+.13F*Mth.sin(age*.071F+i);
            cx*=1.33F;cz*=1.33F;
            band(13,cx,cz,table-.69F,table,1.2F,1.12F,sides,0,WHITE,.63F);
            flat(11,cx,table+.02F,cz,1.16F,mid,.89F);
            flat(11,cx,table+.24F,cz,.46F,age*.026F,.98F);
            strip(9,cx+.65F,cz,mid,mid+3.14F,table,table+.72F,.3F,.3F,WHITE,.94F);
        }
        flat(3,0,.066F,0,r*.93F*open,age*.003F,.59F);
        flat(3,0,.09F,0,3.35F,-age*.013F,.94F);
        if(age<500)return;
        float charge=ease((age-500)/45),slam=ease((age-558)/6);
        int segments=lod==0?16:36;
        for(int i=-1;i<=1;i+=2)
            flat(3,i*r*.38F,.15F,0,r*.48F*charge,i*age*.032F,.88F);
        float rim=13-12.8F*slam;
        float radius=r*charge;
        if(age<583) {
            float alpha=(1-ease((age-568)/15))*.76F;
            band(10,0,0,rim,rim+.5F,radius,radius,segments,0,WHITE,alpha);
            for(int j=0;j<5;j++){
                float a=j*.3F,b=a+.3F;
                band(7,0,0,rim+.5F+8*Mth.sin(a),rim+.5F+8*Mth.sin(b),
                        radius*Mth.cos(a),radius*Mth.cos(b),segments,age*.01F,WHITE,alpha*.76F);
            }
            float neck=radius*Mth.cos(1.5F);
            band(10,0,0,rim+8.45F,rim+9.4F,neck,neck*.75F,segments,0,WHITE,alpha);
            band(10,0,0,rim+9.4F,rim+9.66F,neck*.75F,0,segments,0,WHITE,alpha);
        }
        if(age>=560) {
            float wave=ease((age-560)/19);
            band(15,0,0,0,2.8F,r*wave,r*wave,segments,0,HOT,1-wave);
            band(10,0,0,.21F,.37F,r*wave,r*wave+.3F,segments,0,WHITE,1-wave);
            for(int i=0;i<6;i++) {
                float a=i*TAU/6,run=6*(1-ease((age-560)/16));
                strip(12,0,0,a-.11F,a+.11F,.2F,3.3F,run,run,WHITE,1-wave);
            }
        }
    }
}
