package pvp.whitenight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pvp.whitenight.WhiteNightMod;
import pvp.whitenight.config.WhiteNightConfig;
import pvp.whitenight.entity.VesperAnimationState;
import pvp.whitenight.entity.VesperAnimationState.SwordSkill;
import pvp.whitenight.entity.VesperAnimationState.SwordSlot;
import pvp.whitenight.entity.VesperBladeTrajectory;
import pvp.whitenight.entity.VesperBladeTrajectory.Anchors;
import pvp.whitenight.entity.VesperBladeTrajectory.Pose;
import pvp.whitenight.entity.VesperBladeTrajectory.Vec3d;
import pvp.whitenight.entity.VesperCantorEntity;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import pvp.whitenight.entity.VesperAnimationState.BodyClip;
import pvp.whitenight.entity.SwordTiming;
import java.util.ArrayDeque;
import java.util.WeakHashMap;
import static java.lang.Math.*;
public final class WhiteNightClientVfx {
    private static final ResourceLocation[] BLADE_GEO_IDS = new ResourceLocation[6];
    private static final ResourceLocation WHITE_TEX =
        new ResourceLocation("minecraft", "textures/misc/white.png");

    static {
        for (SwordSlot slot : SwordSlot.values()) {
            BLADE_GEO_IDS[slot.index] = new ResourceLocation(
                WhiteNightMod.MOD_ID, "geo/vesper_blade_" + slot.id + ".geo.json"
            );
        }
    }

