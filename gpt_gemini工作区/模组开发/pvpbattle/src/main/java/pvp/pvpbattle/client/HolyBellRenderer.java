package pvp.pvpbattle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import pvp.pvpbattle.HolyBellEntity;

/** All field geometry is derived locally; no particle packets or persistent client entities. */
public final class HolyBellRenderer extends EntityRenderer<HolyBellEntity> {
    private static ResourceLocation asset(String path) { return new ResourceLocation("pvpbattle", path); }
    private static final ResourceLocation FRAME = asset("item/holy_bell_frame"), BOWL = asset("item/holy_bell_chime"),
        ITEM = asset("holy_bell"), MATERIAL = asset("textures/item/holy_bell.png"), FIELD = asset("textures/misc/holy_bell_field.png");
    private static final RenderType INK = RenderType.entityTranslucent(FIELD);
    private static final int N = 96;
    private static final float[] SIN = new float[N+1], COS = new float[N+1];
    static { for(int i=0;i<=N;i++) { double a=i*Math.PI*2/N; SIN[i]=(float)Math.sin(a); COS[i]=(float)Math.cos(a); } }
    private ItemStack sample = ItemStack.EMPTY;
    public HolyBellRenderer(EntityRendererProvider.Context ctx) { super(ctx); shadowRadius = .46f; }
    @Override public ResourceLocation getTextureLocation(HolyBellEntity e) { return MATERIAL; }
    @Override public boolean shouldRender(HolyBellEntity e, Frustum frustum, double x, double y, double z) {
        // The bell can be behind the viewer while the boundary is under their feet.
        double r=e.getFieldRadius()+.75, cx=e.getX(), cy=e.getY(), cz=e.getZ();
        double near=Math.max(0,Math.sqrt(e.distanceToSqr(x,y,z))-r);
        return e.shouldRenderAtSqrDistance(near*near) &&
            frustum.isVisible(new AABB(cx-r,cy-r,cz-r,cx+r,cy+r,cz+r));
    }
    @Override public void render(HolyBellEntity e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        Minecraft mc=Minecraft.getInstance();
        if(sample.isEmpty()) {
            var item=ForgeRegistries.ITEMS.getValue(ITEM);
            if(item!=null) sample=new ItemStack(item);
        }
        float time = Math.min(160, Math.max(0,160-e.getRemainingTicks()+partial));
        if(!sample.isEmpty()) {
            var ir=mc.getItemRenderer(); var mm=mc.getModelManager();
            ps.pushPose(); ps.translate(0,.625,0); ps.scale(1.25f,1.25f,1.25f);
            ir.render(sample,ItemDisplayContext.NONE,false,ps,buffers,light,OverlayTexture.NO_OVERLAY,mm.getModel(FRAME));
            double swing=Math.sin(time*.43)*(6.3*Math.exp(-time*.075)+.38);
            float pivot=15.33f/16-.5f;
            ps.translate(0,pivot,0); ps.mulPose(Axis.ZP.rotationDegrees((float)swing)); ps.translate(0,-pivot,0);
            ir.render(sample,ItemDisplayContext.NONE,false,ps,buffers,light,OverlayTexture.NO_OVERLAY,mm.getModel(BOWL));
            ps.popPose();
        }
        final float r=e.getFieldRadius();
        if(r>.2f && time<160) {
            var sink=buffers.getBuffer(INK); var mat=ps.last().pose();
            // The hard boundary is visible from the first frame. Only its decorative echoes move.
            final int white=0xEBDDFC, amethyst=0x9D6ED9, gold=0xE3BC78, dark=0x45305E;
            final float fade=Math.max(.74f, Math.min(1,(160f-time)/8f));
            final int edge=(int)(234*fade), medium=(int)(155*fade), glow=(int)(74*fade);
            final float charge=1-Math.min(1,time/17f);
            final float y=.15f, rr=slice(r,y);
            var player=mc.player;
            double pdx=player==null?0:player.getX()-e.getX(), pdz=player==null?0:player.getZ()-e.getZ();
            double pdy=player==null?0:player.getY()-e.getY();
            double centerDistance=Math.sqrt(pdx*pdx+pdy*pdy+pdz*pdz);
            boolean far=centerDistance>r+18;

            // Outer white threshold; dark violet weighted base and gold inset crown.
            rail(sink,mat,rr-.18f,y,.18f,0,N,1,dark,edge);
            rail(sink,mat,rr,y+.016f,.066f,0,N,1,white,edge);
            rail(sink,mat,rr-.39f,y+.022f,.055f,0,N,1,amethyst,medium);
            rail(sink,mat,rr-1.1f,y+.008f,.036f,0,N,1,gold,medium);
            // Eye-height latitude etched along the sphere, not a cylindrical solid wall.
            latitude(sink,mat,r,.66f,.064f,0,N,2,amethyst,medium);
            latitude(sink,mat,r,2.7f,.045f,0,N,2,white,medium);
            for(int k=0;k<N;k+=6) {
                float c=COS[k], s=SIN[k], tx=-s,tz=c;
                float x=c*(rr-.7f),z=s*(rr-.7f);
                // Teeth point into the bounded side. Outer side stays clear.
                segment(sink,mat,x+tx*.35f+c*.25f,y+.035f,z+tz*.35f+s*.25f,x-c*.32f,z-s*.32f,.068f,gold,edge);
                segment(sink,mat,x-c*.32f,y+.035f,z-s*.32f,x-tx*.35f+c*.25f,z-tz*.35f+s*.25f,.068f,gold,edge);

                // Floating pointed chapel windows form a sparse perimeter of magical seal pillars.
                // Every stroke follows the actual sphere (inset 0.15), not an imaginary vertical fence.
                double a=k*Math.PI*2/N;
                double gx=(r-.7)*c-pdx,gz=(r-.7)*s-pdz;
                boolean detail=!far && gx*gx+gz*gz<28*28;
                stroke(sink,mat,r,a,-.87f,.3f,-.87f,1.72f,.091f,dark,edge);
                stroke(sink,mat,r,a,.87f,.3f,.87f,1.72f,.091f,dark,edge);
                stroke(sink,mat,r,a,-.87f,1.72f,0,3.36f,.079f,amethyst,edge);
                stroke(sink,mat,r,a,.87f,1.72f,0,3.36f,.079f,amethyst,edge);
                stroke(sink,mat,r,a,-.87f,.3f,.87f,.3f,.060f,gold,edge);
                stroke(sink,mat,r,a,-.87f,1.72f,0,3.36f,.027f,white,edge);
                stroke(sink,mat,r,a,.87f,1.72f,0,3.36f,.027f,white,edge);
                if(detail) {
                    // Broken nested diamond + cross, with gold keystones.
                    stroke(sink,mat,r,a,0,.78f,.48f,1.44f,.043f,gold,edge);
                    stroke(sink,mat,r,a,.48f,1.44f,0,2.28f,.043f,gold,edge);
                    stroke(sink,mat,r,a,0,2.28f,-.48f,1.44f,.043f,gold,edge);
                    stroke(sink,mat,r,a,-.48f,1.44f,0,.78f,.043f,gold,edge);
                    stroke(sink,mat,r,a,0,1.03f,0,1.92f,.033f,white,edge);
                    stroke(sink,mat,r,a,-.24f,1.44f,.24f,1.44f,.033f,white,edge);
                    stroke(sink,mat,r,a,-.69f,.65f,-.69f,1.64f,.026f,amethyst,medium);
                    stroke(sink,mat,r,a,.69f,.65f,.69f,1.64f,.026f,amethyst,medium);
                }
            }
            // Tall sparse meridians end at the sphere's zenith; mostly transparent sky between them.
            for(int k=0;k<N;k+=12) {
                float cx=COS[k],cz=SIN[k],tx=-cz*.045f,tz=cx*.045f;
                for(int i=1;i<24;i+=2) {
                    if(i%8>4)continue;
                    int a=i,b=i+1;
                    float x0=r*COS[a]*cx,z0=r*COS[a]*cz,y0=r*SIN[a];
                    float x1=r*COS[b]*cx,z1=r*COS[b]*cz,y1=r*SIN[b];
                    quad(sink,mat,x0-tx,y0,z0-tz,x0+tx,y0,z0+tz,x1+tx,y1,z1+tz,x1-tx,y1,z1-tz,amethyst,medium);
                }
            }
            latitude(sink,mat,r,r*.56f,.048f,1,N,3,amethyst,glow);
            latitude(sink,mat,r,r*.85f,.042f,1,N,3,gold,glow);

            // Uneven terrain/high jumps use a visible local latitude at the player's feet.
            // Dim purple when near from outside, luminous silver-gold when standing at the inner edge.
            if(player!=null && Math.abs(centerDistance-r)<5.0 && Math.abs(pdy)<r-.3 && Math.abs(pdy)>.35) {
                float fy=(float)pdy+.115f;
                boolean inside=centerDistance<=r;
                rail(sink,mat,slice(r,fy),fy,.072f,0,N,1,inside?white:amethyst,edge);
                rail(sink,mat,Math.max(.1f,slice(r,fy)-.23f),fy+.01f,.032f,0,N,1,gold,medium);
            }
            // The single seal opens out in < 1 second. Two transparent echoes never masquerade as the boundary.
            if(time<18) {
                float q=time/18;
                float pulse=1.35f+(rr-1.7f)*(1-(1-q)*(1-q));
                rail(sink,mat,pulse,.18f,.09f,0,N,1,amethyst,(int)(200*charge));
                if(pulse>1.6f)rail(sink,mat,pulse-.62f,.19f,.040f,0,N,1,gold,(int)(153*charge));
                float rise=.25f+5.1f*q;
                latitude(sink,mat,r,rise,.09f,0,N,1,white,(int)(155*charge));
            }
            if(!far) {
                float phase=time%42/42;
                rail(sink,mat,1.4f,.115f,.055f,0,N,1,gold,edge);
                rail(sink,mat,1.80f,.126f,.05f,0,N,1,amethyst,medium);
                rail(sink,mat,1.7f+3.7f*phase,.165f,.050f,0,N,1,amethyst,(int)(152*(1-phase)*fade));
                for(int i=0;i<N;i+=16) {
                    int j=(i+32)%N;
                    segment(sink,mat,COS[i]*1.34f,.14f,SIN[i]*1.34f,COS[j]*1.34f,SIN[j]*1.34f,.043f,gold,medium);
                }
            }
        }

        super.render(e,yaw,partial,ps,buffers,light);
    }
    private static float slice(float r,float y) { return (float)Math.sqrt(Math.max(0f,r*r-y*y)); }
    private static void latitude(VertexConsumer v,Matrix4f m,float r,float y,float half,int start,int end,int step,int rgb,int a) {
        if(Math.abs(y)>=r || a<=0)return;
        float lo=y-half,hi=y+half,rl=slice(r,lo),rh=slice(r,hi);
        for(int i=start;i<end;i+=step) {
            float c0=COS[i],s0=SIN[i],c1=COS[i+1],s1=SIN[i+1];
            quad(v,m,rl*c0,lo,rl*s0,rl*c1,lo,rl*s1,rh*c1,hi,rh*s1,rh*c0,hi,rh*s0,rgb,a);
        }
    }
    private static void stroke(VertexConsumer v,Matrix4f m,float r,double angle,float u0,float y0,float u1,float y1,float half,int rgb,int alpha) {
        float dx=u1-u0,dy=y1-y0,n=(float)Math.sqrt(dx*dx+dy*dy);
        if(n<.001f)return;
        float tu=-dy/n*half,ty=dx/n*half;
        sealVertex(v,m,r,angle,u0-tu,y0-ty,rgb,alpha);
        sealVertex(v,m,r,angle,u1-tu,y1-ty,rgb,alpha);
        sealVertex(v,m,r,angle,u1+tu,y1+ty,rgb,alpha);
        sealVertex(v,m,r,angle,u0+tu,y0+ty,rgb,alpha);
    }
    private static void sealVertex(VertexConsumer v,Matrix4f m,float r,double angle,float u,float y,int rgb,int alpha) {
        float radius=Math.max(.1f,slice(r,y)-.15f);
        double a=angle+u/radius;
        vertex(v,m,radius*(float)Math.cos(a),y,radius*(float)Math.sin(a),rgb,alpha);
    }

