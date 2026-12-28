package pvp.hud.client;

/** Pure arithmetic, independent of Minecraft. All dimensions in actual framebuffer pixels. */
final class PanelGeometry {
 record Rect(int x,int y,int w,int h,float scale){}
 record HealthParts(int red,int absorption,int vacant){}
 static Rect panel(int fw,int fh,double guiScale,int authoredWidth,int authoredHeight){
  if(fw<440||fh<280||guiScale<=0||!Double.isFinite(guiScale))return null;
  float scale=(float)Math.min(guiScale,Math.min(fw*.43f/authoredWidth,fh*.52f/authoredHeight));
  if(scale<.75f)return null;
  int w=Math.round(authoredWidth*scale),h=Math.round(authoredHeight*scale);
  int x=fw-6-w,bottom=fh-6;
  if(x<fw/2f+114*guiScale)bottom-=Math.round(27f*(float)guiScale);
  int y=bottom-h;
  if(y<72||x<0)return null;
  return new Rect(x,y,w,h,scale);
 }
 static HealthParts health(float health,float max,float absorb,int pixels){
  if(pixels<1||!Float.isFinite(health)||!Float.isFinite(max)||!Float.isFinite(absorb)||max<=0)return new HealthParts(0,0,Math.max(0,pixels));
  double a=Math.max(0,absorb),life=Math.max(0,Math.min(health,max)),capacity=max+a;
  int red=(int)Math.round(pixels*life/capacity),gold=(int)Math.round(pixels*a/capacity);
  if(a>0&&gold==0){gold=1;red=Math.min(red,pixels-gold);}
  gold=Math.max(0,Math.min(gold,pixels-red));red=Math.min(red,pixels-gold);
  return new HealthParts(red,gold,pixels-red-gold);
 }
 static int kingHpDisplay(float hp){return (int)Math.ceil(hp);}
 private PanelGeometry(){}
}