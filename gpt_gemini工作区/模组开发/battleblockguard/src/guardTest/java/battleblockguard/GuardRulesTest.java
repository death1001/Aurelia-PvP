package battleblockguard;
public final class GuardRulesTest {
 static int n;static void c(boolean b){if(!b)throw new AssertionError("assert "+n);n++;}
 static void f(float actual,float want){c(Math.abs(actual-want)<.0001f);}
 public static void main(String[] args){
    f(GuardRules.reduction(0),.7f);f(GuardRules.reduction(1),.675f);f(GuardRules.reduction(12),.4f);f(GuardRules.reduction(24),.1f);f(GuardRules.reduction(100),.1f);f(GuardRules.reduction(-5),.7f);
    c(GuardRules.frontal(0,1,0,4));c(!GuardRules.frontal(0,1,0,-4));c(!GuardRules.frontal(0,1,4,0));c(!GuardRules.frontal(0,1,0,0));c(GuardRules.frontal(0,1,4,.1));c(!GuardRules.frontal(0,0,2,3));c(!GuardRules.frontal(Double.NaN,1,2,3));
    var a=new GuardRules.Clock();a.hold(100,true);c(a.active());f(a.reductionAt(100),.7f);
    a.hold(104,true);a.hold(108,true);a.hold(112,true);a.hold(116,true);a.hold(120,true);a.hold(124,true);f(a.reductionAt(124),.1f);
    c(a.canReduce(124,2));c(!a.canReduce(124,1.99f));c(!a.canReduce(124,Float.NaN));a.pay(124);c(a.canReduce(124,0));c(a.canReduce(133,0));c(!a.canReduce(134,0));c(a.canReduce(134,2));
    a.release(125);c(!a.active());a.hold(126,true);f(a.reductionAt(126),.1f);a.release(127);a.hold(136,true);f(a.reductionAt(136),.1f);
    a.release(137);a.hold(147,true);f(a.reductionAt(147),.7f);c(a.lastPaid()==124);
    a.tick(161,true);c(a.active());a.tick(162,true);c(!a.active()&&a.blocked());a.hold(163,true);c(!a.active());a.release(164);c(!a.blocked());a.hold(174,true);f(a.reductionAt(174),.7f);
    a.cancel();c(!a.active()&&a.down());a.hold(175,true);c(!a.active());a.release(176);a.hold(185,true);f(a.reductionAt(185),.425f);
    var b=new GuardRules.Clock();b.hold(20,false);c(!b.active()&&b.blocked());b.hold(21,true);c(!b.active());b.release(22);b.hold(32,true);f(b.reductionAt(32),.7f);
    b.pay(32);b.release(33);b.hold(34,true);c(b.paid(34));c(!b.paid(42));b.hold(35,false);c(!b.active()&&b.blocked());
    for(int i=0;i<=24;i++)f(GuardRules.reduction(i),.7f-.025f*i);
    System.out.println("PASS "+n+" guard rules assertions");
 }
}
