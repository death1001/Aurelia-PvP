package pvp.pvpbattle;

import java.util.*;
public final class HolyBellRulesTest {
    static int n;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);n++;}
    public static void main(String[] args){
        var c=new HolyBellRules.Point(0,0,0);
        check(HolyBellRules.inside(c,new HolyBellRules.Point(25,0,0)),"sphere boundary");
        check(!HolyBellRules.inside(c,new HolyBellRules.Point(25.0001,0,0)),"outside");
        check(HolyBellRules.inside(c,new HolyBellRules.Point(0,25,0)),"vertical boundary");
        check(!HolyBellRules.inside(c,new HolyBellRules.Point(20,20,0)),"sphere not cylinder");
        check(!HolyBellRules.inside(c,new HolyBellRules.Point(Double.NaN,0,0)),"invalid input");
        check(HolyBellRules.classify(true,true,false,false)==HolyBellRules.Action.IGNORE,"outside enemy not pulled");
        check(HolyBellRules.classify(true,true,true,false)==HolyBellRules.Action.CAPTURE,"enemy entered");
        check(HolyBellRules.classify(true,true,true,true)==HolyBellRules.Action.HOLD,"captured inside");
        check(HolyBellRules.classify(true,true,false,true)==HolyBellRules.Action.RETURN,"captured escaped");
        check(HolyBellRules.classify(true,false,false,true)==HolyBellRules.Action.RELEASE,"team changed");
        check(HolyBellRules.classify(false,true,false,true)==HolyBellRules.Action.RELEASE,"dead/spectator");
        check(HolyBellRules.classify(true,false,true,false)==HolyBellRules.Action.IGNORE,"ally free");
        var last=new HolyBellRules.Point(24,0,0);var out=new HolyBellRules.Point(30,0,0);
        check(last.equals(HolyBellRules.safeReturn(c,last,out,p->true)),"return last safe");
        var projected=HolyBellRules.safeReturn(c,null,out,p->true);
        check(projected!=null&&HolyBellRules.inside(c,projected)&&projected.x()>24,"safe inset");
        check(HolyBellRules.safeReturn(c,last,out,p->false)==null,"no unsafe teleport");
        var local=HolyBellRules.safeReturn(c,last,out,p->p.x()==23.5&&p.y()==0&&p.z()==0);
        check(local!=null&&local.x()==23.5,"bounded collision fallback");
        var a=new HolyBellRules.Ledger();UUID token=UUID.randomUUID(),fake=UUID.randomUUID();a.reset(10);
        check(a.remaining(10,token)==0,"no award");
        check(a.grant(10,token),"real award");
        check(!a.grant(10,fake),"once match");
        check(a.remaining(10,token)==3,"three charges");
        check(a.remaining(10,fake)==0,"forged token");
        check(a.remaining(9,token)==0,"old round");
        check(a.spend(9,token)==-1&&a.remaining(10,token)==3,"wrong epoch no charge");
        check(a.spend(10,token)==2&&a.remaining(10,token)==2,"first success");
        check(a.spend(10,token)==1,"duplicate shares actual state");
        check(a.spend(10,token)==0,"last");
        check(a.spend(10,token)==-1,"cannot overspend");
        a.reset(11);check(a.remaining(11,token)==0&&!a.awarded(11),"round clear");
        check(a.grant(11,fake)&&a.remaining(11,fake)==3,"new match");
        System.out.println("HolyBellRulesTest PASS "+n);
    }
}
