package pvp.lumenstaff;
import net.minecraftforge.common.ForgeConfigSpec;

/** Distances in blocks, times in game ticks (20/sec), damage in health points. */
public final class Tuning {
    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.DoubleValue BEAM_RANGE=B.defineInRange("beam.range",64d,8,128);
    public static final ForgeConfigSpec.DoubleValue BEAM_DMG=B.defineInRange("beam.damage",2.75d,0.1,30);
    public static final ForgeConfigSpec.IntValue BEAM_PERIOD=B.defineInRange("beam.pulseTicks",10,5,40);
    public static final ForgeConfigSpec.IntValue ORB_CD=B.defineInRange("orbs.cooldownTicks",140,0,2400);
    public static final ForgeConfigSpec.IntValue SEAL_CD=B.defineInRange("seal.cooldownTicks",120,0,2400);
    public static final ForgeConfigSpec.IntValue DRAGON_CD=B.defineInRange("dragon.cooldownTicks",320,0,2400);
    public static final ForgeConfigSpec.DoubleValue ORB_DMG=B.defineInRange("orbs.damage",2.5d,0.1,30);
    public static final ForgeConfigSpec.DoubleValue ORB_RADIUS=B.defineInRange("orbs.blastRadius",2.5d,0.5,8);
    public static final ForgeConfigSpec.DoubleValue SEAL_DMG=B.defineInRange("seal.damage",7d,0.1,50);
    public static final ForgeConfigSpec.DoubleValue SEAL_RADIUS=B.defineInRange("seal.radius",3.5d,1,12);
    public static final ForgeConfigSpec.DoubleValue DRAGON_DMG=B.defineInRange("dragon.contactDamage",4d,0.1,40);
    public static final ForgeConfigSpec.IntValue DRAGON_PERIOD=B.defineInRange("dragon.targetInterval",18,10,80);
    public static final ForgeConfigSpec SPEC=B.build();
    public static int skillCooldown(int k) {
        return switch(k){case 1->ORB_CD.get();case 2->SEAL_CD.get();case 3->DRAGON_CD.get();default->0;};
    }
    private Tuning(){}
}
