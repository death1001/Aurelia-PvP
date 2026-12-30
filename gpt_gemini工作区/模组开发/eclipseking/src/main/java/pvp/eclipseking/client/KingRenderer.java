package pvp.eclipseking.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import pvp.eclipseking.*;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.RenderUtils;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public final class KingRenderer extends GeoObjectRenderer<GeoAnimatable> {
    static final ResourceLocation GEO=asset("geo/eclipse_king.geo.json");
    static final ResourceLocation BASE=asset("textures/entity/eclipse_king.png");
    static final ResourceLocation GLOW=asset("textures/entity/eclipse_king_glowmask.png");
    static final ResourceLocation[] SKIN={BASE,BASE,asset("textures/entity/eclipse_form2.png"),asset("textures/entity/eclipse_form3.png")};
    static final ResourceLocation[] LIGHTS={GLOW,GLOW,asset("textures/entity/eclipse_form2_glow.png"),asset("textures/entity/eclipse_form3_glow.png")};
    static final RenderType[] DISCS={null,null,HalberdFX.layer("eclipse_disc2"),HalberdFX.layer("eclipse_disc3")};
    static final KingRenderer INSTANCE=new KingRenderer();
    private static ResourceLocation asset(String path) { return new ResourceLocation("eclipseking",path); }
    private KingRenderer() {
        super(new GeoModel<GeoAnimatable>() {
            public ResourceLocation getModelResource(GeoAnimatable a){return GEO;}
            public ResourceLocation getTextureResource(GeoAnimatable a){return BASE;}
            public ResourceLocation getAnimationResource(GeoAnimatable a){return null;}
        });
    }

    static final class Motion { boolean flying; int landed=-100; }
    static final WeakHashMap<AbstractClientPlayer,Motion> motions=new WeakHashMap<>();
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof AbstractClientPlayer p)) return;
        if(!KingSync.clientActive(p.getUUID())) {
            if(motions.remove(p)!=null) p.refreshDimensions();
            return;
        }
        var m=motions.computeIfAbsent(p,k->{p.refreshDimensions();return new Motion();});
        if(m.flying && p.onGround()) m.landed=p.tickCount;
        m.flying=!p.onGround();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void world(RenderPlayerEvent.Pre e) {
        if(!(e.getEntity() instanceof AbstractClientPlayer p) || !KingSync.clientActive(p.getUUID())
            || p.isSpectator() || p.isInvisible()) return;
        var model=GeckoLibCache.getBakedModels().get(GEO);
        if(model==null) return;
        e.setCanceled(true);
        var s=e.getPoseStack();
        float dt=e.getPartialTick();
        s.pushPose();
        try {
            var action=KingSync.get(p.getUUID());
            int move=action.melee();
            long age=p.level().getGameTime()-action.meleeStart();
            float bodyYaw=Mth.rotLerp(dt,p.yBodyRotO,p.yBodyRot);
            if(move!=0 && move!=4 && action.meleeFrame(age)>=(move==3?13:move==2?7:5))bodyYaw=action.meleeYaw();
            var skill=RoyalVisuals.action(p.getUUID());
            if(skill!=null){
                // Dash direction changes on the authoritative movement path. Other casts lock the supplied bearing.
                double dx=p.getX()-p.xo,dz=p.getZ()-p.zo;
                bodyYaw=skill.kind()==7 && dx*dx+dz*dz>.006? (float)Math.toDegrees(Math.atan2(-dx,dz)):skill.yaw();
            }

            Motion motion=motions.get(p);
            var pose=KingPose.sample(p,dt,motion==null?-100:motion.landed);
            var nativePose=NativeSpearPose.read(p,dt,pose);
            s.mulPose(Axis.YP.rotationDegrees(180-(nativePose==null?bodyYaw:pose.royal()>=6?Mth.rotLerp(pose.nativeWeight(),bodyYaw,nativePose.yaw):nativePose.yaw)));
            s.scale(KingScale.BODY,KingScale.BODY,KingScale.BODY);
            boolean close=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position())<48*48;
            for(var root:model.topLevelBones())
                INSTANCE.draw(s,p,e.getMultiBufferSource(),e.getPackedLight(),pose,root,false,close,nativePose);
        } finally {s.popPose();}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hands(RenderHandEvent e) {
        var p=Minecraft.getInstance().player;
        if(p==null || !KingSync.clientActive(p.getUUID()) || p.isSpectator()) return;
        var model=GeckoLibCache.getBakedModels().get(GEO);
        if(model==null) return;
        e.setCanceled(true);
        if(e.getHand()!=InteractionHand.MAIN_HAND) return;
        var hand=model.getBone("hand_r").orElseThrow();
        var forearm=model.getBone("elbow_r").orElseThrow();
        PoseStack s=e.getPoseStack();
        s.pushPose();
        try {
            float swing=Mth.sin(e.getSwingProgress()*Mth.PI);
            s.translate(.48-.06*swing,-.36+.016*Mth.sin((p.tickCount+e.getPartialTick())*.14f),-.76);
            s.mulPose(Axis.XP.rotation(-.18f-.48f*swing));
            Motion motion=motions.get(p);var view=KingPose.sample(p,e.getPartialTick(),motion==null?-100:motion.landed);
            var nativePose=NativeSpearPose.read(p,e.getPartialTick(),view);
            if(nativePose!=null&&view.royal()>=6){
                var skill=new PoseStack();var ef=new PoseStack();KingMotion.first(skill,view);nativePose.first(ef);
                var a=skill.last().pose();var b=ef.last().pose();
                var v=a.getTranslation(new org.joml.Vector3f()).lerp(b.getTranslation(new org.joml.Vector3f()),view.nativeWeight());
                s.translate(v.x,v.y,v.z);
                s.mulPose(a.getUnnormalizedRotation(new org.joml.Quaternionf()).slerp(b.getUnnormalizedRotation(new org.joml.Quaternionf()),view.nativeWeight()));
            }else if(nativePose!=null)nativePose.first(s);else KingMotion.first(s,view);
            s.scale(.57f,.57f,.57f);
            s.translate(-hand.getPivotX()/16,-1.255,.434);
            INSTANCE.draw(s,p,e.getMultiBufferSource(),e.getPackedLight(),view,forearm,true,true,nativePose);
        } finally {s.popPose();}
    }
    @SubscribeEvent public static void staggerFov(ComputeFovModifierEvent e) {
        var r=KingSync.get(e.getPlayer().getUUID());
        if(r!=null && r.down()) e.setNewFovModifier(1);
    }
    void draw(PoseStack s,AbstractClientPlayer p,MultiBufferSource out,int light,KingPose pose,
              GeoBone root,boolean first,boolean close,NativeSpearPose nativePose) {
        int f=KingSync.get(p.getUUID()).form();
        var grip=new PoseStack();
        var rig=!first && close && nativePose!=null && pose.royal()<6?new KingRig(root,pose,nativePose):
            !first && pose!=null && KingMotion.kind(pose)!=0?new KingRig(root,pose):null;
        if(pose.royal()>=6&&nativePose!=null){
            if(rig!=null&&close)rig.blend(new KingRig(root,pose,nativePose),pose.nativeWeight());
            nativePose=null;
        }
        pass(s,pose,rig,nativePose,first,root,out.getBuffer(RenderType.entityCutoutNoCull(SKIN[f])),light,grip);
        if(close) pass(s,pose,rig,nativePose,first,root,out.getBuffer(RenderType.eyes(LIGHTS[f])),LightTexture.FULL_BRIGHT,null);
        if(!first && f>=2 && root.getName().equals("root")){
            s.pushPose();s.translate(0,2.53,.64);
            float radius=f==2?.76f:.86f;
            var b=out.getBuffer(DISCS[f]);
            HalberdFX.quad(s,b,HalberdFX.p(-radius,radius,0),HalberdFX.p(radius,radius,0),HalberdFX.p(radius,-radius,0),HalberdFX.p(-radius,-radius,0),255);
            s.popPose();
            if(f==3 && close){
                var shard=out.getBuffer(RoyalVisuals.SOLID);
                for(int i=0;i<6;i++){double a=pose.clock()*.043+i*Math.PI/3;
                    s.pushPose();s.translate(1.09*Math.sin(a),1.55+.42*Math.sin(a*2+.4),.67*Math.cos(a));s.mulPose(Axis.YP.rotation((float)-a));s.mulPose(Axis.ZP.rotation(.37f));
                    var top=RoyalVisuals.pt(0,.23,0);var bot=RoyalVisuals.pt(0,-.14,0);
                    for(int j=0;j<3;j++){double u=j*2*Math.PI/3,v=(j+1)*2*Math.PI/3;var A=RoyalVisuals.pt(.075*Math.cos(u),0,.075*Math.sin(u));var B=RoyalVisuals.pt(.075*Math.cos(v),0,.075*Math.sin(v));RoyalVisuals.tri(s,shard,top,A,B,j==0?0xffdc8b:j==1?0xec6430:0x692938,240);RoyalVisuals.tri(s,shard,bot,B,A,0x9d3931,235);}s.popPose();}
            }
        }
        if(!p.getMainHandItem().isEmpty()) {
            if(first) {
                KingPose.x(grip,-.38f);
                KingPose.y(grip,1.13f);
            }
            if(first)SolarEdge.reset(p);
            if(!first&&close&&root.getName().equals("root"))
                SolarEdge.draw(p,s,grip,out,nativePose,pose);
            Minecraft.getInstance().getItemRenderer().renderStatic(p.getMainHandItem(),ItemDisplayContext.NONE,
                light,OverlayTexture.NO_OVERLAY,grip,out,p.level(),p.getId());
        }
    }
    static void compactOrnaments(PoseStack s,GeoBone b){
        // Helmet ornaments may exceed the anatomical silhouette; compact them about their
        // base so a normal two-block doorway no longer slices through a giant crest.
        if(b.getName().equals("lion_crown")){
            RenderUtils.translateToPivotPoint(s,b);s.scale(1,.53f,1);RenderUtils.translateAwayFromPivotPoint(s,b);
        }else if(b.getName().equals("sunwheel")){
            RenderUtils.translateToPivotPoint(s,b);s.scale(.78f,.73f,.78f);RenderUtils.translateAwayFromPivotPoint(s,b);
        }
    }
    void pass(PoseStack s,KingPose pose,KingRig rig,NativeSpearPose nativePose,boolean first,GeoBone b,VertexConsumer buf,int light,PoseStack grip) {
        s.pushPose();
        if(first){if(pose!=null)KingMotion.viewBone(s,pose,b);}
        else if(rig!=null)rig.apply(s,b);else if((nativePose==null || !nativePose.apply(s,b)) && pose!=null)pose.apply(s,b);
        compactOrnaments(s,b);
        if(b.getName().equals("red_grip") && grip!=null) {
            RenderUtils.translateToPivotPoint(s,b);
            grip.last().pose().set(s.last().pose());
            grip.last().normal().set(s.last().normal());
        } else {
            String name=b.getName();
            boolean fragment=pose!=null && name.startsWith("sun_shard_");
            boolean spent=fragment && name.charAt(name.length()-1)-'0'>=pose.sun();
            boolean heart=pose!=null && name.equals("sun_heart");
            if(grip!=null || !(spent || heart && pose.open()==0)) {
                float tone=spent?.19f:heart && pose.open()==0?.55f:1;
                renderCubesOfBone(s,b,buf,(fragment && !spent || heart && pose.open()>0)?LightTexture.FULL_BRIGHT:light,
                    OverlayTexture.NO_OVERLAY,tone,tone,tone,1);
                // The authored emissive trim faces forward. Reflect just this trim onto the back.
                if(grip==null && fragment) {
                    s.pushPose();
                    s.translate(0,0,17.7/16);
                    s.scale(1,1,-1);
                    renderCubesOfBone(s,b,buf,light,OverlayTexture.NO_OVERLAY,1,.76f,.42f,1);
                    s.popPose();
                }
            }
            for(var child:b.getChildBones()) pass(s,pose,rig,nativePose,first,child,buf,light,grip);
        }
        s.popPose();
    }
}
