package pvp.academy.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import pvp.academy.AcademyNet.View;
import pvp.academy.Coursebook;
import java.util.Locale;

/** Action text is localized here, not derived from a hard-coded default key printed by the server. */
final class GuideText {
 private GuideText(){}
 record Cue(String heading,String detail,String[] keys){}
 static Cue c(String a,String b,String... keys){return new Cue(a,b,keys);}
 static Cue cue(String id){return switch(id){
 case "walk" -> c("踏上西侧矮台","沿白石跑道，站稳在第一块台面上。","key.forward","key.left","key.back","key.right");
 case "jump" -> c("越过两级台阶","先落在中间高台，再跳到东侧末台。只按跳跃不算通过。","key.jump");
 case "sneak" -> c("压低身体前进","按住潜行，在庭内实际移动两格。","key.sneak");
 case "sprint" -> c("冲过练习线","起跑后保持冲刺，连续前进五格。","key.sprint");
 case "camera" -> c("换一个视角","切换一次视角，看清角色朝向；完成后可以自行切回。","key.togglePerspective");
 case "combat_mode" -> c("拔剑入势","切入史诗战斗模式；若原本就在战斗模式，请先切出再切回。","key.epicfight.switch_mode");
 case "hit" -> c("命中自己的训练靶","靠近带有自己标记的活动靶，用练习剑实际命中。","key.attack");
 case "guard" -> c("挡住教官的试探","靠近本人的靶，手册点「发起练习」，面向来击举盾。","key.use");
 case "dodge1" -> c("掠影闪避","按住移动方向闪避一次。消耗史诗战斗耐力并产生位移才算成功。","key.epicfight.dodge");
 case "dodge2" -> c("再次闪避","动作结束后再闪避一次；耐力不足时等待原生耐力恢复。","key.epicfight.dodge");
 case "target_lock" -> c("锁住训练靶","对准自己的活动靶并锁定。若已锁住，可解除后再锁。","key.epicfight.lock_on");
 case "weapon_z" -> c("偃月刀 · 第一武技","持青龙偃月刀，朝自己的训练靶施放并命中。","key.guandao.sweep");
 case "weapon_x" -> c("偃月刀 · 第二武技","调整与活动靶的距离，再施放第二招并命中。","key.guandao.rush");
 case "weapon_c" -> c("偃月刀 · 第三武技","对准自己的活动靶施放第三招，留意收招节奏。","key.guandao.dragon");
 case "skill_tree" -> c("打开真实技能树","只需查看后返回；此次预览不消耗正式点数。","key.puffish_skills.open");
 case "class_v" -> c("试用职业 · 第一槽","使用临时职业栏第一槽技能，对本人的训练靶生效。","key.classskills.slot_1");
 case "class_b" -> c("试用职业 · 第二槽","使用第二槽技能，让训练靶受到约束。","key.classskills.slot_2");
 case "class_target_cancel" -> c("选人，然后取消","按住第三槽打开目标列表，按列表提示取消，别松键释放。","key.classskills.slot_3");
 case "class_target_release" -> c("选人，然后释放","按住第三槽，用滚轮选中教学目标，松开完成实际释放。","key.classskills.slot_3");
 case "loot_inventory" -> c("清点自己的行囊","打开物品栏，找到刚配发的教学样品。","key.inventory");
 case "loot_offhand" -> c("将样品换到副手","在快捷栏选中教学样品，使用主副手交换。","key.swapOffhand");
 case "loot_discard" -> c("交还教学样品","先把样品换回主手，再丢弃。学院会回收，不会落地。","key.swapOffhand","key.drop");
 case "loot_reload" -> c("给练习枪换弹","手持空弹匣练习枪，使用本包的持枪换弹键；等换弹完成。","key.swapOffhand");
 case "loot_refit" -> c("装上虚拟瞄具","打开改装，选一件新的兼容瞄具并应用；不用背包配件。","key.tacz.refit.desc");
 case "loot_mode" -> c("改变射击模式","切换当前练习枪的射击模式，留意模式提示的变化。","key.tacz.fire_select.desc");
 case "team_roster" -> c("查看玩家名单","按住名单键查看队伍；练习不会把你加入正式对局。","key.playerlist");
 case "team_map" -> c("查看集合地图","打开大地图观察场地，再关闭地图返回。","key.ftbchunks.map");
 case "team_rally" -> c("到北面集合","站在蓝线中央，手册点「发起练习」签到，或右键地面。","key.use");
 case "team_secure" -> c("守住南面目标","站到金线正中，发起练习后不离开目标圈，坚守两秒。","key.use");
 default -> c("等待课程同步","暂未识别该目标；用 /academy status 查询服务端指引。");};}
 static String key(String name){
   for(KeyMapping k:Minecraft.getInstance().options.keyMappings)if(k.getName().equals(name)){
     if(k.isUnbound())return "未绑定";
     return AcademyClient.bindingLabel(name).getString();
   }
   return "未加载";
 }
 static String keys(Cue c){var labels=new java.util.StringJoiner(" / ");for(String k:c.keys)labels.add(key(k));return labels.toString();}
 static int next(View v,int after){int i=Coursebook.after(after,v.completeMask(),v.skipMask());return i>=0?i:Coursebook.after(-1,v.completeMask(),v.skipMask());}
 static boolean member(View v){return v.nonce()>0;}
 static boolean done(View v,int i){return (v.completeMask()&(1<<i))!=0;}
 static boolean skipped(View v,int i){return !done(v,i)&&(v.skipMask()&(1<<i))!=0;}
 static String tally(View v){return "实操 "+Integer.bitCount(v.completeMask()&63)+"  /  跳过 "+Integer.bitCount(v.skipMask()&~v.completeMask()&63);}
 record Goal(double x,double z,String name){}
 static Goal goal(View v,int after){
  return switch(v.expected()){
   case "walk"->new Goal(324.5,32.5,"第一矮台");
   case "team_rally"->new Goal(484.5,34.5,"北集合线");
   case "team_secure"->new Goal(484.5,48.5,"南目标线");
   default->{if(v.active())yield null;
   int i=next(v,after);if(i<0)yield new Goal(408.5,-70.5,"北门出口");
   var h=Coursebook.HALLS.get(i);yield new Goal(i<3?349.5:468.5,h.z(),h.title()+"入口");}
  };
 }
 static String bearing(double x,double z,float yaw,Goal g){
  double dx=g.x-x,dz=g.z-z,dist=Math.hypot(dx,dz);
  if(dist<1.6)return "已到达 · "+g.name;
  float d=Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))-yaw);
  String[] dir={"前方","右前","右侧","右后","身后","左后","左侧","左前"};
  return dir[Math.floorMod(Math.round(d/45),8)]+" · "+g.name+"  "+(int)Math.ceil(dist)+" 格";
 }
}