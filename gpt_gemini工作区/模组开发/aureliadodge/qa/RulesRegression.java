package pvp.dodge;
public final class RulesRegression{
 public static void main(String[] args){int n=0;
 for(int f=-1;f<=1;f++)for(int l=-1;l<=1;l++)for(int yaw=-180;yaw<=180;yaw+=15){var v=Rules.dir(yaw,f,l);ok(Math.abs(Math.hypot(v[0],v[1])-1)<1e-8);n++;}
 for(int t=-1;t<=9;t++){ok(Rules.active(t,0)==(t>=0&&t<6));ok(Rules.ready(t,0)==(t>=8));n+=2;}
 for(float nativeCost=0;nativeCost<=20;nativeCost+=.25f){float cost=Rules.cost(nativeCost);ok(cost>=4&&cost>=nativeCost);ok(!Rules.canSpend(cost-.01f,cost));ok(Rules.canSpend(cost,cost));n+=3;}
 ok(!Rules.canSpend(Float.NaN,4));ok(!Rules.canSpend(15,Rules.cost(Float.NaN)));ok(!Rules.canSpend(15,0));n+=3;System.out.println("Rules PASS "+n);
 }
 static void ok(boolean b){if(!b)throw new AssertionError();}
}