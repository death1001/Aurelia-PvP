package pvp.banquet67;

import net.minecraftforge.common.ForgeConfigSpec;

public final class TheatreOptions {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.IntValue DETAIL = B.comment("0 low, 1 medium, 2 high").defineInRange("detail", 2, 0, 2);
    public static final ForgeConfigSpec.DoubleValue SHAKE = B.defineInRange("cameraShake", .45, 0, 1);
    public static final ForgeConfigSpec.BooleanValue FLASH = B.define("comicBurst", true);
    public static final ForgeConfigSpec SPEC = B.build();
}