    private static void segment(VertexConsumer v,Matrix4f m,float ax,float y,float az,float bx,float bz,float half,int rgb,int alpha) {
        float dx=bx-ax,dz=bz-az,n=(float)Math.sqrt(dx*dx+dz*dz); if(n<.0001f)return;
        float tx=-dz/n*half,tz=dx/n*half;
        quad(v,m,ax-tx,y,az-tz,ax+tx,y,az+tz,bx+tx,y,bz+tz,bx-tx,y,bz-tz,rgb,alpha);
    }
    private static void rail(VertexConsumer v,Matrix4f m,float r,float y,float half,int start,int end,int step,int rgb,int alpha) {
        if(alpha<=0)return;
        for(int i=start;i<end;i+=step) {
            float a=r-half,b=r+half,ci=COS[i],si=SIN[i],cj=COS[i+1],sj=SIN[i+1];
            quad(v,m,ci*a,y,si*a,ci*b,y,si*b,cj*b,y,sj*b,cj*a,y,sj*a,rgb,alpha);
        }
    }
    private static void quad(VertexConsumer v,Matrix4f m,float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz,int col,int a) {
        vertex(v,m,ax,ay,az,col,a); vertex(v,m,bx,by,bz,col,a); vertex(v,m,cx,cy,cz,col,a); vertex(v,m,dx,dy,dz,col,a);
    }
    private static void vertex(VertexConsumer v,Matrix4f m,float x,float y,float z,int c,int a) {
        v.vertex(m,x,y,z).color((c>>16)&255,(c>>8)&255,c&255,a).uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0f,1f,0f).endVertex();
    }
}
