import pvp.bounds.Arena;
public class Verify {
 static final int[][] q={{13666,-3358},{15310,-3358},{15310,-2370},{15062,-2370},{15062,-1698},{14734,-1698},{14734,-1346},{13298,-1346},{13298,-2814},{13578,-2814},{13578,-3190},{13666,-3190}};
 static boolean polygon(int x,int z){
  boolean in=false;
  for(int i=0;i<12;i++){
   int[] a=q[i],b=q[(i+1)%12];
   if(x>=Math.min(a[0],b[0]) && x<=Math.max(a[0],b[0]) && z>=Math.min(a[1],b[1]) && z<=Math.max(a[1],b[1]))return false;
   if((a[1]>z)!=(b[1]>z) && x<a[0])in=!in;
  }
  return in;
 }
 public static void main(String[] args){
  int count=0,loot=0;
  for(int z=-3360;z<=-1344;z++)for(int x=13296;x<=15312;x++){
   boolean a=polygon(x,z);
   if(a!=Arena.inside(x+.8,64,z+.1))throw new AssertionError(x+" "+z);
   if(a)count++;
   if(Arena.inset(x,z,32))loot++;
  }
  for(int[] v:q){
   double last=-1;
   var ts=Arena.nearest(v[0],v[1]);
   if(ts.length!=85) throw new AssertionError();
   for(var t:ts){
    double dist=Math.hypot(t.x()+.5-v[0],t.z()+.5-v[1]);
    if(dist<last || !Arena.inside(t.x(),t.roof(),t.z()) || !Arena.inside(t.x(),t.deck(),t.z()))throw new AssertionError();
    last=dist;
   }
  }
  if(Arena.inside(14200,-64.01,-2500)||Arena.inside(14200,2032,-2500)||!Arena.inside(14200,2031.99,-2500)||!Arena.inside(14200,-64,-2500))throw new AssertionError();
  System.out.println("OK "+count+" inset32 "+loot);
 }
}
