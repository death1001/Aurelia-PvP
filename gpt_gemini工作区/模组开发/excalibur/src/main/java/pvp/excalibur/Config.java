package pvp.excalibur;
import net.minecraftforge.common.ForgeConfigSpec;
public final class Config {
    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    static final ForgeConfigSpec.IntValue ZCD=i("wind.cooldown",64,1,12000),XCD=i("avalon.missCooldown",140,2,12000),CCD=i("light.cooldown",720,1,12000);
    static final ForgeConfigSpec.IntValue WINDOW=i("avalon.window",14,1,60), CHARGE=i("light.charge",10,1,60), RANGE=i("light.range",42,6,80), DURATION=i("light.duration",40,1,200);
    static final ForgeConfigSpec.DoubleValue ANGLE=d("wind.angle",100,5,180),ZDMG=d("wind.damage",21,0.1,128),XDMG=d("avalon.damage",12,0.1,128),CDMG=d("light.damage",36,0.1,128),REACH=d("avalon.counterDistance",6,1,12),PUSH=d("avalon.knockback",0.8,0.1,2);
    static int cooldown(int slot){return switch(slot){case 1->ZCD.get();case 2->XCD.get();default->CCD.get();};}
    static ForgeConfigSpec.IntValue i(String n,int v,int min,int max){return B.defineInRange(n,v,min,max);}
    static ForgeConfigSpec.DoubleValue d(String n,double v,double min,double max){return B.defineInRange(n,v,min,max);}
    public static final ForgeConfigSpec SPEC=B.build();
}
