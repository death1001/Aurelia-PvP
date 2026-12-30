package pvp.taotie.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pvp.taotie.InfernoClawItem;

@Mixin(ItemInHandRenderer.class)
abstract class ClawFirstHandMixin {
    @ModifyVariable(method={"renderArmWithItem","m_109371_"}, at=@At("HEAD"), argsOnly=true, ordinal=0, remap=false)
    private ItemStack taotie$pairedFirstArm(ItemStack original, AbstractClientPlayer wearer, float partialTick, float pitch, InteractionHand hand) {
        return hand == InteractionHand.OFF_HAND && original.isEmpty() && wearer.getOffhandItem().isEmpty()
                && wearer.getMainHandItem().getItem() instanceof InfernoClawItem ? wearer.getMainHandItem() : original;
    }
}
