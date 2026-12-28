package pvp.academy;
import java.util.Arrays;
import java.util.List;

/** Canonical order, keys in hints are defaults, never accepted as proof of server actions. */
public final class Coursebook {
    public record Task(String id,String hint,boolean ui) {}
    public record Hall(String id,String title,double x,double z,List<Task> tasks) {}
    private static Task s(String id,String h){return new Task(id,h,false);}
    private static Task u(String id,String h){return new Task(id,h,true);}
    public static final List<Hall> HALLS=List.of(
        new Hall("movement","步法庭",333.5,41.5,List.of(
            s("walk","用移动键绕到最西侧矮台，站在第一个白石台顶。"),
            s("jump","依次越过中间高台和末端矮台；由落地位置确认，不是按空格就通过。"),
            s("sneak","在步法庭潜行移动至少两格，不是原地按住。"),
            s("sprint","在步法庭保持冲刺前进至少五格。"),
            u("camera","切换一次实际视角（默认 F5，可自行切回）。"))),
        new Hall("combat","格斗堂",333.5,1.5,List.of(
            u("combat_mode","切入史诗战斗模式（默认 N）。"),
            s("hit","用配发的练习剑命中自己的活动靶。"),
            s("guard","使用练习盾格挡教官的试探；/academy practice 发起。"),
            s("dodge1","使用默认左 Alt 沿移动方向闪避，消耗史诗战斗原生耐力并移动。"),
            s("dodge2","再次闪避，观察共享耐力及动作后自然恢复。"),
            u("target_lock","用锁定键（默认 G）锁住自己的活动靶，不是仅点按。"))),
        new Hall("weapon","兵器廊",333.5,-38.5,List.of(
            s("weapon_z","青龙偃月刀第一武技：用 Z 对训练靶生效。"),
            s("weapon_x","用 X 释放第二武技，观察实际攻击节奏。"),
            s("weapon_c","用 C 释放第三武技并命中活动靶。"))),
        new Hall("professions","四职议厅",484.5,-38.5,List.of(
            u("skill_tree","查看真实技能树（默认 K；预览不改你的正式加点）。"),
            s("class_v","用试用职业栏的 V 对自己的训练靶生效。"),
            s("class_b","用试用职业栏的 B 对训练靶生效。"),
            u("class_target_cancel","按住定向技能 R 打开目标列表，按提示取消选择。"),
            s("class_target_release","再次按住 R，滚轮选中目标后松开，观察实际释放。"))),
        new Hall("loot","补给工坊",484.5,1.5,List.of(
            u("loot_inventory","打开自己的物品栏（默认 E），找到教学样品。"),
            s("loot_offhand","选中教学样品，用主副手交换（默认 F）把样品移到副手。"),
            s("loot_discard","把样品换回主手，按丢弃（默认 Q）回收，不会生成掉落实体。"),
            s("loot_reload","拿上练习用 TaCZ 道具，按持枪上下文换弹（默认 F），将检查弹匣变化。"),
            s("loot_refit","按 I 打开虚拟改装，实际安装一件新的兼容虚拟瞄具；只打开界面不计分。"),
            s("loot_mode","按射击模式键（默认 H）切换一次实际模式。"))),
        new Hall("team","战前集结厅",484.5,41.5,List.of(
            u("team_roster","打开玩家名单（默认 Tab），分清队友与对手。"),
            u("team_map","打开地图（默认 M），找到集合点。"),
            s("team_rally","到北集合点，输入 /academy practice 签到。"),
            s("team_secure","到南集合点，输入 /academy practice，守住模拟目标两秒。不启动正式对局。")))
    );
    public static int index(String id){for(int i=0;i<HALLS.size();i++)if(HALLS.get(i).id().equals(id))return i;return -1;}
    public static int after(int hall,int complete,int skipped){
        for(int i=hall+1;i<HALLS.size();i++)if(((complete|skipped)&1<<i)==0)return i;
        return -1;
    }
    static boolean inHall(int i,double x,double y,double z){
        if(i<0||i>=6||y<230||y>=242)return false;
        var h=HALLS.get(i);return Math.abs(h.x-x)<=15.6&&Math.abs(h.z-z)<=13.6;
    }
    private Coursebook(){}
}
