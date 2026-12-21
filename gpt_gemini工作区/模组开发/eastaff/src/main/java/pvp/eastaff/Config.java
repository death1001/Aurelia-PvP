package pvp.eastaff;
import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.IntValue ZCD,XCD,CCD,HEIGHT,RADIUS,GATES,WAVES,PERIOD,WARNING;
    static final ForgeConfigSpec.DoubleValue ZDMG,XDMG,CDMG,XRADIUS,HALFANGLE,BLADE;
    static {
        var b=new ForgeConfigSpec.Builder();
        b.push("rift"); ZCD=b.defineInRange("cooldownTicks",56,1,12000); ZDMG=b.defineInRange("magicDamage",14.0,0.1,100.0); HALFANGLE=b.defineInRange("halfAngleDegrees",35.0,1.0,80.0);b.pop();
        b.push("chains");XCD=b.defineInRange("cooldownTicks",240,40,12000); XDMG=b.defineInRange("magicDamagePerPulse",2.0,0.1,16.0); XRADIUS=b.defineInRange("radius",12.0,1.0,32.0);b.pop();
        b.push("gate");CCD=b.defineInRange("cooldownTicks",900,100,12000); HEIGHT=b.defineInRange("heightAboveCaster",48,8,240); RADIUS=b.defineInRange("groundRadius",48,3,48);
        GATES=b.defineInRange("portals",3200,8,4096); WAVES=b.defineInRange("waves",20,1,100); PERIOD=b.defineInRange("waveIntervalTicks",10,2,40); WARNING=b.defineInRange("warningTicks",10,4,20);
        BLADE=b.defineInRange("bladeRadius",1.725,0.25,2.5); CDMG=b.defineInRange("magicDamagePerWave",8.0,0.1,60.0);b.pop();
        SPEC=b.build();
    }
    static int cooldown(int slot){return switch(slot){case 1->ZCD.get();case 2->XCD.get();default->CCD.get();};}
    public static int riftCd(){return SPEC.isLoaded()?ZCD.get():56;}
    public static double riftDmg(){return SPEC.isLoaded()?ZDMG.get():14.0;}
    public static double riftAngle(){return (SPEC.isLoaded()?HALFANGLE.get():35.0)*2.0;}
    public static int chainCd(){return SPEC.isLoaded()?XCD.get():240;}
    public static double chainDmg(){return SPEC.isLoaded()?XDMG.get():2.0;}
    public static double chainRadius(){return SPEC.isLoaded()?XRADIUS.get():12.0;}
    public static int gateCd(){return SPEC.isLoaded()?CCD.get():900;}
    public static int gateHeight(){return SPEC.isLoaded()?HEIGHT.get():48;}
    public static int gateRadius(){return SPEC.isLoaded()?RADIUS.get():48;}
    public static int gatePortals(){return SPEC.isLoaded()?GATES.get():3200;}
    public static int gateWaves(){return SPEC.isLoaded()?WAVES.get():20;}
    public static int gatePeriod(){return SPEC.isLoaded()?PERIOD.get():10;}
    public static int gateWarning(){return SPEC.isLoaded()?WARNING.get():10;}
    public static double gateDmg(){return SPEC.isLoaded()?CDMG.get():8.0;}
    private Config(){}
}
