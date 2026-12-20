package pvp.lumenstaff.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.util.RenderUtils;

/** Pose the shared baked mesh without modifying its bones. Link i follows server samples i and i+1. */
final class DawnDragon {
    private static final ResourceLocation MODEL=new ResourceLocation("lumenstaff","geo/dawn.geo.json");
    private static final ResourceLocation SKIN=new ResourceLocation("lumenstaff","textures/entity/dawn.png");
    private static final RenderType BODY=RenderType.entityCutoutNoCull(SKIN), FILM=RenderType.entityTranslucent(SKIN);
    private static final MultiBufferSource.BufferSource opaque=MultiBufferSource.immediate(new BufferBuilder(1048576));
    private static final MultiBufferSource.BufferSource membrane=MultiBufferSource.immediate(new BufferBuilder(65536));
    private static boolean queued;
    private static BakedGeoModel cached;
    private static final GeoBone[] links=new GeoBone[10];
    private static final java.util.Map<GeoBone,Face[]> meshes=new java.util.IdentityHashMap<>();
    private record Face(boolean glass,boolean fine,int light,org.joml.Vector3f normal,GeoVertex[] vertices){}
    static boolean near(LightRenderer.Effect e, Vec3 eye){
        return e.points().size()==11 && e.points().get(0).distanceToSqr(eye)<4096 &&
            GeckoLibCache.getBakedModels().containsKey(MODEL);
    }
    static void finish(){
        if(queued){opaque.endBatch(BODY);membrane.endBatch(FILM);queued=false;}
    }
    static void render(PoseStack ps,LightRenderer.Effect e,double time,Vec3 eye){
        var model=GeckoLibCache.getBakedModels().get(MODEL);
        if(model==null)return;
        if(cached!=model){
            meshes.clear();
            for(int i=0;i<10;i++) links[i]=model.getBone("link"+i).orElseThrow();
            cached=model;
        }
        queued=true;
        var writer=opaque.getBuffer(BODY);
        var glass=membrane.getBuffer(FILM);
        boolean far=e.points().get(0).distanceToSqr(eye)>1024;
        float phase=(float)((time*.39+e.owner())%(Math.PI*2));
        Vec3 a=e.position(0,time);
        for(int i=0;i<10;i++){
            Vec3 b=e.position(i+1,time);
            Vec3 dir=b.subtract(a);
            double length=dir.length();
            if(length>.001 && a.distanceToSqr(eye)>1.44){
                ps.pushPose();
                ps.translate(a.x-eye.x,a.y-eye.y,a.z-eye.z);
                float yaw=(float)Math.atan2(dir.x,dir.z);
                float pitch=(float)-Math.atan2(dir.y,dir.horizontalDistance());
                float roll=0;
                if(i<9){
                    Vec3 next=e.position(i+2,time).subtract(b);
                    roll=(float)Math.max(-.42,Math.min(.42,dir.cross(next).y*.7));
                }
                ps.mulPose(new Quaternionf().rotationYXZ(yaw,pitch,roll));
                ps.scale(1,1,(float)Math.max(.7,length));
                ps.translate(0,0,-i);
                draw(links[i],ps,writer,glass,phase,far);
                ps.popPose();
            }
            a=b;
        }
    }
    private static void draw(GeoBone bone,PoseStack ps,VertexConsumer body,VertexConsumer film,float phase,boolean far){
        String name=bone.getName();
        ps.pushPose();
        RenderUtils.translateToPivotPoint(ps,bone);
        if(name.startsWith("wing")){
            int index=name.charAt(4)-'0';
            int side=name.endsWith("-1")?1:-1;
            float flap=(float)Math.sin(phase-index*.78);
            ps.mulPose(Axis.ZP.rotation(side*(index==0?.4f+.53f*flap:-.18f+.24f*flap)));
        }else if(name.equals("jaw")){
            ps.mulPose(Axis.XP.rotation(-.13f-.11f*(float)Math.sin(phase*.75)));
        }else if(name.startsWith("leg")||name.startsWith("foot")){
            boolean fore=name.contains("2_");
            float stride=.14f*(float)Math.sin(phase*.6+(fore?0:3));
            ps.mulPose(Axis.XP.rotation(name.startsWith("leg")?-.68f+stride:.56f-stride));
        }
        RenderUtils.translateAwayFromPivotPoint(ps,bone);
        var mesh=meshes.computeIfAbsent(bone,DawnDragon::bake);
        var pose=ps.last();
        var pos=new org.joml.Vector3f();
        var norm=new org.joml.Vector3f();
        for(Face face:mesh){
            if(far && face.fine)continue;
            var out=face.glass?film:body;
            pose.normal().transform(face.normal,norm);
            for(var v:face.vertices){
                pose.pose().transformPosition(v.position(),pos);
                out.vertex(pos.x,pos.y,pos.z,1,1,1,1,v.texU(),v.texV(),OverlayTexture.NO_OVERLAY,
                           face.light,norm.x,norm.y,norm.z);
            }
        }
        for(var child:bone.getChildBones())draw(child,ps,body,film,phase,far);
        ps.popPose();
    }

    // Fold fixed cube rotations into bone-local vertices once per resource reload.
    private static Face[] bake(GeoBone bone){
        String name=bone.getName();
        var faces=new java.util.ArrayList<Face>();
        PoseStack ps=new PoseStack();
        int index=0;
        for(GeoCube cube:bone.getCubes()){
            int i=index++;
            boolean fine=((name.startsWith("link")&&i>2)||(name.startsWith("foot")&&i>1)
                ||(name.startsWith("wing")&&(i==4||i==6||i==8||i==10)));
            ps.pushPose();
            RenderUtils.translateToPivotPoint(ps,cube);
            RenderUtils.rotateMatrixAroundCube(ps,cube);
            RenderUtils.translateAwayFromPivotPoint(ps,cube);
            var pose=ps.last();
            for(var face:cube.quads()){
                if(face==null)continue;
                var v=face.vertices()[0];
                int tile=(int)(v.texU()*4)+(int)(v.texV()*4)*4;

                int light=tile==6||tile==11||tile==9?LightTexture.FULL_BRIGHT:LightTexture.pack(10,14);
                var src=face.vertices();
                var verts=new GeoVertex[src.length];
                for(int k=0;k<src.length;k++){
                    var xyz=pose.pose().transformPosition(src[k].position(),new org.joml.Vector3f());
                    verts[k]=new GeoVertex(xyz,src[k].texU(),src[k].texV());
                }
                faces.add(new Face(tile==8,fine,light,pose.normal().transform(face.normal(),new org.joml.Vector3f()),verts));
            }
            ps.popPose();
        }
        return faces.toArray(Face[]::new);
    }
}
