package pvp.malga;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.*;

final class Tuning {
    static final Builder B=new Builder();
    static DoubleValue num(String k,double d,double min,double max){return B.defineInRange(k,d,min,max);}
    static IntValue ticks(String k,int d){return B.defineInRange(k,d,1,72000);}
    static final DoubleValue HP=num("health",300,1,1024), BONUS=num("perAdditionalPlayer",180,0,1024),
        CAP=num("healthCap",1024,1,1024), ARMOR=num("armor",12,0,30), TOUGH=num("toughness",4,0,20),
        SPEED=num("speed",.28,.05,.6), RESIST=num("knockbackResistance",.95,0,1),
        ARENA=num("battleRadius",40,10,96), NOTICE=num("lookRadius",16,1,48), PATROL=num("patrolRadius",7,0,16),
        HEIGHT=num("verticalLimit",4,1,12), DIST=num("proximityWeight",.52,0,10), DPS=num("damageWeight",1,0,20),
        SWAP=num("targetFatigue",12,0,100), ANGLE=num("sweepHalfDegrees",68,10,135),
        TWO=num("reverseDamage",4,0,1000), THREE=num("finisherDamage",6,0,1000),
        END=num("finisherRange",9,1,24), NARROW=num("finisherHalfDegrees",28,5,90),
        PUSH=num("finisherPush",1.1,0,3), LINK=num("comboChance",.85,0,1),
        PULL=num("pullBlocks",6,0,6), LINE=num("chainHalfWidth",.85,.2,3),
        CRACK=num("fissureLength",15,2,30), WIDTH=num("fissureWidth",1.5,.4,5),
        SPREAD=num("fissureAngle",30,10,65), BURN=num("fissureDamage",2,0,1000),
        IMPACT=num("impactDistance",5,1,10), NEAR=num("minimumCharge",10,2,24),
        UPPER=num("uppercutRadius",4,1,9), LAUNCH=num("uppercutLift",.9,0,2),
        WEAK=num("vulnerableMultiplier",1.25,1,3), BLAST_PUSH=num("blastPush",.9,0,3),
        CROWDED=num("crowdWeightMultiplier",3,0,10);
    static final IntValue LEAVE=ticks("disengageTicks",200), GAP=ticks("restTicks",14),
        CHANGE=ticks("targetReviewTicks",20), WINDOW=ticks("vulnerableTicks",16),
        LIFE=ticks("fissureTicks",80), PERIOD=ticks("fissurePeriod",20);
    record Skill(DoubleValue damage,DoubleValue range,IntValue cooldown,DoubleValue weight){}
    static Skill skill(String name,double dmg,double r,int cd,double w){
        B.push(name);
        Skill v=new Skill(num("damage",dmg,0,1000),num("range",r,1,96),ticks("cooldownTicks",cd),num("weight",w,0,1000));
        B.pop();return v;
    }
    static final Skill[] ARTS={skill("sweep",4,7,60,10),skill("chain",3,18,240,5),
        skill("hammer",7,3.5,280,5),skill("execution",6,25,240,6),skill("furnace",5,7,320,7),skill("pillars",5,40,800,3),skill("star",14,40,1500,3)};
    static final DoubleValue COVER=num("coveredMultiplier",.35,0,1), POST=num("pillarHalfWidth",1.6,.25,4),
        RADIUS=num("rockRadius",37,10,40), SKY=num("gateHeight",90,24,130);
    static final IntValue FALL=B.defineInRange("impactTick",72,60,120);
    static final ConfigValue<String> STONE=B.define("pillarBlocks","minecraft:polished_deepslate,minecraft:deepslate_bricks,minecraft:stone_bricks,minecraft:deepslate_tiles,minecraft:blackstone");
    static final DoubleValue THRESHOLD=num("overloadFraction",.4,.05,.95),
        TEMPO=num("phaseTwoIntervalFactor",.85,.4,1), LONGER=num("phaseTwoFissureFactor",1.25,1,3);
    static final ConfigValue<String> MAP=B.define("arenaLayout","");
    static final ForgeConfigSpec SPEC=B.build();
}
