package pvp.taotie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A frozen skin and armor mesh, not an Entity: no inventory, hitbox, AI or network entity. */
@Mod.EventBusSubscriber(modid=TaotieMod.MOD_ID,value=Dist.CLIENT)
public final class ShadowEchoClient {
    private record Echo(Vec3 pos, float yaw, long born, ResourceLocation skin, ResourceLocation outerTex,
        ResourceLocation innerTex, PlayerModel<AbstractClientPlayer> body, HumanoidModel<AbstractClientPlayer> outer,
        HumanoidModel<AbstractClientPlayer> inner) {}
    private static final List<Echo> ACTIVE = new ArrayList<>();
    private static ClientLevel level;
    private ShadowEchoClient() {}
    private static void world(ClientLevel next) { if (next!=level) { ACTIVE.clear(); level=next; } }

    static void spawn(TaotieNet.VfxS2C msg) {
        Minecraft mc=Minecraft.getInstance();
        world(mc.level);
        if (level==null || !(level.getEntity(msg.extra()) instanceof AbstractClientPlayer source)) return;
        boolean slim="slim".equals(source.getModelName());
        var models=mc.getEntityModels();
        var body=new PlayerModel<AbstractClientPlayer>(models.bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim);
        float gait=source.walkAnimation.position(), amount=Math.min(source.walkAnimation.speed(),1F);
        body.crouching=source.isCrouching();
        body.setupAnim(source,gait,amount,source.tickCount,0,(float)msg.dy());
        var outer=new HumanoidModel<AbstractClientPlayer>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        var inner=new HumanoidModel<AbstractClientPlayer>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        body.copyPropertiesTo(outer); body.copyPropertiesTo(inner);
        inner.setAllVisible(false); inner.body.visible=true; inner.leftLeg.visible=true; inner.rightLeg.visible=true;
        // The transformed caster wears the bound Taotie set. Honor installed artwork; vanilla metal is a safe fallback.
        ResourceLocation o=armor(mc,1), n=armor(mc,2);
        if (ACTIVE.size()>=32) ACTIVE.remove(0);
        ACTIVE.add(new Echo(new Vec3(msg.x(),msg.y(),msg.z()),(float)msg.dx(),level.getGameTime(),
            source.getSkinTextureLocation(),o,n,body,outer,inner));
    }
    private static ResourceLocation armor(Minecraft mc,int layer) {
        ResourceLocation custom=new ResourceLocation("taotie","textures/models/armor/taotie_layer_"+layer+".png");
        return mc.getResourceManager().getResource(custom).isPresent()?custom:
            new ResourceLocation("minecraft","textures/models/armor/netherite_layer_"+layer+".png");
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        world(Minecraft.getInstance().level);
        if (level!=null) ACTIVE.removeIf(v->level.getGameTime()-v.born()>=HungerRules.ECHO_TICKS);
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc=Minecraft.getInstance(); world(mc.level);
        if (ACTIVE.isEmpty()) return;
        var batch=mc.renderBuffers().bufferSource();
        Vec3 cam=e.getCamera().getPosition(); PoseStack pose=e.getPoseStack();
        for (Echo v:ACTIVE) {
            double age=level.getGameTime()-v.born()+e.getPartialTick();
            float alpha=(float)Math.max(0,Math.min(1,(HungerRules.ECHO_TICKS-age)/8.0));
            if (alpha<=0) continue;
            Vec3 rel=v.pos().subtract(cam); pose.pushPose();
            try {
                pose.translate(rel.x,rel.y,rel.z);
                pose.mulPose(Axis.YP.rotationDegrees(180-v.yaw()));
                pose.scale(-.9375F,-.9375F,.9375F); pose.translate(0,-1.501,0);
                var skin=RenderType.entityTranslucent(v.skin());
                var outer=RenderType.entityTranslucent(v.outerTex());
                var inner=RenderType.entityTranslucent(v.innerTex());
                v.body().renderToBuffer(pose,batch.getBuffer(skin),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.80F,.70F,.90F,alpha);
                v.inner().renderToBuffer(pose,batch.getBuffer(inner),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.78F,.56F,.91F,.90F*alpha);
                v.outer().renderToBuffer(pose,batch.getBuffer(outer),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.81F,.63F,.91F,.93F*alpha);
                batch.endBatch(skin); batch.endBatch(inner); batch.endBatch(outer);
            } finally { pose.popPose(); }
        }
    }
}
