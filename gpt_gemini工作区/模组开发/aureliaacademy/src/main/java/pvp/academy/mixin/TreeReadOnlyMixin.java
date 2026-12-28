package pvp.academy.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.academy.Academy;

/** Restrict the two actual Pufferfish Skills 0.19.2 client-originating mutation handlers,
 * not admin/quest APIs or read/open/sync. Rendering a read-only panel alone would not be a server guard. */
@Pseudo
@Mixin(targets="net.puffish.skillsmod.SkillsMod",remap=false)
abstract class TreeReadOnlyMixin {
 @Inject(method="onSkillClickPacket",at=@At("HEAD"),cancellable=true,remap=false)
 private void whitecourtPreviewSkills(ServerPlayer p,@Coerce Object input,CallbackInfo ci){if(Academy.active(p))ci.cancel();}
 @Inject(method="onBuyPointPacket",at=@At("HEAD"),cancellable=true,remap=false)
 private void whitecourtPreviewPoints(ServerPlayer p,@Coerce Object input,CallbackInfo ci){if(Academy.active(p))ci.cancel();}
}