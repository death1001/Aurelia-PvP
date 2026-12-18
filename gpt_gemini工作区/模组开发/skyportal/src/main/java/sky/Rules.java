package sky;
/** Deterministic server timing. The charge belongs to a single entrant and pair. */
public final class Rules {
 public static final int CHARGE=20,COOLDOWN=60,PROTECTION=30;
 public static boolean within(double dx,double dy,double dz){
  return dx*dx+dz*dz<=3.24+1e-9&&dy>=-.200000001&&dy<=2;
 }
 public static final class Clock {
  int ticks;
  public int step(boolean inside){return ticks=inside?ticks+1:0;}
 }
}
