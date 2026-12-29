package pvp.malga;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.*;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import com.mojang.blaze3d.vertex.*;
import static pvp.malga.Malga.id;

@Mod.EventBusSubscriber(modid="malga",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DukeClient {
    static ShaderInstance molten,inferno,caldera,tribunal;
    @SubscribeEvent public static void shaders(RegisterShadersEvent e)throws IOException{
        StarMesh.preload();
        e.registerShader(new ShaderInstance(e.getResourceProvider(),id("tribunal"),DefaultVertexFormat.POSITION_TEX_COLOR),s->tribunal=s);
        e.registerShader(new ShaderInstance(e.getResourceProvider(),id("caldera"),DefaultVertexFormat.POSITION_TEX_COLOR),s->caldera=s);
        e.registerShader(new ShaderInstance(e.getResourceProvider(),id("molten"),DefaultVertexFormat.POSITION_COLOR_TEX),s->molten=s);
        e.registerShader(new ShaderInstance(e.getResourceProvider(),id("inferno"),DefaultVertexFormat.POSITION_COLOR_TEX),s->inferno=s);
    }
    static final Map<Duke,Pose> poses=new WeakHashMap<>();
    static class Pose {
        final Vec3[] hand=new Vec3[2], anchors=new Vec3[6];
        long tracked=Long.MIN_VALUE;
        Vec3 anchor(Duke b,int i,Vec3 fallback){
            Vec3 p=anchors[i];
            return tracked>=b.now()-1 && p!=null && p.distanceToSqr(b.position())<144 ? p : fallback;
        }
        int sparks=-1,trailSeq=-1;
        final Vec3[] hammerPath=new Vec3[6];
        final int[] pathTicks=new int[6];
        Vec3 strike;
        float glow,walk;
        boolean hot;
    }
    static Pose pose(Duke b){return poses.computeIfAbsent(b,k->new Pose());}
    static JsonObject read(String path){
        try(var in=DukeClient.class.getResourceAsStream("/assets/malga/"+path)){
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static final String[] TRACK={"hammer_head","furnace_core","upper_hand_R","upper_hand_L","lower_hand_R","lower_hand_L"};
    static class Model extends GeoModel<Duke> {
        final JsonObject data=read("animations/malga.animation.json").getAsJsonObject("animations"),marks=read("motion.json");
        final Set<String> joints=new TreeSet<>();
        Model(){for(var entry:data.entrySet())joints.addAll(entry.getValue().getAsJsonObject().getAsJsonObject("bones").keySet());}
        public ResourceLocation getModelResource(Duke b){return id("geo/malga.geo.json");}
        public ResourceLocation getTextureResource(Duke b){return id(b.deathTime>52||Art.of(b.cast())==Art.PILLARS&&b.age()>=116&&b.age()<134?"textures/entity/malga_cold.png":"textures/entity/malga.png");}
        public ResourceLocation getAnimationResource(Duke b){return id("animations/malga.animation.json");}
        float value(JsonObject ch,String channel,int index,String a,String z,float f){
            if(ch==null||!ch.has(channel))return 0;
            var c=ch.getAsJsonObject(channel);
            float v=c.getAsJsonArray(a).get(index).getAsFloat(),u=c.getAsJsonArray(z).get(index).getAsFloat();
            return channel.equals("rotation")?Mth.rotLerp(f,v,u):Mth.lerp(f,v,u);
        }
        public void setCustomAnimations(Duke b,long key,software.bernie.geckolib.core.animation.AnimationState<Duke> state){
            Art art=Art.of(b.cast());Pose p=pose(b);
            float sub=Minecraft.getInstance().getFrameTime(),time=b.age()+sub;
            String name=art.clip;
            if(art==Art.STAR)time=Inferno.clock(b.cast(),time);
            if(art==Art.REST){
                float speed=b.walkAnimation.speed(sub);
                if(b.hurtTime>0){name="hit_light";time=10-b.hurtTime+sub;}
                else if(speed>.05){name=speed>.68?"run":"walk";time=b.walkAnimation.position(sub)*2.6f;}
                else time=b.tickCount+sub;
            }
            var mark=marks.getAsJsonObject(name);
            int n=mark.get("duration").getAsInt();
            time=art==Art.REST?time%n:Mth.clamp(time,0,n);
            int i=Math.max(0,(int)time);float f=time-i;
            String a=Double.toString(i/20.0),z=Double.toString(Math.min(i+1,n)/20.0);
            float heat=mark.getAsJsonArray("heat").get(i).getAsFloat();
            p.hot=b.cast().getInt("phase")==2||heat>.84f;p.glow=art==Art.DEATH?Math.min(1,(60-time)/16f):Math.min(1,.75f+heat*.25f);
            if(p.hot&&art!=Art.DEATH)p.glow=1;
            if(art==Art.STAR&&time>=80)p.glow=Mth.clamp(Math.abs(time-94)/16,.13f,1);
            if(art==Art.PILLARS&&time>=112)p.glow=Mth.clamp(Math.abs(time-124)/18f,.08f,1f);
            var channels=data.getAsJsonObject("animation.malga."+name).getAsJsonObject("bones");
            for(String nameKey:TRACK)getBone(nameKey).orElseThrow().setTrackingMatrices(true);
            for(String joint:joints){
                var bone=getBone(joint).orElseThrow();var ch=channels.getAsJsonObject(joint);
                bone.setRotX(-Mth.DEG_TO_RAD*value(ch,"rotation",0,a,z,f));
                bone.setRotY(-Mth.DEG_TO_RAD*value(ch,"rotation",1,a,z,f));
                bone.setRotZ(Mth.DEG_TO_RAD*value(ch,"rotation",2,a,z,f));
                bone.setPosX(value(ch,"position",0,a,z,f));bone.setPosY(value(ch,"position",1,a,z,f));bone.setPosZ(value(ch,"position",2,a,z,f));
                if(joint.startsWith("chain_")){
                    bone.setTrackingMatrices(true);
                    bone.setHidden(art==Art.STAR&&time>=12&&time<88||art==Art.CHAIN&&time>=10&&time<26&&(joint.endsWith("R")||b.cast().getInt("count")==2));
                }
            }
        }
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(Malga.DUKE.get(),ctx->{
            var m=new Model();
            var r=new GeoEntityRenderer<Duke>(ctx,m){
                protected float getDeathMaxRotation(Duke b){return 0;}
                public void render(Duke b,float yaw,float sub,PoseStack s,MultiBufferSource src,int light){
                    if(src instanceof OutlineBufferSource&&!b.isCurrentlyGlowing())
                        src=Minecraft.getInstance().renderBuffers().bufferSource();
                    super.render(b,yaw,sub,s,src,light);
                    Pose tracked=pose(b);
                    for(int i=0;i<TRACK.length;i++){
                        var v=m.getBone(TRACK[i]).orElseThrow().getWorldPosition();
                        tracked.anchors[i]=new Vec3(v.x,v.y,v.z);
                    }
                    tracked.tracked=b.now();
                    for(int i=0;i<2;i++){
                        var v=m.getBone(i==0?"chain_R":"chain_L").orElseThrow().getWorldPosition();
                        pose(b).hand[i]=new Vec3(v.x,v.y,v.z);
                    }
                }
            };
            r.addRenderLayer(new GeoRenderLayer<Duke>(r){
                public void render(PoseStack s,Duke b,BakedGeoModel model,RenderType type,MultiBufferSource src,VertexConsumer v,float t,int l,int o){
                    Pose p=pose(b);
                    var glow=RenderType.entityTranslucentEmissive(id("textures/entity/malga"+(p.hot?"_phase2":"")+"_glowmask.png"));
                    getRenderer().reRender(model,s,src,b,glow,src.getBuffer(glow),t,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,1,1,p.glow);
                }
            });
            return r;
        });
    }
}
