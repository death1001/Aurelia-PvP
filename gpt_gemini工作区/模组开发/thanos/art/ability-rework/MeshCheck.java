package pvp.thanos.client;
public class MeshCheck{
 public static void main(String[] args){int cases=0,peak=0;
  for(int k=0;k<=12;k++)for(boolean far:new boolean[]{false,true})for(double t:new double[]{0,.3,1,2.5,8.99})
   for(double len:new double[]{0,.025,.6,6,14,28,48}){
    int[] n={0};final int kind=k;
    PlayerGemMesh.draw((x,y,z,c,a)->{if(!Double.isFinite(x+y+z+a)||a<=0||a>1||c<0||c>0xffffff)throw new AssertionError();
      if(kind==9&&(z<-.00001||z>len+.00001))throw new AssertionError("beam beyond clip plane: "+z+" / "+len);n[0]++;},
      k,t,10,len,far,124.0);
    if(n[0]%4!=0||n[0]>5000)throw new AssertionError("unbounded mesh");peak=Math.max(peak,n[0]/4);cases++;}
  System.out.println(cases+" mesh cases passed, peak quads/cue="+peak);}
}