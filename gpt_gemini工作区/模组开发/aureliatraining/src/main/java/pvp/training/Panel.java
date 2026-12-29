package pvp.training;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.classskills.core.ClassSkillRegistry;

final class Panel extends ChestMenu {
    static final String[] HEAD={"英灵演武场　·　训练控制台","职业试用与自由加点　·　按 K 键打开技能树","皇家武库　·　点击借用","训练假人　·　选择类型后布置","传送　·　选择目的地","本轮伤害　·　按个人统计","专项训练　·　选择距离","对战　·　切磋与邀请","竞速与游乐　·　选择项目","荣誉榜　·　全服前十","挑战中　·　训练控制台","白昼圣殿　·　集结与启程","神兵武器","防具装备","魔法饰品 · 上下二选一","变身装置 · 下排补给","传奇圣物 · 六石与响指","特殊召唤","机动装备","娱乐道具","靶场装备 · 裸装借用","战场限定 · 展示手册"};
    static final String[] ROLES={"warrior","mage","archer","support"};
    static final String[] NAMES={"战士","法师","弓箭手","辅助"};
    static final Item[] ICONS={Items.IRON_SWORD,Items.BLAZE_ROD,Items.BOW,Items.GOLDEN_APPLE};
    static final String[] KIT=("swordmagic:lan_dao alexweapon:alex_axe excalibur:excalibur guandao:guandao eastaff:ea thegaze:gaze_staff lumenstaff:piercer starbolt:starbolt_crossbow crescentbow:crescent_bow "+
        "minecraft:diamond_sword minecraft:netherite_axe minecraft:trident minecraft:bow minecraft:crossbow minecraft:shield minecraft:arrow arcanegrapple:grapple magicbroom:magic_broom "+
        "minecraft:netherite_helmet minecraft:netherite_chestplate minecraft:netherite_leggings minecraft:netherite_boots minecraft:diamond_helmet minecraft:diamond_chestplate minecraft:diamond_leggings minecraft:diamond_boots minecraft:golden_carrot").split(" ");
    static final int[][] WARP={{0,231,44},{132,225,61},{141,225,28},{0,217,-167},{-152,225,0},{-168,249,-152},{-112,229,120},{112,221,120},{0,264,-68}};
    static final String[] PLACE={"南门广场","近战庭院","百格靶道","天衡试验场","断桥遗迹","御风航道","星辉棋园","赤旗斗场","空中主殿"};
    static String label(String id){for(int i=0;i<4;i++)if(ROLES[i].equals(id))return NAMES[i];return "未选择";}
    final Practice s;
    final int page;
    final Runnable[] buttons=new Runnable[54];
    boolean busy;
    static void open(Practice s,int page){
        s.player.openMenu(new SimpleMenuProvider((id,inv,p)->new Panel(id,s,page),Component.literal("§1"+HEAD[page])));
    }
    Panel(int id,Practice s,int page){
        super(MenuType.GENERIC_9x6,id,s.player.getInventory(),new SimpleContainer(54),6);
        this.s=s;this.page=page;
        paint();
    }
    void button(int i,Item item,String text,Runnable f){
        var a=new ItemStack(item);a.setHoverName(Component.literal(text));
        getSlot(i).set(a);buttons[i]=f;
    }
    void link(int i,Item a,String text,int dest){button(i,a,"§b"+text,()->s.nextPage=dest);}
    void paint(){
        for(int i=0;i<54;i++){
            buttons[i]=null;
            getSlot(i).set(i<9||i>=45?new ItemStack(Items.BLUE_STAINED_GLASS_PANE).setHoverName(Component.literal(" ")):ItemStack.EMPTY);
        }
        link(45,Items.NETHER_STAR,"训练主页",0);
        link(49,Items.COMPASS,"场地传送",4);
        button(53,Items.BARRIER,"§c关闭菜单",()->s.player.closeContainer());
        switch(page){
            case 0->{
                button(4,Items.BOOK,"§e左键选择 · 蓝色底栏可返回，借物离场收回",null);
                link(11,Items.ENCHANTED_BOOK,"职业试用 / 自由加点 · "+label(s.role),1);
                link(13,Armory.icon(KIT[2],Items.NETHERITE_SWORD),"皇家武库 · 兵器 / 变身 / 靶场 / 补给",2);
                link(15,Items.ARMOR_STAND,"布置训练假人",3);
                link(40,Items.BELL,"正式比赛 · 选队 / 准备 / 房主启程",11);
                link(39,Items.FIREWORK_ROCKET,"竞速与游乐 · 跑酷 / 穿环 / 小游戏",8);
                link(41,Items.GOLD_BLOCK,"荣誉榜 · 个人最佳与全服前十",9);
                link(21,Items.BLAZE_POWDER,"专项训练 · 近战 / 百格 / 极限火力",6);
                link(23,Items.GOLDEN_SWORD,"对战 · 自由混战 / 决斗邀请",7);
                link(29,Items.WRITABLE_BOOK,"个人伤害统计",5);
                button(31,Items.CLOCK,"§a职业冷却 · "+(s.quick?"快速 25%":"标准"),()->{s.quick=!s.quick;s.cooldown.clear();s.sync();});
                button(33,Items.MILK_BUCKET,"§a重置技能冷却与假人",()->{
                    s.cooldown.clear();s.sync();s.clearRealCooldowns();s.reset();
                    for(var item:s.issued)s.player.getCooldowns().removeCooldown(item);
                    s.msg("§a已清空职业/技能树冷却、借物冷却与本轮统计。");
                });
                button(47,Items.CHEST,"§e归还全部借物",()->Training.reclaim(s.player,true));
                button(51,Items.OAK_DOOR,"§6返回白昼圣殿",()->{
                    var p=s.player;p.closeContainer();
                    p.teleportTo(p.server.overworld(),13680.5,75,-2335.5,180,-8);
                });
            }
            case 1->roles();
            case 2,12,13,14,15,16,17,18,19,20,21->s.armory.paint(this);
            case 3->dummies();
            case 11->Bridge.menu(this);
            case 8,9->games();
            case 10->{
                var g=s.games;
                if(!g.active())return;
                for(int i:new int[]{45,49}){buttons[i]=null;getSlot(i).set(ItemStack.EMPTY);}
                button(13,Items.CLOCK,"§6"+Games.NAMES[g.mode]+" §f"+Games.HELP[g.mode],null);
                if(g.mode<5)button(21,Items.ENDER_PEARL,"§b返回检查点 · 不暂停计时",()->{s.player.closeContainer();g.back();});
                button(31,Items.OAK_DOOR,"§e退出挑战 · 返回广场",()->g.end(true));
            }
            case 6->drills();
            case 7->battle();
            case 4->{
                for(int i=0;i<9;i++){
                    int k=i;
                    button(11+(i/3)*9+i%3*2,Items.ENDER_PEARL,"§e"+PLACE[i],()->{
                        var p=s.player;int[] a=WARP[k];
                        p.closeContainer();p.stopRiding();
                        p.teleportTo(p.serverLevel(),a[0]+.5,a[1],a[2]+.5,180,0);
                        p.fallDistance=0;
                    });
                }
            }
            case 5->{
                var m=s.meter;
                button(11,Items.DIAMOND_SWORD,"§e本次 "+fmt(m.recent),null);
                button(13,Items.GOLD_INGOT,"§6总伤 "+fmt(m.total),null);
                button(15,Items.CLOCK,"§bDPS "+fmt(m.dps()),null);
                button(20,Items.NETHERITE_AXE,"§e最高 "+fmt(m.peak),null);
                button(22,Items.BLAZE_POWDER,"§f命中 "+m.hits,null);
                button(24,Items.SPYGLASS,"§f计时 "+fmt(m.hits==0?0:m.seconds())+" 秒 · 最少 1 秒",null);
                button(31,Items.CHAIN,"§a最高连击 "+s.bestCombo+" · 间隔不超过 1.5 秒",null);
                button(38,Items.PAPER,"§b刷新 · 停手 5 秒分段",()->s.msg(s.meter.report()));
                button(42,Items.REDSTONE,"§c清空本轮",s::reset);
            }
        }
    }
    static String fmt(double d){return String.format(Locale.ROOT,"%.2f",d);}
    void roles(){
        button(4,Items.BOOK,"§6上排快速试招 · 下排自由加点后按 K 键打开技能树",null);
        for(int i=0;i<4;i++){
            int k=i;
            button(10+i*2,ICONS[i],(s.role.equals(ROLES[i])?"§a✓ ":"§e")+NAMES[i],()->s.select(ROLES[k]));
        }
        int j=28;
        for(var k:ClassSkillRegistry.get().allSkills()){
            if(!k.classId().equals(s.role))continue;
            int pos=s.skills.indexOf(k);
            String name=pos<0?"§e点击替换首槽 · ":"§a槽 "+(pos+1)+" · 点击移至首槽 · ";
            button(j++,pos<0?Items.BOOK:Items.ENCHANTED_BOOK,name+k.displayName(),()->{
                s.skills.remove(k);s.skills.add(0,k);
                if(s.skills.size()>3)s.skills.remove(3);
                s.sync();
            });
        }
        button(22,Items.PAPER,"§f"+label(s.role)+" · 依次点选，最近三个技能排在前面",null);
        button(36,Items.EXPERIENCE_BOTTLE,"§a+1 技能点 §7· 按 K 键自由加点",()->s.grantSkillPoints(1));
        button(37,Items.AMETHYST_SHARD,"§a+5 技能点 §7· 按 K 键自由加点",()->s.grantSkillPoints(5));
        button(38,Items.IRON_INGOT,"§b早期 5 点档 §7· 含初始选职点",()->s.setSkillBudget(5));
        button(39,Items.GOLD_INGOT,"§b成型 11 点档 §7· 含初始选职点",()->s.setSkillBudget(11));
        button(40,Items.BUCKET,"§e取消试用，恢复原技能栏",s::clearSkills);
        button(41,Items.DIAMOND,"§d拉满 30 点档 §7· 体验完整技能树",()->s.setSkillBudget(30));
        button(42,Items.MILK_BUCKET,"§c重置技能树洗点 §7· 恢复无职业 1 点",()->s.resetTrainingSkills(false));
        button(44,Items.KNOWLEDGE_BOOK,"§f按 K 键加点 §7· 离场或进小游戏自动重置",null);
    }
    void games(){
        var g=s.games;
        Item[] icons={Items.LEATHER_BOOTS,Items.DIAMOND_BOOTS,Items.FISHING_ROD,Items.ENDER_PEARL,Items.FEATHER,Items.DIAMOND_SWORD,Items.RABBIT_FOOT,Items.BOW,Items.STICK,Items.NETHERITE_AXE};
        var records=Records.get(s);
        if(page==8)button(4,Items.ELYTRA,"§b自由空战 · 骑扫帚追击立体移动靶",s::flight);
        for(int i=0;i<10;i++){
            int k=i;
            int slot=11+i%5+(i/5)*(page==8?18:9);
            String name=(page==9&&g.board==k?"§a✓ ":"§6")+Games.NAMES[i];
            if(page==8){
                button(slot,icons[i],name+" §f"+Games.HELP[i]+(i>=8?" §b"+Games.group(k).size()+" 人":""),()->g.begin(k));
                var best=records.best(s,k);
                button(slot+9,Items.PAPER,"§b查看榜单 · "+(best==null?"暂无成绩":Records.format(k,best.value())),()->{g.board=k;s.nextPage=9;});
            }else button(slot,icons[i],name,()->g.board=k);
        }
        if(page==9){
            var rows=records.top(g.board);var own=records.best(s,g.board);
            button(4,Items.GOLD_BLOCK,"§e"+Games.NAMES[g.board]+" §f"+(own==null?"尚未上榜":"第 "+(rows.indexOf(own)+1)+" 名 · "+Records.format(g.board,own.value())),null);
            if(rows.isEmpty())button(31,Items.PAPER,"§7尚无成绩",null);
            for(int i=0;i<Math.min(10,rows.size());i++){
                var r=rows.get(i);
                button(29+i%5+(i/5)*9,i==0?Items.GOLD_INGOT:i==1?Items.IRON_INGOT:i==2?Items.COPPER_INGOT:Items.PAPER,
                  "§6#"+(i+1)+" "+r.name()+" §f"+Records.format(g.board,r.value())+" §7"+r.detail(),null);
            }
            link(47,Items.FIREWORK_ROCKET,"选择挑战",8);
        }else link(47,Items.GOLD_BLOCK,"全服荣誉榜",9);
    }
    void drills(){
        link(4,Items.ARMOR_STAND,"当前靶型 · "+Practice.MODES[s.choice]+" · 点击更换",3);
        int j=10;
        for(int d:new int[]{2,3,4,6}){
            button(j++,Items.IRON_SWORD,"§e近战 "+d+" 格 · 连击练习",()->{s.player.closeContainer();s.deploy(s.choice,0,d);});
        }
        button(15,Items.PISTON,"§a追击练习 · 击退靶",()->{s.player.closeContainer();s.deploy(4,0,3);});
        button(16,Items.FEATHER,"§a跟枪练习 · 横移靶 50 格",()->{s.player.closeContainer();s.deploy(3,1,50);});
        j=19;
        for(int d:new int[]{25,50,75,100}){
            button(j++,Items.BOW,"§b远程 "+d+" 格 · "+Practice.MODES[s.choice],()->{s.player.closeContainer();s.deploy(s.choice,1,d);});
        }
        j=28;
        for(int d:new int[]{25,50,75}){
            button(j++,Items.IRON_BLOCK,"§6天衡巨像 · "+d+" 格",()->{s.player.closeContainer();s.deploy(7,2,d);});
        }
        button(32,Items.FIRE_CHARGE,"§6天衡靶阵 · 25 / 50 / 75 格纵深",()->{s.player.closeContainer();s.deploy(8,2,75);});
        button(34,Items.GLOWSTONE_DUST,"§e北场无限火力 · "+(s.unlimited?"开":"关")+" · 回血 / 补箭 / 试用冷却 ⅛",()->{
            if(s.pad!=8)s.msg("§e请先布置北场目标");else {s.unlimited=!s.unlimited;s.sync();}
        });
        button(25,Items.SPYGLASS,"§b前往天衡高台观战",s::observe);
        button(37,Items.ENDER_PEARL,"§a返回射击线",()->{s.player.closeContainer();s.returnLine();});
        button(39,Items.BUCKET,"§a清理个人投射物并重置靶阵",()->{s.sweep();s.reset();});
        link(41,Items.WRITABLE_BOOK,"查看输出与连击",5);
        button(43,Items.LAVA_BUCKET,"§c撤靶并释放场地",s::clearTargets);
    }
    void battle(){
        var b=s.arena;
        if(b.active()){
            getSlot(45).set(ItemStack.EMPTY);getSlot(49).set(ItemStack.EMPTY);
            button(13,Items.GOLDEN_SWORD,"§6"+Arena.NAMES[b.area]+" · "+(b.opponent==null?"混战":b.opponent.player.getScoreboardName()),null);
            button(21,Items.EMERALD,"§a击败 "+b.kills,null);
            button(23,Items.REDSTONE,"§c倒下 "+b.falls,null);
            link(29,Armory.icon(Armory.DEVICES[0],Items.BEACON),"变身装置 · 切换 / 解除形态",15);
            button(31,Items.OAK_DOOR,"§e退出对战并返回广场",()->b.end(true));
            return;
        }
        for(int i=0;i<3;i++){
            int k=i;
            button(10+3*i,new Item[]{Items.RED_BANNER,Items.CRACKED_STONE_BRICKS,Items.FEATHER}[i],
                (b.choice==i?"§a✓ ":"§e")+Arena.NAMES[i],()->b.choice=k);
        }
        button(22,Items.IRON_SWORD,"§6加入自由混战 · "+Arena.NAMES[b.choice]+" · 标准冷却",()->b.start(b.choice,null,(int)Training.sessions.values().stream().filter(t->t.arena.area==b.choice).count()%2));
        if(b.invite!=null){
            var from=b.invite;
            button(19,Items.LIME_DYE,"§a接受 "+from.player.getScoreboardName()+" · "+Arena.NAMES[b.inviteArea],()->{if(b.invite==from)b.answer(true);});
            button(25,Items.RED_DYE,"§c拒绝邀请",()->{if(b.invite==from)b.answer(false);});
        }
        int j=27;
        for(var t:List.copyOf(Training.sessions.values())){
            if(t==s||t.arena.active()||j>=45)continue;
            button(j++,Items.PLAYER_HEAD,"§b邀请决斗 · "+t.player.getScoreboardName(),()->b.ask(t));
        }
        if(j==27)button(31,Items.PAPER,"§7暂无可邀请玩家 · 对方需进入训练场",null);
        button(4,Items.CLOCK,"§f点击下方玩家邀请单挑 · 点击此处刷新",()->{});
    }
    void dummies(){
        Item[] icons={Items.OAK_LOG,Items.NETHERITE_CHESTPLATE,Items.IRON_CHESTPLATE,Items.FEATHER,Items.PISTON,Items.ARMOR_STAND,Items.ANVIL};
        for(int i=0;i<7;i++){
            int k=i;
            String[] hints={"无甲 · 固定回血","20 甲 / 12 韧性","15 甲 · 模拟铁套","横向移动","可击退 · 自动归位","三人并排","下排调整属性"};
            button(10+i,icons[i],(s.choice==i?"§a✓ ":"§e")+Practice.MODES[i]+" §7"+hints[i],()->s.choice=k);
        }
        button(20,Items.APPLE,"§c生命 "+s.health+" · 自定义",()->{s.choice=6;s.health=s.health==1024?20:s.health==20?100:s.health==100?500:1024;});
        button(22,Items.SHIELD,"§b护甲 "+s.armor+" · 自定义",()->{s.choice=6;s.armor=(s.armor+5)%35;});
        button(24,Items.IRON_BOOTS,"§f击退抗性 "+s.resist+"% · 自定义",()->{s.choice=6;s.resist=(s.resist+25)%125;});
        for(int i=0;i<3;i++){
            int k=i;
            button(29+i*2,new Item[]{Items.IRON_SWORD,Items.BOW,Items.FIRE_CHARGE}[i],"§6布置并前往 · "+new String[]{"近战 4 格","远程 65 格","北场 25 格"}[i],()->{
                s.player.closeContainer();s.deploy(s.choice,k);
            });
        }
        button(38,Items.CLOCK,"§a重置假人和统计",s::reset);
        button(42,Items.LAVA_BUCKET,"§c撤回我的假人",s::clearTargets);
    }
    @Override public boolean stillValid(Player p){return p==s.player && Training.allowed(s.player)&&Training.sessions.get(p.getUUID())==s;}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int mouse,ClickType type,Player p){
        if(!stillValid(p)||busy)return;
        if(s.games.active() && page!=10){sendAllDataToRemote();return;}
        if(s.arena.active() && !(page==7 && (slot==29 || slot==31 || slot==53) || page==15 && (slot>=9 && slot<=26 || slot==31 || slot==49 || slot==53))){sendAllDataToRemote();return;}
        if(type==ClickType.PICKUP && mouse==0 && slot>=0 && slot<54 && buttons[slot]!=null && getCarried().isEmpty()){
            buttons[slot].run();
            busy=s.nextPage>=0;
            if(p.containerMenu==this)paint();
        }
        // Vanilla predicts a normal chest pickup. Always correct the cursor on the next tick.
        if(p.containerMenu==this) {
            sendAllDataToRemote();
            s.player.server.tell(new net.minecraft.server.TickTask(s.player.server.getTickCount()+1,()->{
                if(p.containerMenu==this)sendAllDataToRemote();
            }));
        }
    }
}
