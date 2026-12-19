package pvp.excalibur;
public class RuleChecks {
    static int n;
    static void ck(boolean b){n++;if(!b)throw new AssertionError("rule "+n);}
    public static void main(String[] args){
        for(double d:new double[]{0,.5,8,14.99,15,15.01,16})for(int i=-180;i<=180;i++){
            double a=Math.toRadians(i);ck(Shape.fan(d*Math.sin(a),0,d*Math.cos(a),0,1,100)==(d==0||Math.abs(i)<=50&&d<=15));
        }
        ck(!Shape.fan(0,3,2,0,1,100));ck(Shape.wave(6,5.99*5.99,0,8));ck(!Shape.wave(6,6.01*6.01,0,8));ck(Shape.wave(16,36,8,16));ck(!Shape.wave(-1,0,0,8));ck(!Shape.wave(43,0,40,42));
        System.out.println(n+" geometry checks passed");
    }
}
