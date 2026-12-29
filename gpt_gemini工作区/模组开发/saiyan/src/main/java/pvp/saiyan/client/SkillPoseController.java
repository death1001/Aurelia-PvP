package pvp.saiyan.client;

import java.util.function.DoubleSupplier;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationController;

/** Both the body and accessory renderer sample the very same server schedule,
 * even if tracking begins in the middle of an attack. Let Gecko handle normal locomotion. */
final class SkillPoseController<T extends GeoAnimatable> extends AnimationController<T> {
    private final DoubleSupplier clock;
    SkillPoseController(T subject,String name,int transition,AnimationStateHandler<T> handler,DoubleSupplier clock) {
        super(subject,name,transition,handler);
        this.clock=clock;
    }
    @Override protected double adjustTick(double tick) {
        double stock=super.adjustTick(tick);
        if (animationState != State.RUNNING) return stock;
        double sampled=clock.getAsDouble();
        return sampled<0 ? stock : sampled;
    }
}
