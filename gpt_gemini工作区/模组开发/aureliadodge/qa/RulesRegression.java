package pvp.dodge;
public final class RulesRegression {
 public static void main(String[] a){int checks=0;
 for(int f=-1;f<=1;f++)for(int l=-1;l<=1;l++)for(int yaw=-180;yaw<=180;yaw+=15){double[] v=Rules.dir(yaw,f,l);if(Math.abs(Math.hypot(v[0],v[1])-1)>1e-8)throw new AssertionError();checks++;}
 for(int t=0;t<=201;t++){if(Rules.charges(t,200)!=(t<100?0:t<200?1:2))throw new AssertionError();checks++;}
 for(int t=-1;t<=7;t++){if(Rules.active(t,0)!=(t>=0&&t<6))throw new AssertionError();checks++;}
 long first=Rules.spend(10,0);long second=Rules.spend(35,first);if(first!=110||second!=210||Rules.charges(109,second)!=0||Rules.charges(110,second)!=1||Rules.charges(210,second)!=2)throw new AssertionError();checks+=5;
 for(int i=-128;i<128;i++){if(Rules.valid(i,0)!=(i>=-1&&i<=1))throw new AssertionError();checks++;}
 var back=Rules.dir(0,0,0);if(Math.abs(back[0])>1e-8||back[1]!=-1)throw new AssertionError();checks++;System.out.println("Pure rules passed "+checks+" checks");}
}