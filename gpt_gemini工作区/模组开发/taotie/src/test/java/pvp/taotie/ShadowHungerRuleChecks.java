package pvp.taotie;

import java.util.ArrayList;
import java.util.List;

/** Run as a plain Java main under JDK 17; no Minecraft client/bootstrap required. */
public final class ShadowHungerRuleChecks {
    private static int checks;
    private static void ok(boolean x,String name) { if (!x) throw new AssertionError(name); checks++; }
    public static void main(String[] args) {
        for (int yaw=-180;yaw<180;yaw+=5) for (int i=0;i<HungerRules.candidates();i++) {
            var off=HungerRules.behind(yaw,1.45,i);
            double a=Math.toRadians(yaw), dot=-Math.sin(a)*off.x()+Math.cos(a)*off.z();
            ok(dot<-.99,"all secondary positions remain behind a rotating target");
            ok(Math.abs(Math.hypot(off.x(),off.z())-1.45)<1e-8,"constant gap");
        }
        ok(HungerRules.behind(0,2,0).z()<-1.99 && HungerRules.behind(180,2,0).z()>1.99,"target reversal");
        ok(!HungerRules.eligibleDuration(-1,false),"permanent excluded");
        ok(!HungerRules.eligibleDuration(19,false) && HungerRules.eligibleDuration(20,false),"minimum useful lifetime");
        ok(!HungerRules.eligibleDuration(100,true),"ambient excluded");
        ok(!HungerRules.eligibleEffect(50,false,128,true,false),"anti-jump root sentinel excluded");
        ok(HungerRules.eligibleEffect(50,false,127,true,false),"normal jump boost eligible");
        ok(!HungerRules.eligibleEffect(60,false,4,false,true),"invulnerability-tier resistance V+ excluded");
        ok(HungerRules.eligibleEffect(60,false,3,false,true),"resistance IV and below eligible");
        ok(!HungerRules.eligibleEffect(60,false,-1,false,false),"negative amplifier excluded");
        ok(HungerRules.eligibleEffect(60,false,8,false,false),"high non-jump non-resistance buff eligible");
        var targets=List.of(0,1,2);
        List<Integer> selected=new ArrayList<>();
        var r=HungerRules.harvest(targets,t->List.of(8,1,0),(t,e)->{selected.add(t);return true;},e->e);
        ok(r.removed()==4 && r.power()==6 && selected.equals(List.of(0,0,1,1)),"two per target, four globally, capped power");
        var denied=HungerRules.harvest(targets,t->List.of(1),(t,e)->false,e->e);
        ok(denied.removed()==0 && denied.power()==0,"cancelled removals do not produce reward");
        var weak=HungerRules.harvest(List.of(0),t->List.of(0,0),(t,e)->true,e->e);
        var strong=HungerRules.harvest(List.of(0),t->List.of(8,1),(t,e)->true,e->e);
        ok(weak.power()==2 && strong.power()==4,"potency matters but does not scale unboundedly");
        var mixed=HungerRules.harvest(List.of(0),t->List.of(3,1,0),(t,e)->e!=3,e->e);
        ok(mixed.removed()==2 && mixed.power()==3,"failed effect does not exhaust per-target budget");
        ok(HungerRules.active(119,120) && !HungerRules.active(120,120) && !HungerRules.active(8,0),"expiry and empty state");
        System.out.println("ShadowHungerRuleChecks: "+checks+" checks passed");
    }
}
