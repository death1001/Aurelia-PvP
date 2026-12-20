package pvp.eastaff.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/** Local Y is the blade axis. All dimensions in blocks, origin at grip. */
public final class Relic extends BlockEntityWithoutLevelRenderer {
    private static final RenderType METAL=RenderType.entityCutoutNoCull(new ResourceLocation("eastaff","textures/item/engraving.png"));
    static final RenderType SOLID=RenderType.entityCutoutNoCull(new ResourceLocation("eastaff","textures/effect/ivory.png"));
    public static void install(Consumer<IClientItemExtensions> sink){
        sink.accept(new IClientItemExtensions(){
            private Relic renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new Relic();
                return renderer;
            }
        });
    }
    private Relic(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
    private PoseStack stack;
    private VertexConsumer buffer;
    private int light;
    private void point(float x,float y,float z,float u,float v,int color){
        var m=stack.last();
        buffer.vertex(m.pose(),x,y,z).color(color>>16&255,color>>8&255,color&255,255).uv(u,v)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,1,0).endVertex();
    }
    private void bevel(int facets,float bottom,float top,float r,float end,int color){
        for(int i=0;i<facets;i++){
            double a=2*Math.PI*i/facets,b=2*Math.PI*(i+1)/facets;
            float x=(float)Math.cos(a),z=(float)Math.sin(a),u=(float)Math.cos(b),v=(float)Math.sin(b);
            float l=(float)i/facets,h=(float)(i+1)/facets;
            float f=(float)(.81+.17*Math.sin(3*a)+.02*Math.cos(a));
            int k=((int)((color>>16&255)*f)<<16)|((int)((color>>8&255)*f)<<8)|(int)((color&255)*f);
            point(x*r,bottom,z*r,l,1,k);point(x*end,top,z*end,l,0,k);
            point(u*end,top,v*end,h,0,k);point(u*r,bottom,v*r,h,1,k);
        }
    }
    private void collar(float y,float radius,float h,int k){
        bevel(16,y-h,y,radius*.68f,radius,k);
        bevel(16,y,y+h,radius,radius*.68f,0xffe19a);
    }
    private static final int GOLD=0xf6a33c, DARK=0x311e31;
    @Override public void renderByItem(ItemStack item,ItemDisplayContext ctx,PoseStack pose,MultiBufferSource source,int packed,int overlay){
        stack=pose;
        var mc=Minecraft.getInstance();
        float t=(mc.level==null?0:mc.level.getGameTime()%72000)+mc.getFrameTime();
        float surge=0,spin=0;
        if(mc.level!=null)for(var e:Fx.motions.values()){
            var entity=mc.level.getEntity(e.caster());
            if(entity instanceof net.minecraft.world.entity.LivingEntity l&&l.getMainHandItem()==item){
                float duration=e.slot()==1?32:e.slot()==2?36:60;
                float u=Math.max(0,Math.min(1,(mc.level.getGameTime()-e.start()+mc.getFrameTime())/duration));
                surge=(float)Math.sin(Math.PI*u);
                spin=(e.slot()==1?1440:e.slot()==2?360:1080)*u*u*(3-2*u);
            }
        }
        int red=0xff2312+((int)(38+26*Math.sin(t*.14)+80*surge)<<8);
        stack.pushPose(); stack.translate(.5,.5,.5);
        buffer=source.getBuffer(SOLID);light=LightTexture.FULL_BRIGHT;
        bevel(12,-.24f,.25f,.037f,.039f,DARK);
        for(int i=0;i<12;i++)collar(-.207f+i*.035f,.043f,.006f,i%3==0?GOLD:0x943833);
        bevel(8,-.34f,-.24f,0,.055f,red);collar(-.24f,.074f,.03f,GOLD);
        collar(.217f,.088f,.041f,GOLD);
        for(int side:new int[]{-1,1}){
            stack.pushPose();stack.translate(0,.254,.054*side);
            stack.mulPose(Axis.XP.rotationDegrees(side*90));
            stack.scale(.68f,1,1.2f);
            bevel(4,0,.031f,.133f,.092f,GOLD);
            bevel(4,.031f,.078f,.092f,0,red);
            stack.popPose();
        }
        for(int side:new int[]{-1,1}){
            stack.pushPose();
            stack.translate(0,.224,0);
            stack.mulPose(Axis.ZP.rotationDegrees(side*66));
            bevel(6,0,.19f,.067f,.046f,GOLD);
            bevel(6,.19f,.34f,.046f,0,0xffce60);
            collar(.179f,.063f,.017f,GOLD);
            for(int s:new int[]{-1,1}){
                stack.pushPose();stack.translate(0,.103,.05*s);stack.mulPose(Axis.XP.rotationDegrees(90*s));
                bevel(6,0,.042f,.041f,0,red); stack.popPose();
            }
            stack.popPose();
        }
        for(int k=0;k<3;k++){
            float y=.31f+.502f*k;
            collar(y-.019f,.109f,.027f,GOLD);
            bevel(16,y,y+.5f,.072f,.072f,red);
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees((k==1?-1:1)*(t*(1+k*.25f)+spin)));
            for(int n=0;n<6;n++){
                stack.mulPose(Axis.YP.rotationDegrees(60));
                stack.pushPose();
                stack.translate(0,0,.088-.004*k);
                bevel(4,y+.024f,y+.11f,.022f,.012f,GOLD);
                bevel(4,y+.11f,y+.38f,.012f,.006f,red);
                bevel(4,y+.38f,y+.454f,.006f,.017f,0xffd185);
                stack.popPose();
            }
            stack.popPose();
            collar(y+.011f,.098f,.012f,DARK);
            collar(y+.455f,.095f,.014f,GOLD);
        }
        bevel(12,1.80f,2.062f,.089f,0,GOLD);
        collar(1.825f,.094f,.018f,GOLD);
        buffer=source.getBuffer(METAL);
        for(int k=0;k<3;k++){
            stack.pushPose(); float y=.31f+.502f*k;
            stack.mulPose(Axis.YP.rotationDegrees((k==1?-1:1)*(t*(1+k*.25f)+spin)));
            bevel(16,y+.024f,y+.45f,.091f-.004f*k,.086f-.004f*k,0xffffff);
            stack.popPose();
        }
        stack.popPose();
    }
}
