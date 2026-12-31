package pvp.dodge;
public final class Rules {
 public static final int PROTECTED_INPUT_TICKS=3, WINDOW=6, MIN_INTERVAL=8, DASH_TICKS=5, COYOTE_TICKS=2, BUFFER_TICKS=4;
 public static final double GROUND_DIST=4.0, AIR_DIST=2.4, CARRY_FRAC=0.06;
 private static final double[] WEIGHTS={0.32,0.25,0.18,0.12,0.07};
 public static final float BASE_COST=4.0f;
 public static float cost(float nativeCost){return Float.isFinite(nativeCost)?Math.max(BASE_COST,nativeCost):Float.POSITIVE_INFINITY;}
 public static boolean canSpend(float value,float cost){return Float.isFinite(value)&&Float.isFinite(cost)&&cost>=BASE_COST&&value>=cost;}
 public static boolean ready(long now,long last){return now>=last&&now-last>=MIN_INTERVAL;}
 public static boolean valid(int f,int l){return f>=-1&&f<=1&&l>=-1&&l<=1;}
 public static double[] dir(float yaw,int f,int l){if(!valid(f,l)||!Float.isFinite(yaw))throw new IllegalArgumentException();if(f==0&&l==0)f=-1;double n=Math.hypot(f,l),r=Math.toRadians(yaw);return new double[]{(Math.cos(r)*l-Math.sin(r)*f)/n,(Math.sin(r)*l+Math.cos(r)*f)/n};}
 public static boolean active(long now,long start){return now>=start&&now-start<WINDOW;}
 public static double weight(int step){return step>=0&&step<WEIGHTS.length?WEIGHTS[step]:0;}
 public static boolean grounded(boolean onGround,long now,long lastGround,double vy){return onGround||(now-lastGround<=COYOTE_TICKS&&vy<=0.05);}
 public static double distance(boolean air){return air?AIR_DIST:GROUND_DIST;}
 private Rules(){}
}