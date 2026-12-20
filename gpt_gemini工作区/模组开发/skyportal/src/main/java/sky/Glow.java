package sky;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

class Glow extends RenderType {
 private Glow(String n,VertexFormat f,VertexFormat.Mode m,int size,boolean a,boolean b,Runnable r,Runnable s){super(n,f,m,size,a,b,r,s);}
 // Alpha-weighted additive avoids white rectangles on transparent PNG pixels.
 static final TransparencyStateShard ADD=new TransparencyStateShard("skyportal_additive",()->{
  RenderSystem.enableBlend();
  RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
 },()->{RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();});
 static RenderType texture(String key){
  return texture(key,false);}
 static RenderType texture(String key,boolean through){
  return create("skyportal_"+key+through,DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,4096,false,false,
   CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
   .setTextureState(new TextureStateShard(new ResourceLocation("skyportal","textures/fx/"+key+".png"),true,false))
   .setDepthTestState(through?NO_DEPTH_TEST:LEQUAL_DEPTH_TEST).setTransparencyState(ADD).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).setOverlayState(OVERLAY).createCompositeState(false));
 }
 static final RenderType TRACE=texture("array_outer",true),OUT=texture("array_outer"),IN=texture("array_inner"),BEAM=texture("beam_gradient"),STAR=texture("star");
}
