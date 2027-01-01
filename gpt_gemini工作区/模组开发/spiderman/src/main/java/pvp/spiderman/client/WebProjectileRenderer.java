package pvp.spiderman.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import pvp.spiderman.entity.WebProjectile;

public class WebProjectileRenderer extends EntityRenderer<WebProjectile> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("spiderman", "textures/entity/spiderman.png");

    public WebProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(WebProjectile entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (entity.stuck()) return;
        var origin = entity.getPosition(partialTick);
        var eye = entityRenderDispatcher.camera.getPosition().subtract(origin);
        var silk = new Silk(buffer.getBuffer(SilkLayer.TYPE),
                poseStack.last().pose(), eye);
        var zero = net.minecraft.world.phys.Vec3.ZERO;
        var shooter = entity.level().getEntity(entity.source());
        if (entity.pulling() && shooter != null) {
            silk.cable(Silk.hand(shooter,partialTick).subtract(origin),zero,0,.15,true);
        } else {
            silk.cable(entity.getDeltaMovement().normalize().scale(-2.2),zero,0,.06,false);
        }
        // Compact pointed flight shuttle; reserve the broad web rosette for confirmed impact.
        var velocity=entity.getDeltaMovement().normalize();
        silk.badge(zero,.17,entity.pulling()?Silk.RED:Silk.ICE,228);
        silk.tug(velocity.scale(.13),velocity,entity.pulling()?Silk.GOLD:Silk.ICE,220);
        for (int i=0; i<4; i++) {
            var arm = Silk.radial(entity.tickCount + partialTick + i*Math.PI/4, .17, i%2==0?.09:-.09);
            silk.line(arm,arm.scale(-1),.035,entity.pulling()?Silk.RED:Silk.ICE,245);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(WebProjectile entity) {
        return TEXTURE;
    }
}