    private static void renderGeoBoneCubes(PoseStack poseStack, VertexConsumer vc, float r,float g,float b,float alpha,
                                            GeoBone bone, int packedLight) {
        for (GeoCube cube : bone.getCubes()) {
            poseStack.pushPose();
            try {
                // 使用 GeckoLib 4 原生 RenderUtils 变换接口，确保与主体模型立方体完全同构
                RenderUtils.translateToPivotPoint(poseStack, cube);
                RenderUtils.rotateMatrixAroundCube(poseStack, cube);
                RenderUtils.translateAwayFromPivotPoint(poseStack, cube);
                Matrix4f cPose = poseStack.last().pose();
                Matrix3f cNorm = poseStack.last().normal();
                for (GeoQuad quad : cube.quads()) {
                    if (quad == null) continue;
                    Vector3f n = new Vector3f(quad.normal()).mul(cNorm);
                    for (GeoVertex v : quad.vertices()) {
                        Vector3f p = v.position();
                        vc.vertex(cPose, p.x(), p.y(), p.z())
                            .color(r,g,b,alpha)
                            .uv(v.texU(), v.texV())
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(packedLight)
                            .normal(n.x(), n.y(), n.z())
                            .endVertex();
                    }
                }
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static final int INK=0x14234d, ICE=0x64caff, GOLD=0xffc15c, PEARL=0xebfcff, LILAC=0x9479ff;
    private static final Vec3 UP=new Vec3(0,1,0), EAST=new Vec3(1,0,0);
    private static final RenderType LIGHT=RenderType.entityTranslucentEmissive(WHITE_TEX);
    private static final Map<VesperCantorEntity,Track> tracks=new WeakHashMap<>();
    private record Joint(GeoBone bone, Matrix4f transform) {}
    private record Frame(Vec3 base, float tick,List<Joint> joints,Vec3 hilt,Vec3 tip) {}
    private static class Track {
        final ArrayDeque<Frame> frames=new ArrayDeque<>();
        int seq=-1, last=-1, edge=0;
    }
    public static int resolveAtomicDetachedMask(VesperCantorEntity b,float partial) {
        int t=b.getBodyElapsed();
        switch (b.getBodyClip()) {
            case ARRAY,FLASH -> { if (t< (b.getBodyClip()==BodyClip.FLASH?116:b.getPhase()==1?48:62)) return 63; }
            case LANCE -> { if (t<44) return 63; }
            case GUARD_HOLD -> {return 63;}
            default -> {}
        }
        int mask=0;
        for(int i=0;i<5;i++) if(SwordTiming.detached(b.volley(),i)) mask|=1<<i;
        return mask;
    }
    static void sample(VesperCantorEntity boss,GeoBone root,float pt) {
        if (!boss.isAlive() || !boss.isHostile()) return;
        Track track=tracks.computeIfAbsent(boss,k->new Track());
        float now=boss.tickCount+pt;
        Frame f=track.frames.peekLast();
        if (f!=null && now-f.tick<.64) return;
        double distSq=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(boss.position());
        if (distSq>1024 || (!boss.getBodyClip().isMeleeSkill() && boss.edge()==0)) return;
        if (distSq>324 && f!=null && now-f.tick<1.1f) return;
        PoseStack ps=new PoseStack();
        ps.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(pt,boss.yBodyRotO,boss.yBodyRot)));
        List<Joint> joints=new ArrayList<>();
        capture(ps,root,joints,resolveAtomicDetachedMask(boss,pt));
        Vec3 pos=boss.getPosition(pt), hilt=pos,tip=pos;
        for (Joint j:joints) if (j.bone.getName().equals("vesper_blade")) {
            hilt=world(j.transform,pos,-.56f,1.25f,-.275f);
            tip=world(j.transform,pos,-1.28f,.02f,-.275f);
        }
        track.frames.addLast(new Frame(pos,now,joints,hilt,tip));
        while(track.frames.size()>7) track.frames.removeFirst();
    }
    private static Vec3 world(Matrix4f m,Vec3 pos,float x,float y,float z) {
        Vector3f v=m.transformPosition(new Vector3f(x,y,z));
        return pos.add(v.x,v.y,v.z);
    }
    private static void capture(PoseStack ps,GeoBone bone,List<Joint> joints,int mask) {
        SwordSlot slot=SwordSlot.byBoneName(bone.getName());
        if(slot!=null && (mask&slot.bit)!=0) return;
        ps.pushPose();
        RenderUtils.translateMatrixToBone(ps,bone);
        RenderUtils.translateToPivotPoint(ps,bone);
        RenderUtils.rotateMatrixAroundBone(ps,bone);
        RenderUtils.scaleMatrixForBone(ps,bone);
        RenderUtils.translateAwayFromPivotPoint(ps,bone);
        if(!bone.getCubes().isEmpty()) joints.add(new Joint(bone,new Matrix4f(ps.last().pose())));
        for (GeoBone child:bone.getChildBones()) capture(ps,child,joints,mask);
        ps.popPose();
    }
    @Mod.EventBusSubscriber(modid=WhiteNightMod.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class ModBusEvents {
        @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(WhiteNightMod.VESPER_CANTOR.get(),VesperCantorRenderer::new);
        }
    }
    @Mod.EventBusSubscriber(modid=WhiteNightMod.MOD_ID,value=Dist.CLIENT)
    public static class ForgeBusEvents {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
            if(event.phase!=TickEvent.Phase.END) return;
            ClientLevel level=Minecraft.getInstance().level;
            tracks.keySet().removeIf(b->b.level()!=level || b.isRemoved() || !b.isAlive() || !b.isHostile());
            if(level==null || Minecraft.getInstance().isPaused()) return;
            for(var entry:tracks.entrySet()) {
                VesperCantorEntity b=entry.getKey();
                Track tr=entry.getValue();
                int t=b.getBodyElapsed();
                if(tr.seq!=b.getBodySeq()) {tr.seq=b.getBodySeq();tr.last=-1;}
                if(tr.edge<b.edge()) for(int i=0;i<12;i++) {
                    Vec3 p=b.position().add(b.getHorizontalForward().scale(1-i*.17)).add(0,1+i*.12,0);
                    level.addParticle(ParticleTypes.END_ROD,p.x,p.y,p.z,0,.035,0);
                }
                tr.edge=b.edge();
                if(t<=tr.last) continue;
                int prev=tr.last;
                tr.last=t;
                int[] events=switch(b.getBodyClip()) {
                    case RIFT -> new int[]{7,11};
                    case STEP -> new int[]{4,12};
                    case HOLY_VERDICT -> new int[]{9,20,32};
                    case GUARD_COUNTER -> new int[]{1,11};
                    case PHASE_TRANSITION -> new int[]{20,50};
                    case SWORD_ATTACK -> new int[]{8};
                    case FLASH -> new int[]{21,35,49,63,77,91,110};
                    case ARRAY -> b.getPhase()==1?new int[]{21,35}:new int[]{21,35,49};
                    case LANCE -> new int[]{28,33};
                    default -> new int[0];
                };
                for(int stamp:events) if(prev<stamp && stamp<=t && t-stamp<=2) {
                    boolean burst=b.getBodyClip()==BodyClip.PHASE_TRANSITION || stamp==110;
                    Vec3 p=b.position().add(0,1.2,0);
                    if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p)>1024) continue;
                    AaaBridge.spawn(level,burst?"corona":b.getBodyClip().id>=18?"wake":"flare",p,b.getHorizontalForward(),burst?1.7f:.74f);
                    for(int i=0;i<(burst?40:14);i++) {
                        double ang=i*2.4;
                        level.addParticle(i%3==0?ParticleTypes.END_ROD:ParticleTypes.SNOWFLAKE,
                            p.x+cos(ang)*.6,p.y-(i%3==0?0:1),p.z+sin(ang)*.6,cos(ang)*.13,.07,sin(ang)*.13);
                    }
                }
            }
        }
        @SubscribeEvent public static void render(RenderLevelStageEvent event) {
            if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
            Minecraft mc=Minecraft.getInstance();
            if(mc.level==null) return;
            Vec3 eye=event.getCamera().getPosition();
            MultiBufferSource.BufferSource batch=mc.renderBuffers().bufferSource();
            int budget=6;
            for(VesperCantorEntity b:mc.level.getEntitiesOfClass(VesperCantorEntity.class,new net.minecraft.world.phys.AABB(eye,eye).inflate(64))) {
                if(!b.isAlive() || !b.isHostile() || b.distanceToSqr(eye)>4096) continue;
                Scene scene=new Scene(b,event.getPartialTick(),eye,event.getPoseStack(),batch);
                budget-=scene.paint(budget);
            }
        }
    }
    private static class Scene {
        final VesperCantorEntity b;
        final BodyClip clip;
        final float pt,t;
        final PoseStack ps;
        final MultiBufferSource.BufferSource batch;
        final Vec3 eye,p,d,r;
        final boolean near,detail;
        final Track track;
        VertexConsumer vc;
        Scene(VesperCantorEntity boss,float partial,Vec3 cam,PoseStack pose,MultiBufferSource.BufferSource buffers) {
            b=boss;clip=b.getBodyClip();pt=partial;t=b.getBodyElapsed()+pt;eye=cam;ps=pose;batch=buffers;
            p=b.getPosition(pt);d=b.getHorizontalForward();r=new Vec3(d.z,0,-d.x);
            near=eye.distanceToSqr(p)<1024;
            detail=eye.distanceToSqr(p)<324;
            track=tracks.computeIfAbsent(b,k->new Track());
        }
        void v(Vec3 pos,int color,double alpha) {
            Vec3 q=pos.subtract(eye);
            float a=(float)(min(1,alpha)*Mth.clamp((q.length()-.58)*.65,0,1));
            vc.vertex(ps.last().pose(),(float)q.x,(float)q.y,(float)q.z)
                .color((color>>16&255)/255f,(color>>8&255)/255f,(color&255)/255f,a)
                .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,1,0).endVertex();
        }
        void band(Vec3 a,Vec3 z,Vec3 w,Vec3 w2,int col,double opacity) {
            v(a.subtract(w),col,opacity);v(z.subtract(w2),col,opacity);
            v(z.add(w2),col,opacity);v(a.add(w),col,opacity);
        }
        void line(Vec3 a,Vec3 z,double size,int col,double alpha) {
            Vec3 w=z.subtract(a).cross(eye.subtract(a)).normalize().scale(size);
            band(a,z,w,w,col,alpha);
        }
        void spark(Vec3 center,double size,int col) {
            for(int i=0;i<4;i++) {
                double ang=PI*i/2;
                Vec3 dir=r.scale(cos(ang)).add(UP.scale(sin(ang)));
                Vec3 w=dir.cross(d).scale(size*.14);
                band(center,center.add(dir.scale(size*(i%2==0?.75:1.3))),w,Vec3.ZERO,col,.96);
            }
        }
        void ring(Vec3 center,Vec3 x,Vec3 y,double radius,double spin,int col,double alpha,int gaps) {
            // Fewer quads on sub-pixel inner rings. Lane width and markers stay unchanged.
            int n=radius<1.3?(detail?48:24):(detail?96:48);
            for(int i=0;i<n;i++) {
                if(gaps>0 && i%(n/gaps)==0) continue;
                double f=i*2*PI/n+spin,g=f+2*PI/n;
                Vec3 a=x.scale(cos(f)).add(y.scale(sin(f))),z=x.scale(cos(g)).add(y.scale(sin(g)));
                Vec3 u=center.add(a.scale(radius)),w=center.add(z.scale(radius));
                band(u,w,a.scale(.046),z.scale(.046),INK,.76*alpha);
                band(u,w,a.scale(.022),z.scale(.022),col,alpha);
                if(gaps>0 && i%(n/gaps)==1) {
                    line(u,u.add(a.scale(.24)),.032,col,alpha);
                    if(detail || radius>1.3) spark(u,.11*alpha,PEARL);
                }
            }
        }
        void lane(Vec3 a,Vec3 z,double width) {
            if(a==null||z==null) return;
            Vec3 dir=z.subtract(a).normalize(), w=dir.cross(UP).normalize();
            a=a.add(0,.045,0);z=z.add(0,.045,0);
            band(a,z,w.scale(width),w.scale(width),INK,.27);
            for(int sign:new int[]{-1,1}) {
                Vec3 offset=w.scale(width*sign);
                band(a.add(offset),z.add(offset),w.scale(.086),w.scale(.086),INK,.86);
                band(a.add(offset),z.add(offset),w.scale(.042),w.scale(.042),GOLD,.99);
                for(double j=(t*.14)%1.6;j<a.distanceTo(z);j+=1.6) {
                    Vec3 u=a.add(dir.scale(j));
                    line(u,u.add(w.scale(sign*.32)).subtract(dir.scale(.36)),.026,PEARL,.88);
                }
            }
        }
        void seam(Vec3 from,Vec3 to,double strength,int index,boolean snap) {
            if(from==null || to==null || strength<=0) return;
            Vec3 a=from.add(0,.83+.23*(index%3),0),z=to.add(0,1.45-.28*(index%3),0);
            double w=(snap?.78:.24)*strength;
            for(int i=0;i<12;i++) {
                double f=i/12.,g=(i+1)/12.;
                Vec3 u=a.lerp(z,f),v=a.lerp(z,g);
                Vec3 l=UP.scale(w*sin(PI*f)),h=UP.scale(w*sin(PI*g));
                ribbon(u,v,l,h,snap?GOLD:b.getPhase()==2?LILAC:ICE,strength);
                line(u.add(l.scale(1.06)),v.add(h.scale(1.06)),.022,GOLD,strength);
                if(detail && i%4==2) spark(u,(snap?.48:.12)*strength,GOLD);
            }
        }

        // Adjacent strips avoid z fighting and order-dependent overlap in Fabulous.
        void ribbon(Vec3 a,Vec3 z,Vec3 w,Vec3 h,int hue,double alpha) {
            if (alpha<=0) return;
            for (int sign:new int[]{-1,1}) {
                Vec3 l=w.scale(sign),q=h.scale(sign);
                v(a,PEARL,alpha);v(z,PEARL,alpha);
                v(z.add(q.scale(.28)),hue,alpha);v(a.add(l.scale(.28)),hue,alpha);
                v(a.add(l.scale(.28)),hue,alpha);v(z.add(q.scale(.28)),hue,alpha);
                v(z.add(q.scale(.74)),INK,.88*alpha);v(a.add(l.scale(.74)),INK,.88*alpha);
                v(a.add(l.scale(.74)),INK,.88*alpha);v(z.add(q.scale(.74)),INK,.88*alpha);
                v(z.add(q),hue,0);v(a.add(l),hue,0);
            }
        }
        void wings(double s) {
            Vec3 origin=p.subtract(d.scale(1.16)).add(0,1.8,0);
            for(int sign:new int[]{-1,1}) for(int feather=0;feather<9;feather++) {
                double ang=1.08-feather*.16+.055*sin(t*.28+feather*.8);
                double len=(feather%3==0?5.6:4.45)-feather*.17;
                Vec3 axis=r.scale(sign*cos(ang)).add(UP.scale(sin(ang)));
                Vec3 normal=UP.scale(cos(ang)).subtract(r.scale(sign*sin(ang)));
                Vec3 prev=origin,w=Vec3.ZERO;
                for(int j=1;j<=10;j++) {
                    double f=j*.1;
                    Vec3 next=origin.add(axis.scale(len*f*s)).add(normal.scale((f*f-f)*1.4*s)).subtract(d.scale(f*f));
                    Vec3 h=normal.scale(.255*s*sin(PI*f));
                    ribbon(prev,next,w,h,feather%3==0?GOLD:feather%2==0?ICE:LILAC,s*.9);
                    if(feather%3==0) line(prev.add(w),next.add(h),.024,GOLD,s);
                    prev=next;w=h;
                }
                spark(prev,.2*s,GOLD);
            }
        }
        void spiral(Vec3 a,Vec3 z,double power) {
            if(a==null || z==null || power<=0) return;
            Vec3 side=z.subtract(a).cross(UP).normalize();
            for(int k=0;k<3;k++) {
                Vec3 prev=a.add(UP);
                for(int i=1;i<=56;i++) {
                    double f=i/56.,angle=k*2*PI/3+f*PI*5-t*.22;
                    double radius=sin(f*PI)*power*1.26;
                    Vec3 next=a.lerp(z,f).add(0,1.45+radius*sin(angle),0).add(side.scale(radius*cos(angle)));
                    line(prev,next,.046*power,k==0?GOLD:k==1?PEARL:ICE,power);
                    if(i%9==4) spark(next,.18*power,GOLD);
                    prev=next;
                }
            }
        }
        void shards(Vec3 a,Vec3 z,double age,int index) {
            if(!near || age<0 || age>=10 || a==null || z==null) return;
            double s=1-age/10;
            for(int i=0;i<22;i++) {
                double k=(index*31+i)*2.39996;
                Vec3 center=a.lerp(z,(i+.5)/22).add(sin(k)*age*.18,1.1+age*(.18+.17*cos(k)),cos(k)*age*.15);
                Vec3 axis=UP.scale(.44*s).add(r.scale(.16*s*sin(k)));
                Vec3 w=r.scale(.13*s);
                band(center.subtract(axis),center,Vec3.ZERO,w,INK,s);
                band(center,center.add(axis),w,Vec3.ZERO,i%3==0?GOLD:ICE,s);
                if(i%5==0) spark(center,.16*s,PEARL);
            }
        }

        void slash(double age,double tilt,double sign) {
            if(age<0 || age>7) return;
            double alpha=min(1,(7-age)/4);
            Vec3 core=p.add(0,1.54,0);
            Vec3 axis=r.scale(cos(tilt)*sign).add(UP.scale(sin(tilt)));
            int n=detail?42:24;
            for(int i=0;i<n;i++) {
                double f=(double)i/n,g=(i+1.)/n;
                double start=-1.35+min(age,4)*.11, length=2.44*min(1,.46+age*.28);
                Vec3 a=axis.scale(sin(start+length*f)).add(d.scale(cos(start+length*f)));
                Vec3 z=axis.scale(sin(start+length*g)).add(d.scale(cos(start+length*g)));
                double reach=switch(clip) {
                    case GUARD_COUNTER -> 5.6;
                    case HOLY_VERDICT -> t<16?5.25:t<28?5.5:3.6;
                    case SWORD_ATTACK -> WhiteNightConfig.MELEE_REACH.get();
                    case STEP -> 5;
                    default -> 3.3;
                };
                double radius=reach*(.69+.24*min(1,age*.5));
                a=new Vec3(a.x,1.17*tanh(a.y*radius/1.17)/radius,a.z);
                z=new Vec3(z.x,1.17*tanh(z.y*radius/1.17)/radius,z.z);
                Vec3 u=core.add(a.scale(radius)),v=core.add(z.scale(radius));
                double s=sin(PI*f)*.57,h=sin(PI*g)*.57;
                Vec3 l=a.scale(s),q=z.scale(h);
                ribbon(u,v,l,q,b.getPhase()==2?LILAC:ICE,alpha);
                ribbon(u.subtract(a.scale(.92)),v.subtract(z.scale(.92)),l.scale(.24),q.scale(.24),GOLD,alpha*.85);
                if(i%3!=0) line(u.subtract(a.scale(.57)),v.subtract(z.scale(.57)),.024,GOLD,alpha);
                if(detail) band(u.add(l.scale(1.36)),v.add(q.scale(1.36)),l.scale(.05),q.scale(.05),GOLD,alpha);
                if(i%9==4) spark(u.add(l),s*.45*alpha,PEARL);
            }
        }
        void translate(Vec3 pos) {ps.translate(pos.x-eye.x,pos.y-eye.y,pos.z-eye.z);}
        int ghosts(int limit) {
            if(!near || !clip.isMeleeSkill() || clip==BodyClip.GUARD_HOLD || clip==BodyClip.GUARD_START) return 0;
            int count=0;
            RenderType type=RenderType.entityTranslucent(VesperCantorModel.getDiffuseTexture(b,pt));
            VertexConsumer buffer=batch.getBuffer(type);
            for(var it=track.frames.descendingIterator();it.hasNext() && count<min(detail?4:2,limit);) {
                Frame f=it.next();
                float age=b.tickCount+pt-f.tick;
                if(age>4.7 || f.base.distanceToSqr(p)<.33 || f.base.distanceToSqr(eye)<2) continue;
                count++;
                for(Joint j:f.joints) {
                    if(!detail && (j.bone.getName().startsWith("orbit_") || j.bone.getName().startsWith("cape_"))) continue;
                    ps.pushPose();
                    translate(f.base);
                    ps.mulPoseMatrix(j.transform);
                    renderGeoBoneCubes(ps,buffer,.36f,.76f,1f,.19f*(1-age/5),j.bone,LightTexture.FULL_BRIGHT);
                    ps.popPose();
                }
            }
            batch.endBatch(type);
            return count;
        }
        void blade(int i,Vec3 pos,Vec3 dir) {
            BakedGeoModel model=GeckoLibCache.getBakedModels().get(BLADE_GEO_IDS[i]);
            if(model==null || dir.lengthSqr()<.0001) return;
            ps.pushPose();
            translate(pos);
            ps.mulPose(new Quaternionf().rotationTo(0,1,0,(float)dir.x,(float)dir.y,(float)dir.z));
            for(GeoBone bone:model.topLevelBones()) renderGeoBoneCubes(ps,vc,1,1,1,1,bone,LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
        Vec3 dock(int i) {
            return p.subtract(d.scale(1)).add(r.scale((i<3?1:-1)*(1+i%3*.38))).add(0,2.24-i%3*.54,0);
        }
        void swords(boolean mesh) {
            int mask=resolveAtomicDetachedMask(b,pt);
            for(int i=0;i<6;i++) {
                Vec3 pos=dock(i), dir=UP;
                if((mask&(1<<i))==0) {
                    if(!mesh && i<b.edge()) {
                        Vec3 top=pos.add(0,.8,0);
                        Frame f=track.frames.peekLast();
                        SwordSlot slot=SwordSlot.values()[i];
                        if(f!=null && b.tickCount-f.tick<3) for(Joint j:f.joints) {
                            if(!slot.socketBone.equals(j.bone.getName())) continue;
                            float x=(float)-slot.bindPivotX,y=(float)slot.bindPivotY,z=(float)slot.bindPivotZ;
                            pos=world(j.transform,f.base,x,y,z);
                            float radians=(float)toRadians(slot.nativeBladeZDeg);
                            top=world(j.transform,f.base,x+(float)sin(radians)*1.35f,y+(float)cos(radians)*1.35f,z);
                        }
                        spark(pos,.21,GOLD);
                        line(pos,top,.047,GOLD,.89);
                        spark(top,.16,PEARL);
                    }
                    continue;
                }
                if(clip==BodyClip.ARRAY || clip==BodyClip.FLASH) {
                    Vec3 n=b.point("n"+i);
                    if(n==null) continue;
                    double fly=Mth.clamp((t-i*.6)/9,0,1);
                    double recall=Mth.clamp((t-(clip==BodyClip.FLASH?108:b.getPhase()==1?40:54))/8,0,1);
                    pos=pos.lerp(n.add(0,SwordSlot.values()[i].tipOffsetBlocks,0),fly*(1-recall)).add(0,2*sin(fly*PI),0);
                    dir=UP.scale(-1);
                    if(!mesh) {
                        boolean active=t>=12 && t<96 && SwordTiming.node((int)(t-12)/14)==i;
                        ring(n.add(0,.06,0),EAST,new Vec3(0,0,1),active?1.2:.79,t*.04,active?GOLD:ICE,.92,6);
                        if(active) {
                            spark(pos.add(0,.45,0),.56,GOLD);
                            ribbon(n,n.add(0,3.7,0),r.scale(.25),Vec3.ZERO,GOLD,.8);
                        }
                        if(near && t>11 && t<108) {
                            Vec3 next=b.point("n"+((i+1)%6));
                            if(next!=null) {
                                Vec3 off=next.subtract(n).cross(UP).normalize().scale(.05);
                                band(n.add(0,.054,0),next.add(0,.054,0),off,off,LILAC,.68);
                            }
                        }
                    }
                } else if(clip==BodyClip.LANCE) {
                    double angle=i*PI/3+t*.24, radius=2.15*Mth.clamp((26-t)/10,0,1);
                    pos=p.add(0,1.55,0).add(d.scale(t<27?t*.055:1.6)).add(r.scale(cos(angle)*radius)).add(0,sin(angle)*radius,0);
                    dir=d;
                    if(t>=26 && i>0 && t<36) continue;
                    if(t>=36) pos=pos.lerp(dock(i),(t-36)/8);
                    if(!mesh) {
                        if(t>=24 && t<36) {
                            Vec3 end=pos.add(dir.scale(4.5));
                            ribbon(pos,end,UP.scale(.62),Vec3.ZERO,GOLD,1);
                            ribbon(pos,end,r.scale(.62),Vec3.ZERO,ICE,1);
                            spark(end,.66,PEARL);
                        }
                        line(pos,pos.add(dir.scale(2)),.062,GOLD,.92);
                        spark(pos.add(dir.scale(2)),.25,PEARL);
                    }
                } else if(clip==BodyClip.GUARD_HOLD) {
                    pos=p.add(d.scale(1.1)).add(r.scale(i<3?-.65:.65)).add(0,.65+(i%3)*.42,0);
                    dir=UP.add(r.scale(i<3?1:-1)).normalize();
                } else {
                    Vec3 u=b.point("u"+i),v=b.point("v"+i);
                    if(u==null||v==null) continue;
                    double f=b.volley()+pt-10*i;
                    dir=v.subtract(u).normalize();
                    Vec3 tip=u.lerp(v,Mth.clamp((f-7)/5,0,1));
                    pos=tip.subtract(dir.scale(SwordSlot.values()[i].tipOffsetBlocks)).lerp(pos,Mth.clamp((f-12)/6,0,1));
                    if(!mesh && f<12) {
                        line(u,v,.045,INK,.91);
                        line(u,v,.018,GOLD,1);
                        spark(tip,.28,PEARL);
                        if(f>=7) seam(u.subtract(UP),tip.subtract(UP),.86,0,false);
                    }
                }
                if(mesh) blade(i,pos,dir);
            }
        }
        int paint(int limit) {
            int spent=ghosts(limit);
            RenderType type=RenderType.entityCutoutNoCull(VesperCantorModel.getDiffuseTexture(b,pt));
            vc=batch.getBuffer(type);
            swords(true);
            batch.endBatch(type);
            vc=batch.getBuffer(LIGHT);
            swords(false);
            if(detail && clip.isMeleeSkill()) {
                Frame prev=null;
                for(Frame f:track.frames) {
                    double age=b.tickCount+pt-f.tick;
                    if(prev!=null && age<3.2 && f.tip.distanceToSqr(prev.tip)<12) {
                        Vec3 a=prev.tip.lerp(prev.hilt,.36),z=f.tip.lerp(f.hilt,.36);
                        band(a,z,prev.tip.subtract(a),f.tip.subtract(z),ICE,.39*(1-age/3.2));
                        line(prev.tip,f.tip,.029,PEARL,.8*(1-age/3.2));
                    }
                    prev=f;
                }
            }
            Vec3 a=b.point("a"),z=b.point("b"),center=p.add(0,clip==BodyClip.PHASE_TRANSITION?3.78:1.86,0).subtract(d.scale(.97));
            if(clip==BodyClip.PHASE_TRANSITION || b.edge()==6 || b.getPhase()==2 && near) {
                boolean change=clip==BodyClip.PHASE_TRANSITION;
                double scale=change?Mth.clamp((t-10)/22,0,1)*Mth.clamp((64-t)/12,0,1):1;
                if(scale>.02) {
                    ring(center,r,UP,(change?3.4:1.48)*scale,(b.tickCount+pt)*.028,GOLD,scale,12);
                    if(change) {
                        if(near) wings(scale);
                        for(int i=0;i<12;i++) {
                            double ang=i*PI/6+t*.028;
                            Vec3 axis=r.scale(cos(ang)).add(UP.scale(sin(ang)));
                            Vec3 cross=UP.scale(cos(ang)).subtract(r.scale(sin(ang)));
                            Vec3 mid=center.add(axis.scale(3.1*scale));
                            band(mid.subtract(axis.scale(.23)),mid,Vec3.ZERO,cross.scale(.12),GOLD,scale);
                            band(mid,mid.add(axis.scale(.23)),cross.scale(.12),Vec3.ZERO,ICE,scale);
                        }
                        ring(center,r,UP,2.85*scale,-t*.07,LILAC,scale,6);
                        ring(center,r,UP,2.56*scale,t*.04,ICE,scale,3);
                        if(t>=50) ring(p.add(0,.08,0),r,d,(t-49)*.64,0,GOLD,scale,12);
                    }
                }
            }
            switch(clip) {
                case SWORD_ATTACK -> slash(t-7,-.15,1);
                case HOLY_VERDICT -> {
                    slash(t-8,-.16,1);
                    slash(t-19,.48,-1);
                    if(t>=26 && t<33) lane(a,z,2.0);
                    slash(t-32,-.45,1);
                    if(t>34) seam(a,z,(42-t)/8,1,false);
                }
                case GUARD_HOLD,GUARD_COUNTER -> {
                    if(clip==BodyClip.GUARD_HOLD || t<4) {
                        Vec3 front=p.add(d.scale(1.25)).add(0,1.54,0);
                        ring(front,r,UP,1.43,t*.05,GOLD,1,8);
                        spark(front,.64,GOLD);
                    }
                    if(clip==BodyClip.GUARD_COUNTER) slash(t-10,.29,-1);
                }
                case STEP -> slash(t-11,-.37,1);
                case LANCE,RIFT -> {
                    int start=clip==BodyClip.LANCE?28:7;
                    if(t<=start) lane(a,z,start==28?1.9:1.32);
                    else {
                        seam(a,t<start+5?p:z,min(1,(start+12-t)/6),0,start==28);
                        if(near) spiral(a,t<start+5?p:z,min(1,(start+13-t)/8));
                        if(t<start+7) ring(p.add(0,1.43,0),r,UP,.5+(t-start)*.14,0,ICE,.9,6);
                    }
                }
                case FLASH,ARRAY -> {
                    int count=clip==BodyClip.FLASH?6:b.getPhase()==2?3:2;
                    for(int i=0;i<count;i++) {
                        float age=t-12-i*14;
                        if(age<0) break;
                        if(age<10) lane(a,z,1.24);
                        if(clip==BodyClip.FLASH && t>=96 && t<=110) {
                            Vec3 start=b.point("s"+i),end=b.point("e"+i);
                            if(start!=null && end!=null) {
                                Vec3 edge=end.subtract(start).cross(UP).normalize().scale(1.35);
                                for(int sign:new int[]{-1,1}) {
                                    Vec3 off=edge.scale(sign).add(0,.07,0);
                                    band(start.add(off),end.add(off),edge.scale(.038),edge.scale(.038),GOLD,.96);
                                }
                            }
                        }
                        if(age<10) continue;
                        if(age>=10) {
                            double opacity=clip==BodyClip.FLASH?min(1,(120-t)/10):min(1,(21-age)/7);
                            seam(b.point("s"+i),age<13?p:b.point("e"+i),opacity,i,t>=110);
                            if(clip==BodyClip.FLASH && t>=110) shards(b.point("s"+i),b.point("e"+i),t-110,i);
                            if(age<16) slash(age-9,(i%3-1)*.42,i%2==0?1:-1);
                        }
                    }
                }
                default -> {}
            }
            batch.endBatch(LIGHT);
            return spent;
        }
    }
}