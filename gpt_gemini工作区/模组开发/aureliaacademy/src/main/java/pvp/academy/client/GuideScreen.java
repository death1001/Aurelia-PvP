package pvp.academy.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import pvp.academy.AcademyNet.View;
import pvp.academy.Coursebook;
import static pvp.academy.client.AcademyGuide.*;

public final class GuideScreen extends Screen {
 private int x,y,w,h,selection;private boolean selectedByHand;private String confirm="";
 private long signature;
 public GuideScreen(){super(Component.literal("白石学院 · 行路手册"));}
 @Override public boolean isPauseScreen(){return false;}
 private View v(){return AcademyClient.view();}
 private boolean in(){return minecraft!=null&&AcademyGuide.inside(minecraft,v());}
 private long sig(){var v=v();return v.nonce()^(long)v.completeMask()<<3^(long)v.skipMask()<<13;}
 private void send(String command){
   if(minecraft==null||minecraft.player==null)return;
   minecraft.setScreen(null);minecraft.player.connection.sendCommand("academy "+command);
 }
 private Button button(String s,int bx,int by,int bw,boolean on,Runnable callback){
   var btn=addRenderableWidget(Button.builder(Component.literal(s),b->callback.run()).bounds(bx,by,bw,18).build());
   btn.active=on;return btn;
 }
 private String cmd="",description="";
 private void ask(String c,String message){confirm=message;cmd=c;rebuildWidgets();}
 private void choose(int id){selection=id;selectedByHand=true;confirm="";rebuildWidgets();}
 @Override public void tick(){if(signature!=sig()){confirm="";selectedByHand=false;rebuildWidgets();}}
 @Override protected void init(){
  w=Math.min(328,width-12);h=Math.min(214,height-8);x=(width-w)/2;y=(height-h)/2;signature=sig();
  View v=v();int current=Coursebook.index(v.hall()),next=GuideText.next(v,AcademyGuide.last);
  if(!selectedByHand)selection=current>=0?current:next>=0?next:0;
  selection=Math.max(0,Math.min(selection,5));
  int m=10,gap=3,cw=(w-2*m-2*gap)/3,base=y+32;
  for(int i=0;i<6;i++){final int j=i;String st=!in()?"":GuideText.done(v,i)?"✓ ":GuideText.skipped(v,i)?"↷ ":"";
   button(st+(i+1)+" "+Coursebook.HALLS.get(i).title(),x+m+(i%3)*(cw+gap),base+(i/3)*20,cw,confirm.isEmpty(),()->choose(j));
  }
  int bottom=y+h-22,total=w-2*m;String action;
  if(!confirm.isEmpty()){
   button("确认",x+m,bottom,(total-3)/2,true,()->send(cmd));button("取消",x+m+(total+3)/2,bottom,(total-3)/2,true,()->{confirm="";rebuildWidgets();});return;
  }
  if(!in())action="自愿入院";
  else if(current==selection)action="重试本厅";
  else if(current<0&&selection==next)action="前往下一厅";
  else action="前往此厅";
  button(action,x+m,bottom-21,cw,true,()->{
    if(!in())ask("enter","入院会暂存原行囊，离院归还；只在未准备的候场大厅生效。");
    else if(current==selection)ask("retry","重新开始本厅本轮的步骤？已记录的成绩不会因重试消失。");
    else if(current<0&&selection==next)send("next");
    else if(current>=0)ask("lesson "+Coursebook.HALLS.get(selection).id(),"切换会放下当前尝试，不计这次实操通过。");
    else send("lesson "+Coursebook.HALLS.get(selection).id());
  });
  button("跳过本厅",x+m+cw+gap,bottom-21,cw,in()&&current>=0,()->ask("skip","这次记为跳过，不充作实操通过；以后仍可回来补课。"));
  button("离院归还",x+m+2*(cw+gap),bottom-21,cw,in(),()->ask("leave","现在离院，取回原行囊并返回候场大厅？"));
  boolean practice=in()&&java.util.Set.of("guard","team_rally","team_secure").contains(v.expected());
  button("发起练习",x+m,bottom,cw,practice,()->send("practice"));
  button(compact?"展开指引":"精简指引",x+m+cw+gap,bottom,cw,in(),()->{compact=!compact;rebuildWidgets();});
  button("合上手册",x+m+2*(cw+gap),bottom,cw,true,this::onClose);
 }
 private void floorplan(GuiGraphics g,int top){
   int left=x+10,right=x+w-10,mid=(left+right)/2;g.fill(left,top,right,top+39,0xBF0C1D22);
   int[] west={2,1,0},east={3,4,5};String[] axis={"北门","露天中庭","南门"};
   for(int r=0;r<3;r++){
    int yy=top+3+r*12;int a=west[r],b=east[r];
    g.fill(left+5,yy+2,left+8,yy+6,a==selection?GOLD:EDGE);
    line(g,font,(a+1)+"  "+Coursebook.HALLS.get(a).title(),left+12,yy,(mid-left)-36,a==selection?GOLD:DIM);
    g.drawString(font,axis[r],mid-font.width(axis[r])/2,yy,r==1?TEAL:DIM,false);
    int ex=mid+(right-mid)/3;g.fill(ex,yy+2,ex+3,yy+6,b==selection?GOLD:EDGE);
    line(g,font,(b+1)+"  "+Coursebook.HALLS.get(b).title(),ex+7,yy,right-ex-9,b==selection?GOLD:DIM);
   }
 }
 @Override public void render(GuiGraphics g,int mx,int my,float dt){
  renderBackground(g);panel(g,x,y,w,h);
  line(g,font,"白石学院  /  行路手册",x+10,y+8,w-20,GOLD);
  String status=in()?GuideText.tally(v()):"参观手册 · 尚未入院";
  g.drawString(font,status,x+w-10-font.width(status),y+8,DIM,false);
  tracks(g,v(),selection,x+10,y+23,w-20);
  var hl=Coursebook.HALLS.get(selection);var v=v();boolean active=in()&&hl.id().equals(v.hall());
  var cue=GuideText.cue(active?v.expected():hl.tasks().get(0).id());
  int yy=y+78;int limit=y+h-(confirm.isEmpty()?46:25);
  line(g,font,!confirm.isEmpty()?"确认操作":hl.title()+"  /  "+(active?"本厅当前目标":"课程预览"),x+11,yy,w-22,TEAL);
  String body=!confirm.isEmpty()?confirm:active?cue.heading()+"："+cue.detail():switch(selection){
   case 0->"从走、跳开始，接着潜行、冲刺，再换个视角看看自己。";
   case 1->"切换战斗模式，实打训练靶，再练格挡、两次闪避和锁敌。";
   case 2->"用青龙偃月刀依次使出三式，每一式都要让目标真正受击。";
   case 3->"试读技能树，体验三个职业槽；练习在目标列表取消与释放。";
   case 4->"用教学样品练副手交换与丢弃；再练持枪换弹、虚拟装配和切换模式。";
   default->"查名单、看地图、向北签到、向南守点。练习不启动正式比赛。";};
  yy+=14;for(var s:wrap(font,body,w-22)){if(yy+9>=limit)break;g.drawString(font,s,x+11,yy,WHITE,false);yy+=10;}
  if(confirm.isEmpty()&&active&&yy+12<limit){line(g,font,"当前按键  "+GuideText.keys(cue),x+11,yy+2,w-22,GOLD);yy+=14;}
  if(yy+12<limit)line(g,font,confirm.isEmpty()?(in()?"✓ 实操通过   ↷ 已跳过   未标记＝未完成":"原演武场保留；入院后可随时离开。"):"取消不会改动课程或行囊。",x+11,yy+2,w-22,DIM);
  if(confirm.isEmpty() && yy+16<y+h-88) floorplan(g,y+h-87);
  super.render(g,mx,my,dt);
 }
}