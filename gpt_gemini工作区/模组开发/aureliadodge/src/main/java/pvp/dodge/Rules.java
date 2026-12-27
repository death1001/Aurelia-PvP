package pvp.dodge;
public final class Rules {
 public static final int WINDOW=6, PERIOD=100;
 /** Deadline of the LAST outstanding refill; absolute overworld ticks, serialized in player NBT. */
 public static int charges(long now,long full){long debt=Math.max(0,full-now);return debt==0?2:debt<=PERIOD?1:0;}
 public static long spend(long now,long full){return Math.max(now,full)+PERIOD;}
 public static boolean valid(int f,int l){return f>=-1&&f<=1&&l>=-1&&l<=1;}
 public static double[] dir(float yaw,int f,int l){if(!valid(f,l)||!Float.isFinite(yaw))throw new IllegalArgumentException();if(f==0&&l==0)f=-1;double n=Math.hypot(f,l),r=Math.toRadians(yaw);return new double[]{(Math.cos(r)*l-Math.sin(r)*f)/n,(Math.sin(r)*l+Math.cos(r)*f)/n};}
 public static boolean active(long now,long start){return now>=start&&now-start<WINDOW;}
 private Rules(){}
}