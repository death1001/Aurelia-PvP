package pvp.banquet67.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

final class DishRenderer<T extends ThrowableItemProjectile> extends EntityRenderer<T> {
    private final ItemRenderer items;
    private final float scale;
    private final float spin;

    DishRenderer(EntityRendererProvider.Context context, float scale, float spin) {
        super(context);
        items = context.getItemRenderer();
        this.scale = scale;
        this.spin = spin;
    }

    @Override
    public void render(T shot, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, shot.getBbHeight() * .5, 0);
        pose.scale(scale, scale, scale);
        float age = shot.tickCount + partial;
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw + 35));
        pose.mulPose(Axis.ZP.rotationDegrees(age * spin));
        pose.mulPose(Axis.XP.rotationDegrees(age * spin * .46F));
        items.renderStatic(shot.getItem(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, shot.level(), shot.getId());
        pose.popPose();
        super.render(shot, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
