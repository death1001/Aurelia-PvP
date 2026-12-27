package pvp.eclipseking.mixin;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pvp.eclipseking.client.RoyalSky;
/** Only replace the vanilla low-altitude cube clouds while the procedural sky owns the sky.
 * Never changes the graphics option, weather, fog settings, or another player's client. */
@Mixin(value=LevelRenderer.class,remap=false)
abstract class RoyalCloudCurtain {
 @Inject(method={"renderClouds","m_253054_"},at=@At("HEAD"),cancellable=true,require=0)
 private void regalia$localClouds(CallbackInfo ci){if(RoyalSky.replacesVanillaClouds())ci.cancel();}
}