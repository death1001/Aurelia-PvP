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
            s.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(dt,p.yBodyRotO,p.yBodyRot)));
            Motion motion=motions.get(p);
            var pose=KingPose.sample(p,dt,motion==null?-100:motion.landed);
            boolean close=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position())<48*48;
            for(var root:model.topLevelBones())
                INSTANCE.draw(s,p,e.getMultiBufferSource(),e.getPackedLight(),pose,root,false,close);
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
        PoseStack s=e.getPoseStack();
        s.pushPose();
        try {
            float swing=Mth.sin(e.getSwingProgress()*Mth.PI);
            s.translate(.48-.06*swing,-.36+.016*Mth.sin((p.tickCount+e.getPartialTick())*.14f),-.76);
            s.mulPose(Axis.XP.rotation(-.18f-.48f*swing));
            s.scale(.57f,.57f,.57f);
            s.translate(-hand.getPivotX()/16,-1.255,.434);
            INSTANCE.draw(s,p,e.getMultiBufferSource(),e.getPackedLight(),null,hand,true,true);
        } finally {s.popPose();}
    }
    void draw(PoseStack s,AbstractClientPlayer p,MultiBufferSource out,int light,KingPose pose,
              GeoBone root,boolean first,boolean close) {
        var grip=new PoseStack();
        pass(s,pose,root,out.getBuffer(RenderType.entityCutoutNoCull(BASE)),light,grip);
        if(close) pass(s,pose,root,out.getBuffer(RenderType.eyes(GLOW)),LightTexture.FULL_BRIGHT,null);
        if(!p.getMainHandItem().isEmpty()) {
            if(first) {
                KingPose.x(grip,-.38f);
                KingPose.y(grip,1.13f);
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(p.getMainHandItem(),ItemDisplayContext.NONE,
                light,OverlayTexture.NO_OVERLAY,grip,out,p.level(),p.getId());
        }
    }
    void pass(PoseStack s,KingPose pose,GeoBone b,VertexConsumer buf,int light,PoseStack grip) {
        s.pushPose();
        if(pose!=null) pose.apply(s,b);
        if(b.getName().equals("red_grip") && grip!=null) {
            RenderUtils.translateToPivotPoint(s,b);
            grip.last().pose().set(s.last().pose());
            grip.last().normal().set(s.last().normal());
        } else {
            renderCubesOfBone(s,b,buf,light,OverlayTexture.NO_OVERLAY,1,1,1,1);
            for(var child:b.getChildBones()) pass(s,pose,child,buf,light,grip);
        }
        s.popPose();
    }
}
