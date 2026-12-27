package pvp.eclipseking.mixin;

import java.util.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.puffish.skillsmod.api.reward.RewardUpdateContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.eclipseking.Rewards;

@Pseudo
@Mixin(targets="net.puffish.skillsmod.reward.builtin.AttributeReward",remap=false)
abstract class RewardHook {
    @Shadow @Final private List<UUID> uuids;
    @Shadow @Final private Attribute attribute;
    @Inject(method="update",at=@At("RETURN"))
    private void eclipseRewards(RewardUpdateContext ctx, CallbackInfo ci) {
        Rewards.updated(ctx.getPlayer(),attribute,uuids);
    }
}
