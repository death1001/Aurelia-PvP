package pvp.banquet67.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Only transitions are transmitted. Late trackers receive the current action with spawn data. */
public abstract class Performer extends Mob implements GeoEntity {
    public enum Action {
        SUMMON, WELCOME, IDLE, CONDUCT, SERVE, LAUGH, CORE_HURT,
        FINISHER_CHARGE, FINISHER_CAST, COLLAPSE, BLINK;

        final RawAnimation clip;
        Action() {
            String key = name().toLowerCase(java.util.Locale.ROOT);
            clip = switch (key) {
                case "idle" -> RawAnimation.begin().thenLoop(key);
                case "collapse", "finisher_charge" -> RawAnimation.begin().thenPlayAndHold(key);
                default -> RawAnimation.begin().thenPlay(key).thenLoop("idle");
            };
        }
    }

    private static final EntityDataAccessor<Integer> MOTION =
            SynchedEntityData.defineId(Performer.class, EntityDataSerializers.INT);
    private static final Action[] ACTIONS = Action.values();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    protected Performer(EntityType<? extends Mob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOTION, Action.SUMMON.ordinal());
    }

    public void perform(Action action) {
        entityData.set(MOTION, action.ordinal());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "stage", 1,
                state -> state.setAndContinue(ACTIONS[entityData.get(MOTION)].clip)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
