package pvp.flashbang;

import net.minecraftforge.common.ForgeConfigSpec;

public final class FlashbangConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        COMMON = new Common(builder);
        COMMON_SPEC = builder.build();
    }

    public static final class Common {
        public final ForgeConfigSpec.DoubleValue radius;
        public final ForgeConfigSpec.IntValue durationTicks;
        public final ForgeConfigSpec.DoubleValue holdRatio;
        public final ForgeConfigSpec.IntValue landDelayTicks;
        public final ForgeConfigSpec.IntValue maxFuseTicks;
        public final ForgeConfigSpec.IntValue throwCooldownTicks;
        public final ForgeConfigSpec.DoubleValue throwVelocity;
        public final ForgeConfigSpec.BooleanValue affectSelf;
        public final ForgeConfigSpec.BooleanValue affectTeammates;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("flashbang");

            radius = builder
                    .comment("Effective flash radius in blocks (default 32.0).")
                    .defineInRange("radius", 32.0, 4.0, 128.0);

            durationTicks = builder
                    .comment("Full flash effect duration in ticks (20 ticks = 1s; default 80 = 4.0s).")
                    .defineInRange("durationTicks", 80, 10, 400);

            holdRatio = builder
                    .comment("Fraction of duration held at peak opacity before smoothly fading out (default 0.45).")
                    .defineInRange("holdRatio", 0.45, 0.0, 0.9);

            landDelayTicks = builder
                    .comment("Detonation delay in ticks after first touching the ground (default 20 = 1.0s).")
                    .defineInRange("landDelayTicks", 20, 1, 200);

            maxFuseTicks = builder
                    .comment("Failsafe maximum fuse in ticks if the flashbang never lands (default 60 = 3.0s).")
                    .defineInRange("maxFuseTicks", 60, 20, 400);

            throwCooldownTicks = builder
                    .comment("Item throw cooldown in ticks (default 10 = 0.5s).")
                    .defineInRange("throwCooldownTicks", 10, 0, 200);

            throwVelocity = builder
                    .comment("Initial throw velocity multiplier (default 1.35).")
                    .defineInRange("throwVelocity", 1.35, 0.3, 3.0);

            affectSelf = builder
                    .comment("Whether the thrower can flash themselves when looking at the detonation.")
                    .define("affectSelf", true);

            affectTeammates = builder
                    .comment("Whether teammates (same scoreboard/FTB team) are affected when looking at the detonation.")
                    .define("affectTeammates", true);

            builder.pop();
        }
    }

    private FlashbangConfig() {}
}
