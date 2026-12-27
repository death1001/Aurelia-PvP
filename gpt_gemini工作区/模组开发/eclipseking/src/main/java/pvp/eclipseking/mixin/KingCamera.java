package pvp.eclipseking.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import pvp.eclipseking.KingSync;

@Mixin(value=Camera.class,remap=false)
abstract class KingCamera {
    // Enlarge only the requested orbit, before vanilla performs its wall raycasts.
    @ModifyConstant(method={"setup","m_90575_"},constant=@Constant(doubleValue=4.0))
    private double eclipseOrbit(double normal, BlockGetter world,Entity viewer,boolean third,boolean front,float dt) {
        return third && KingSync.clientActive(viewer.getUUID()) ? 5.35 : normal;
    }
}
