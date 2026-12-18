import sky.Rules;
class Check {
 public static void main(String[] args){
  var a=new Rules.Clock();var b=new Rules.Clock();
  assert Rules.within(0,-.2,1.8)&&Rules.within(1.8,2,0);
  assert !Rules.within(1.81,1,0)&&!Rules.within(0,2.001,0)&&!Rules.within(1.3,0,1.3);
  for(int i=1;i<20;i++){assert a.step(true)==i;if(i>=11)b.step(true);}
  assert a.step(false)==0 && b.step(true)==10;
  for(int i=0;i<10;i++)b.step(true);
  assert b.step(false)==0;
  for(int i=1;i<20;i++)assert a.step(true)<Rules.CHARGE;
  assert a.step(true)==Rules.CHARGE;
  assert Rules.COOLDOWN==60&&Rules.PROTECTION==30;
  System.out.println("Portal timing and geometry OK");
 }
}
