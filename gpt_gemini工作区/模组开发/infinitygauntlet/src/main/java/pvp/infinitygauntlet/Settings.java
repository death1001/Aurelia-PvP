package pvp.infinitygauntlet;

import java.util.EnumMap;
import net.minecraftforge.common.ForgeConfigSpec;

final class Settings {
    static final ForgeConfigSpec SPEC;
    static final EnumMap<Stone,ForgeConfigSpec.IntValue> COOLDOWNS=new EnumMap<>(Stone.class);
    static final ForgeConfigSpec.IntValue GATE_TICKS,RANGE_GATE,TIME_TICKS,POWER_DELAY,POWER_RANGE,REALITY_TICKS,SOUL_TICKS,MIND_TICKS,TARGET_RANGE;
    static final ForgeConfigSpec.DoubleValue POWER_DAMAGE,POWER_PUSH,LOOT_COMMON,LOOT_RARE,LOOT_EPIC;
    static final ForgeConfigSpec.BooleanValue ENABLE_SNAP,ALLOW_NON_PVP_SNAP;
    static {
        var b=new ForgeConfigSpec.Builder();
        ENABLE_SNAP=b.comment("Disable the snap on this server without disabling individual stones.").define("enableSnap",true);
        ALLOW_NON_PVP_SNAP=b.comment("Explicit opt-in: permit the snap even when the server owner disabled PvP.").define("allowSnapOnPvpDisabledServer",false);
        b.push("cooldowns");
        for(Stone s:Stone.values())COOLDOWNS.put(s,b.defineInRange(s.id(),s.defaultCooldown,1,72000));
        b.pop().push("powers");
        RANGE_GATE=b.defineInRange("gateRangeBlocks",24,5,64); GATE_TICKS=b.defineInRange("gateDurationTicks",100,10,400);
        TIME_TICKS=b.defineInRange("recallWindowTicks",60,10,200);
        POWER_DELAY=b.defineInRange("shockwaveTellTicks",10,1,60); POWER_RANGE=b.defineInRange("shockwaveRangeBlocks",7,2,16);
        POWER_DAMAGE=b.defineInRange("shockwaveDamageHP",6.0,0.5,24.0); POWER_PUSH=b.defineInRange("shockwaveKnockback",1.15,0.1,3.0);
        REALITY_TICKS=b.defineInRange("coverDurationTicks",100,10,400); SOUL_TICKS=b.defineInRange("soulWardTicks",100,10,400);
        MIND_TICKS=b.defineInRange("mindTraceTicks",100,10,400); TARGET_RANGE=b.defineInRange("sightTargetRangeBlocks",24,3,48);
        b.pop().push("vanillaChestBonus");
        LOOT_COMMON=b.defineInRange("dungeonAndMineshaftChance",0.045,0.0,1.0);
        LOOT_RARE=b.defineInRange("strongholdAndBastionChance",0.10,0.0,1.0);
        LOOT_EPIC=b.defineInRange("endCityChance",0.18,0.0,1.0);
        b.pop(); SPEC=b.build();
    }
    private Settings(){}
}
