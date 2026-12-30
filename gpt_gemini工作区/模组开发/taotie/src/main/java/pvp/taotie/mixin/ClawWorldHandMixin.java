package pvp.taotie.mixin;

import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pvp.taotie.InfernoClawItem;

/** Populate only the empty display pass on the opposite arm; never change equipment. */
@Mixin(ItemInHandLayer.class)
abstract class ClawWorldHandMixin {
    @ModifyVariable(method={"renderArmWithItem","m_117184_"}, at=@At("HEAD"), argsOnly=true, ordinal=0, remap=false)
    private ItemStack taotie$pairedArm(ItemStack original, LivingEntity wearer, ItemStack stack, ItemDisplayContext context, HumanoidArm side) {
        return wearer instanceof Player && side != wearer.getMainArm() && original.isEmpty() && wearer.getOffhandItem().isEmpty()
                && wearer.getMainHandItem().getItem() instanceof InfernoClawItem ? wearer.getMainHandItem() : original;
    }
}
