package pvp.hud.client;
public final class PanelGeometryCheck {
 static int checks;static void check(boolean ok){checks++;if(!ok)throw new AssertionError("failed "+checks);}
 public static void main(String[] args){
  for(int[] wh:new int[][]{{1920,1080},{2560,1440},{1600,1000}}){
   var baseline=PanelGeometry.panel(wh[0],wh[1],2,168,89);check(baseline!=null&&baseline.w()==336&&baseline.h()==178);
   for(int g=2;g<=4;g++){var r=PanelGeometry.panel(wh[0],wh[1],g,168,89);check(r!=null&&r.w()==168*g&&r.h()==89*g);
     check(r.x()+r.w()==wh[0]-6&&r.y()+r.h()<=wh[1]-6);
     if(r.x()<wh[0]/2f+114*g)check(r.y()+r.h()<=wh[1]-6-27*g);}
  }
  for(int g=2;g<=4;g++){var r=PanelGeometry.panel(1200,720,g,168,89);check(r!=null&&r.w()<=Math.round(1200*.43f)&&r.h()<=Math.round(720*.52f));check(r.x()>1200/2+40);if(g<4)check(r.w()==168*g);} check(PanelGeometry.panel(700,400,1,168,89).w()<336);
  check(PanelGeometry.panel(300,180,1,168,89)==null);
  for(int hp=0;hp<=40;hp++)for(int a=0;a<=120;a++){
   var p=PanelGeometry.health(hp,40,a,143);
   check(p.red()>=0&&p.absorption()>=0&&p.vacant()>=0&&p.red()+p.absorption()+p.vacant()==143);
   if(a>0)check(p.absorption()>0);else check(p.absorption()==0);
   if(hp==40)check(p.vacant()<=1);
  }
  var a=PanelGeometry.health(15,40,55,143);check(a.absorption()>a.red());check(a.absorption()>71);
  var b=PanelGeometry.health(15,40,47,143);check(b.absorption()<a.absorption());
  var c=PanelGeometry.health(15,40,0,143);check(c.absorption()==0&&c.red()==54);
  check(PanelGeometry.kingHpDisplay(700*.6f)==421);check(PanelGeometry.kingHpDisplay(420)==420);check(PanelGeometry.kingHpDisplay(Math.nextDown(420f))==420);System.out.println("PANEL_GEOMETRY_PASS checks="+checks);
 }
}