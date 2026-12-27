package pvp.eclipseking;
import net.minecraftforge.common.ForgeConfigSpec;
/** Independent client layout adjustments; never synchronized and never influence combat. */
public final class HudLayout{
 public static final ForgeConfigSpec SPEC;
 public static final ForgeConfigSpec.IntValue X,Y;
 public static final ForgeConfigSpec.DoubleValue SCALE,IMPULSE;
 public static float automatic(int width,int height){
  // Default PvP squad (122 * .85 at x=6), sidebar (102 * .85 + 6) and map corners.
  int free=width-113-96;return Math.min(Math.min(1f,Math.max(.47f,free/204f)),(height-76)/86f);
 }
 public static int center(int width,float scale){
  int half=Math.round(102*scale);return Math.max(half+2,Math.min(width-half-2,
      Math.max(113+half,Math.min(width-96-half,width/2))));
 }
 static{var b=new ForgeConfigSpec.Builder();b.push("crownHud");
 X=b.comment("Horizontal nudge, logical GUI pixels").defineInRange("offsetX",0,-200,200);
 Y=b.comment("Header vertical nudge").defineInRange("headerOffsetY",0,-120,180);

 SCALE=b.comment("Relative to resolution-aware default").defineInRange("scale",1d,.75d,1.25d);b.pop();b.push("royalVisuals");IMPULSE=b.comment("Local camera roll multiplier; zero disables all skill shake. Does not change targeting.").defineInRange("impactShake",0.75d,0d,1d);b.pop();SPEC=b.build();}
}