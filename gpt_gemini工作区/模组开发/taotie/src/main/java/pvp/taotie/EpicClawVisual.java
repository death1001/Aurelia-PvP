package pvp.taotie;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.item.RenderItemBase;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Client-only optional integration: reuse Epic Fight's *two distinct* native tool joints.
 * Both renders borrow one synced stack. Never set offhand or grant another weapon. */
public final class EpicClawVisual extends RenderItemBase {
    private EpicClawVisual(JsonElement data) { super(data); }
    public static void register(IEventBus bus) { bus.addListener(EpicClawVisual::registerRenderers); }
    private static void registerRenderers(PatchedRenderersEvent.RegisterItemRenderer event) {
        event.addItemRenderer(new ResourceLocation("taotie","paired_claw"), EpicClawVisual::new);
    }
    @Override public void renderItemInHand(ItemStack stack, LivingEntityPatch<?> patch, InteractionHand hand, OpenMatrix4f[] poses,
                                           MultiBufferSource buffers, PoseStack pose, int light, float partial) {
        super.renderItemInHand(stack, patch, hand, poses, buffers, pose, light, partial);
        if (hand == InteractionHand.MAIN_HAND && patch.getOriginal() instanceof Player p && p.getOffhandItem().isEmpty())
            super.renderItemInHand(stack, patch, InteractionHand.OFF_HAND, poses, buffers, pose, light, partial);
    }
}
