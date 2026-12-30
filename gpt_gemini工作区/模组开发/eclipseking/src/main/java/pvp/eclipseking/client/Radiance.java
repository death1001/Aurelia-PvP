package pvp.eclipseking.client;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Artist-authored Blender baked materials and mesh; no server entities, no HUD pixels.
 * Three passes: existing physical silhouette, luminous body, and color-only additive bloom. */
final class Radiance {
 static final double PI=Math.PI,TAU=2*PI;
 static final int FIRE=0xff5425,GOLD=0xffb33c,WHITE=0xfff3d1,ICE=0x81cbff,BLUE=0x547dee;
 static final String CORE="solar_core",MANTLE="solar_mantle",STREAM="solar_stream",SLASH="sunblade",HALO="sunhalo",STAR="sunstreak",SEAL="imperial_seal",CORONA="corona_burst",SHOCK="solar_shock";
 static final List<String> NAMES=List.of("charge_body","rift","diadem","spire_r","crest_r","impact_r",CORE,MANTLE,STREAM,SLASH,HALO,STAR,SEAL,CORONA,SHOCK,"band_z","band_b","crest_z","crest_x","crest_c","crest_v","crest_b","onyx","ormolu","platinum","ember");
 static final Map<String,RenderType> BODY=new LinkedHashMap<>(),GLOW=new LinkedHashMap<>();
 static final MultiBufferSource.BufferSource batch=make();
 static final class Layer extends RenderType {
  private Layer(){super("regaliaRadiance",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
  static RenderType layer(String name,boolean add){
   var id=ResourceLocation.fromNamespaceAndPath("eclipseking",name.equals("charge_body")?"textures/fx/royal_solid.png":"textures/fx/radiance/"+name+".png");
   return create("king_radiance_"+name+(add?"_add":"_body"),DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,8192,false,true,
    CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
    .setTextureState(new TextureStateShard(id,true,false)).setTransparencyState(add?LIGHTNING_TRANSPARENCY:TRANSLUCENT_TRANSPARENCY)
    .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(!add&&Set.of("rift","onyx","platinum","ember","charge_body").contains(name)?COLOR_DEPTH_WRITE:COLOR_WRITE).createCompositeState(false));
  }
 }
 private static MultiBufferSource.BufferSource make(){
  var fixed=new LinkedHashMap<RenderType,BufferBuilder>();
  for(boolean add:new boolean[]{false,true})for(String n:NAMES){var l=Layer.layer(n,add);(add?GLOW:BODY).put(n,l);fixed.put(l,new BufferBuilder(16384));}
  return MultiBufferSource.immediateWithBuffers(fixed,new BufferBuilder(32768));
 }
 static void end(){batch.endBatch();}
 static float[] v(double x,double y,double z){return new float[]{(float)x,(float)y,(float)z};}
 static float[] q(double r,double a,double y){return v(r*Math.sin(a),y,r*Math.cos(a));}
 static double s(double n){return Math.min(1,Math.max(0,n));}
 static org.joml.Vector3f location(PoseStack p,double x,double y,double z){return p.last().pose().transformPosition(new org.joml.Vector3f((float)x,(float)y,(float)z));}
 static double scale(PoseStack p){return p.last().pose().transformDirection(new org.joml.Vector3f(1,0,0)).length();}
 static double smooth(double x){x=s(x);return x*x*(3-2*x);}
 static double near(PoseStack p,double x,double y,double z,double margin){return smooth((location(p,x,y,z).length()-.35)/margin);}
 static void vertex(PoseStack p,VertexConsumer b,float[] v,double u,double t,int c,double a){
  a*=near(p,v[0],v[1],v[2],1.35);
  b.vertex(p.last().pose(),v[0],v[1],v[2]).color(c>>16&255,c>>8&255,c&255,(int)(255*s(a)))
   .uv((float)u,(float)t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(p.last().normal(),0,1,0).endVertex();
 }
 static void quad(PoseStack p,String tex,boolean add,float[] x,float[] y,float[] z,float[] w,double u0,double v0,double u1,double v1,int c,double a){
  if(a<=.005)return;var b=batch.getBuffer((add?GLOW:BODY).get(tex));
  vertex(p,b,x,u0,v0,c,a);vertex(p,b,y,u1,v0,c,a);vertex(p,b,z,u1,v1,c,a);vertex(p,b,w,u0,v1,c,a);
 }
 static void plate(PoseStack p,String tex,boolean add,double x,double y,double z,double r,double angle,int rgb,double a,boolean flat){
  if(r<.005||a<.006)return;
  p.pushPose();p.translate(x,y,z);
  if(flat)p.mulPose(Axis.YP.rotation((float)angle));else p.mulPose(Axis.ZP.rotation((float)angle));
  if(flat)quad(p,tex,add,v(-r,0,-r),v(r,0,-r),v(r,0,r),v(-r,0,r),0,0,1,1,rgb,a);
  else quad(p,tex,add,v(-r,-r,0),v(r,-r,0),v(r,r,0),v(-r,r,0),0,0,1,1,rgb,a);
  p.popPose();
 }
 static void cross(PoseStack p,String tex,double x,double y,double z,double r,double a,int c,double power){
  plate(p,tex,true,x,y,z,r,a,c,power,false);
  p.pushPose();p.translate(x,y,z);p.mulPose(Axis.YP.rotationDegrees(90));
  plate(p,tex,true,0,0,0,r,a,c,power,false);p.popPose();
 }
 static void seal(PoseStack p,double x,double y,double z,double r,double t,int col,double op){
  plate(p,SEAL,false,x,y,z,r*1.09,t*.034,col,op*.85,true);
  plate(p,CORONA,true,x,y+.025,z,r*.98,-t*.018,col,op*.42,true);
  plate(p,SHOCK,true,x,y+.06,z,r*.86,t*.023,WHITE,op*.48,true);
 }
 static void slash(PoseStack p,double r,double w,double y,double tilt,double start,double end,double phase,int c,double alpha,int n){
  if(alpha<=0)return;
  for(int i=0;i<n;i++){
   double u=(double)i/n,v=(double)(i+1)/n,a=start+(end-start)*u,b=start+(end-start)*v;
   double f=Math.pow(Math.sin(PI*u),.58),g=Math.pow(Math.sin(PI*v),.58);
   double yy=y+tilt*(u-.5)+.11*Math.sin(PI*u+phase),Y=y+tilt*(v-.5)+.11*Math.sin(PI*v+phase);
   quad(p,SLASH,false,q(r-w*f*1.35,a,yy+.08),q(r-w*g*1.35,b,Y+.08),q(r+w*g*1.55,b,Y-.05),q(r+w*f*1.55,a,yy-.05),u,0,v,1,c,alpha);
   quad(p,SLASH,true,q(r-w*f*1.1,a,yy-.18),q(r-w*g*1.1,b,Y-.18),q(r+w*g*1.85,b,Y-.32),q(r+w*f*1.85,a,yy-.32),u,0,v,1,WHITE,alpha*.88);
   quad(p,SLASH,true,q(r-w*f*1.55,a,yy+.24),q(r-w*g*1.55,b,Y+.24),q(r+w*g*1.8,b,Y-.16),q(r+w*f*1.8,a,yy-.16),u,0,v,1,c,alpha*.42);
  }
 }
 static void tube(PoseStack p,String tex,boolean add,double x,double y,double z,double radius,double height,double time,int col,double op,int n,double wraps){
  if(height<.05||radius<.01)return;
  for(int i=0;i<n;i++){double a=i*TAU/n,b=(i+1.)*TAU/n,u=3.*i/n+time,v=3.*(i+1)/n+time;
   quad(p,tex,add,v(x+radius*Math.sin(a),y,z+radius*Math.cos(a)),v(x+radius*Math.sin(b),y,z+radius*Math.cos(b)),v(x+radius*Math.sin(b),y+height,z+radius*Math.cos(b)),v(x+radius*Math.sin(a),y+height,z+radius*Math.cos(a)),u,0,v,wraps,col,op);
  }
 }
 static void spire(PoseStack p,double x,double y,double z,double r,double h,double t,int c,double op,int lod){
  // Like Excalibur's inside-beam visibility: flare bodies dim when the camera is
  // on the central axis, even if their far vertices are distant. No screen overlay.
  var start=location(p,x,y,z);var end=location(p,x,y+h,z);var axis=end.sub(start,new org.joml.Vector3f());
  double closest=s(-start.dot(axis)/Math.max(.001,axis.lengthSquared()));
  double lateral=start.add(axis.mul((float)closest,new org.joml.Vector3f()),new org.joml.Vector3f()).length();
  double width=Math.max(.01,r*scale(p));op*=.06+.94*smooth((lateral-width*.75)/(width*1.65+.8));
  int n=lod>1?24:lod>0?14:8;
  tube(p,MANTLE,false,x,y,z,r*1.22,h,-t*.063,c,op*.69,n,Math.max(1,h/7));
  tube(p,CORE,false,x,y,z,r*.49,h,t*.091,WHITE,op*.98,n,Math.max(1,h/5));
  tube(p,CORE,true,x,y,z,r*.68,h,-t*.08,WHITE,op*.97,n,Math.max(1,h/6));
  tube(p,STREAM,true,x,y,z,r*1.04,h,t*.07,c,op*.87,n,Math.max(1,h/9));
  // Corona ribbons wind around the hot column. Texture-dependent edges,
  //  optical core and 2 independently travelling spirals match the reference's layering.
  // A very bright column spine in intersecting textured planes. The body holds
  // contrast in plain vanilla; additive glow/helix supply a softer glowing envelope.
  for(int j=0;j<2;j++){double a=j*PI/2+t*.025,w=r*.78;
   quad(p,CORE,true,v(x-Math.cos(a)*w,y,z-Math.sin(a)*w),v(x+Math.cos(a)*w,y,z+Math.sin(a)*w),v(x+Math.cos(a)*w,y+h,z+Math.sin(a)*w),v(x-Math.cos(a)*w,y+h,z-Math.sin(a)*w),0,0,1,Math.max(1,h/8),WHITE,op*.98);
  }
  int steps=lod==0?12:lod==1?24:48;
  for(int sign:new int[]{-1,1})for(int k=0;k<steps;k++){
   double u=(double)k/steps,v=(double)(k+1)/steps,a=sign*TAU*2.4*u+t*.12,b=sign*TAU*2.4*v+t*.12;
   double r0=r*(.91+.07*Math.sin(u*14+t*.19)),r1=r*(.91+.07*Math.sin(v*14+t*.19));
   quad(p,STREAM,true,v(x+r0*Math.sin(a),y+h*u,z+r0*Math.cos(a)),v(x+r1*Math.sin(b),y+h*v,z+r1*Math.cos(b)),v(x+(r1+r*.42)*Math.sin(b),y+h*v+.25,z+(r1+r*.42)*Math.cos(b)),v(x+(r0+r*.42)*Math.sin(a),y+h*u+.25,z+(r0+r*.42)*Math.cos(a)),u*7,0,v*7,1,sign==1?GOLD:WHITE,op*.94);
  }
  for(int j=0;j<(lod==0?2:5);j++){double a=j*TAU/5+t*.16,f=(j*.618+t*.091)%1;
   cross(p,STAR,x+Math.cos(a)*r*.8,y+h*f,z+Math.sin(a)*r*.8,.23+r*.18,t*.04+j,WHITE,op*Math.sin(PI*f)*.8);}
 }
 static void ring(PoseStack p,double r,double y,double w,double t,int c,double power,int n){
  for(int i=0;i<n;i++){double a=i*TAU/n,b=(i+1.)*TAU/n;
   quad(p,STREAM,true,q(r-w,a,y),q(r-w,b,y),q(r+w,b,y+.09),q(r+w,a,y+.09),i*3./n+t*.04,0,(i+1.)*3/n+t*.04,1,c,power);}
 }
 static void ash(PoseStack p,double r,double h,double t,int c,double op,int lod){
  for(int i=0;i<(lod==2?20:lod==1?10:4);i++){
   double f=(i*.618+t*.067)%1,a=i*2.399+t*.037,rad=r*(.33+.67*f);
   cross(p,i%4==0?STAR:HALO,rad*Math.sin(a),.45+h*f*f,rad*Math.cos(a),(.11+.12*(i%3))*(1.05-f*.54),t*.04+i,i%3==0?WHITE:c,op*Math.sin(f*PI));}
 }
 static void flash(PoseStack p,double x,double y,double z,double r,double t,int c,double op){
  cross(p,CORONA,x,y,z,r,t*.031,c,op*.82);cross(p,HALO,x,y,z,r*1.06,-t*.04,c,op*.59);
  cross(p,STAR,x,y,z,r*.67,t*.111,WHITE,op*.95);
 }
 // Cached Blender triangles. An optional asset load failure keeps the previous faceted lion.
 private record Tri(int rgb,float[] a,float[] b,float[] c){}
 private static List<Tri> lion;
 static boolean lion(PoseStack p,VertexConsumer b,int alpha){
  if(lion==null){var out=new ArrayList<Tri>();
   try(var is=Minecraft.getInstance().getResourceManager().open(ResourceLocation.fromNamespaceAndPath("eclipseking","models/radiance/lion.mesh"));var br=new BufferedReader(new InputStreamReader(is,StandardCharsets.US_ASCII))){
    String line;while((line=br.readLine())!=null){var cells=line.split(" ");if(cells.length!=10)throw new IOException("Unexpected lion mesh format");int col=Integer.parseInt(cells[0]);float[][] v=new float[3][3];for(int j=0;j<9;j++)v[j/3][j%3]=Float.parseFloat(cells[j+1]);out.add(new Tri(col,v[0],v[1],v[2]));if(out.size()>12000)throw new IOException("Lion exceeds art budget");}
   }catch(IOException|RuntimeException fail){out.clear();org.slf4j.LoggerFactory.getLogger(Radiance.class).warn("Blender art mesh unavailable; using legacy lion",fail);}
   lion=List.copyOf(out);
  }
  if(lion.isEmpty())return false;
  for(var tr:lion)RoyalVisuals.tri(p,b,tr.a,tr.b,tr.c,tr.rgb,alpha);return true;
 }
}
