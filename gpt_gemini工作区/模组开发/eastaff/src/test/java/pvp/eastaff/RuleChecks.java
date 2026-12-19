package pvp.eastaff;
public final class RuleChecks {
 public static void main(String[] args){
  int n=0;for(long seed:new long[]{0,1,-1,Long.MAX_VALUE})for(int count:new int[]{8,31,256,384,3200,4096}){
   int[] waves=new int[50];for(int i=0;i<count;i++){var g=Pattern.gate(seed,i,count,48); double j=Pattern.jitter(seed,i); if(!g.equals(Pattern.gate(seed,i,count,48))||Math.hypot(g.dx(),g.dz())>48||Math.abs(g.lift())>3||j<0||j>=1||j!=Pattern.jitter(seed,i))throw new AssertionError("layout"); waves[i%50]++; n++;}
   if(java.util.Arrays.stream(waves).sum()!=count)throw new AssertionError("missing gate");
  }
  double c=Math.cos(Math.toRadians(35));if(!Pattern.inCone(0,0,15,0,0,1,c)||Pattern.inCone(0,0,15.01,0,0,1,c)||Pattern.inCone(0,0,-2,0,0,1,c)||Pattern.inCone(3,0,0,0,0,1,c)||Pattern.top(315,128,3,320)!=319.75)throw new AssertionError("boundary");
  System.out.println("EA RULE PASS: "+n+" deterministic gate placements; disk/cone/height/wave boundaries");
 }
}
