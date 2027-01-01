package pvp.spiderman.ability;

/** Standalone numerical/input checks. Run with plain Java 17; no MC launcher. */
public final class SpiderTravelChecks {
    static int n;
    static void ok(boolean x,String msg){n++;if(!x)throw new AssertionError(msg);}
    static void near(double x,double y,String msg){ok(Math.abs(x-y)<1e-6,msg+": "+x+" != "+y);}
    public static void main(String... args){
        var zero=SpiderTravel.wish(0,0,0);
        int allowed=0;
        for(int b=0;b<256;b++){
            if(!SpiderTravel.validWire(b))continue;
            allowed++;int a=SpiderTravel.action(b),f=SpiderTravel.forward(b),l=SpiderTravel.left(b);
            ok(SpiderTravel.valid(a,f,l)&&SpiderTravel.pack(a,f,l)==b,"wire round trip "+b);
        }
        ok(allowed==27,"only valid a/f/l combinations accepted");
        ok(!SpiderTravel.valid(0,Integer.MIN_VALUE,0),"invalid axis");
        var forward=SpiderTravel.wish(0,1,0);near(forward.z(),1,"W south");
        near(SpiderTravel.wish(0,-1,0).z(),-1,"S north");
        near(SpiderTravel.wish(0,0,1).x(),1,"A east");
        near(SpiderTravel.wish(0,0,-1).x(),-1,"D west");
        near(SpiderTravel.wish(90,1,0).x(),-1,"camera yaw 90");
        for(float yaw:new float[]{0,43,90,180,270,-350}){
            for(int f=-1;f<=1;f++)for(int l=-1;l<=1;l++){
                var a=SpiderTravel.wish(yaw,f,l);
                for(boolean ground:new boolean[]{true,false}){
                    var v=SpiderTravel.launch(ground,a,null,1,0);
                    double h=Math.hypot(v.x(),v.z());
                    if(f==0&&l==0){near(h,0,"rest jump");ok(v.y()<.7,"rest apex limited");}
                    else{near(Math.hypot(a.x(),a.z()),1,"diagonal normalized");
                        ok(h>=.82&&h<=1.071 && (v.x()*a.x()+v.z()*a.z())>.82,"directional capped");
                        ok(v.y()>0&&h>v.y(),"not a vertical elevator");}
                }
            }
        }
        var plusX=SpiderTravel.NORMALS[0];var intoWest=new SpiderTravel.Axis(-1,0);
        ok(SpiderTravel.wall(1,intoWest,true)==plusX,"press toward real wall");
        ok(SpiderTravel.wall(1,plusX,true)==null,"away releases");
        ok(SpiderTravel.wall(1,zero,true)==null,"idle releases");
        ok(SpiderTravel.wall(0,intoWest,false)==null,"empty air never wall-kicks");
        ok(SpiderTravel.wall(3,plusX,true)==SpiderTravel.NORMALS[1],"correct face in tight corridor");
        for(var normal:SpiderTravel.NORMALS){
            var kick=SpiderTravel.launch(false,forward,normal,999,999);
            near(kick.x()*normal.x()+kick.z()*normal.z(),.88,"always kick outward");
            ok(Math.hypot(kick.x(),kick.z())<1.03 && kick.y()>0,"wall recoil bounded");
        }
        near(SpiderTravel.launch(false,forward,null,0,800).z(),1.07,"horizontal momentum capped");
        ok(Double.isFinite(SpiderTravel.launch(false,forward,null,Double.NaN,0).z()),"no nonfinite speed");
        System.out.println("SpiderTravelChecks: "+n+" passed");
    }
}
