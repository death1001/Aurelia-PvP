package pvp.training;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

final class Games {
    static final String[] NAMES={"基础跑酷","进阶身法","双钩机动","极限机动","御风竞速","伤害挑战","极限闪避","空中射靶","击飞之王","随机武器大乱斗"};
    static final String[] HELP={"连续跳跃 · 12 段","变向冲刺 · 12 段","瞄准金梁 · 6 段","技能与双钩 · 8 段","骑扫帚依次穿过 4 环","首击起计 15 秒","按提示进入色区 · 3 条命","30 秒内用箭命中移动靶","2–8 人 · 最后留在台上","2–8 人 · 每 12 秒换武器"};
    static final String ROUND="AureliaRoundItem";
    final Practice s;
    int mode=-1,board,step,score,lives,tile,slot;
    long start,deadline,signal,shield,swap,peakTick;
    double total,peak;
    String weapon;
    Vec3 prev;
    boolean running;
    Games(Practice session){s=session;}
    boolean active(){return mode>=0;}
    boolean multi(){return mode>=8;}
    boolean playing(){return multi() && running && s.time()>=start;}
    static int center(int g){return g==6?-112:g==8?-166:-61;}
    static final Map<Integer,List<Games>> groups=new HashMap<>();
    static long cachedAt=-1;
    static void clearCache(){groups.clear();cachedAt=-1;}
    static List<Games> group(int g){
        if(Training.sessions.isEmpty())return List.of();
        long now=Training.sessions.values().iterator().next().time();
        if(cachedAt!=now){groups.clear();cachedAt=now;}
        return groups.computeIfAbsent(g,key->Training.sessions.values().stream().filter(t->t.games.mode==key && Arena.present(t)).map(t->t.games).toList());
    }
    void bar(String msg){s.player.displayClientMessage(Component.literal(msg),true);}
    void move(BlockPos pos,float yaw){
        var p=s.player;p.stopRiding();p.stopUsingItem();
        p.teleportTo(p.serverLevel(),pos.getX()+.5,pos.getY(),pos.getZ()+.5,yaw,0);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;prev=p.position();
    }
    boolean equip(String key){
        Item it=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(key));
        if(it==null||it==Items.AIR){s.msg("§c未安装 "+key);return false;}
        return s.player.getInventory().contains(new ItemStack(it))||Training.lend(s,it,1);
    }
    void begin(int g){
        if(active()||s.arena.active()||!Arena.present(s))return;
        var p=s.player;
        if(g>=8){
            var others=group(g);
            if(others.size()>=8 || others.stream().anyMatch(a->a.running)){s.msg("§e本轮进行中或已满员");return;}
            if(others.stream().anyMatch(a->pvp.classskills.core.PvpCombatUtil.areAllies(a.s.player,p))){s.msg("§e请先选择不同队伍");return;}
            if(g==9 && !Training.lend(s,Items.ARROW,64))return;
            if(emptySlot()<0){s.msg("§e请留一个空快捷栏位");return;}
        }
        if(g==4&&!equip("magicbroom:magic_broom"))return;
        if(g==7 && (!equip("minecraft:bow")||!Training.lend(s,Items.ARROW,64)))return;
        if(!s.armory.cleanup())return;
        if((g==2||g==3)&&!s.armory.equipMovement())return;
        if(Bridge.prefs(p).getBoolean(Practice.SKILLS_DIRTY)){
            s.resetTrainingSkills(true);
            s.msg("§e进入竞速/游乐项目，已自动重置训练技能树。");
        }
        p.closeContainer();s.arena.invite=null;s.clearTargets();
        if(g==5||g==7){
            s.deploy(g==5?0:3,g==5?0:1,g==5?3:25);
            if(s.targets.isEmpty())return;
        }
        clearCache();board=mode=g;step=score=0;lives=3;tile=-1;total=peak=0;running=false;
        start=s.time();deadline=start+1200;shield=0;
        s.msg("§6"+NAMES[g]+" §f"+HELP[g]+" §7· /train 退出");
        if(g<5){
            Course.build(p.serverLevel(),g);back();
            s.msg(g==4?"§b长按右键骑扫帚，向东飞过金环。离开起点开始计时。":"§b向东依次落在各平台，离开起点计时，坠落回上个检查点。");
        }else if(g==6){
            Course.field(p.serverLevel(),g);move(new BlockPos(center(g),235,190),180);
            nextTile();
        }else if(g==7){
            running=true;deadline=start+600;
        }else if(g>=8){
            Course.field(p.serverLevel(),g);spawn(group(g).size()-1);
            for(var b:group(g))b.s.msg("§e已加入 "+group(g).size()+" 人 · 满两人后倒计时 8 秒");
        }
    }
    void back(){
        move(Course.checkpoint(mode,step),mode==4?-117:-90);
        
    }
    void end(boolean home){
        if(!active())return;
        int g=mode;clearCache();mode=-1;running=false;
        var p=s.player;
        if(g>=8){
            removeWeapon();
            if(Arena.present(s))for(var effect:List.copyOf(p.getActiveEffects()))
                if(effect.getEffect().getCategory()==net.minecraft.world.effect.MobEffectCategory.HARMFUL)p.removeEffect(effect.getEffect());
        }
        if(g==4 && Course.broom(s))p.stopRiding();
        s.clearTargets();
        if(home&&Arena.present(s)){
            p.closeContainer();p.clearFire();p.setHealth(p.getMaxHealth());move(new BlockPos(0,231,44),180);
        }
    }
    void finish(long value,String note){
        int g=mode;end(true);
        if(value>0)Records.get(s).submit(s,g,value,note);
        else s.msg("§e"+NAMES[g]+" 结束 · 本轮未得分");
    }
    boolean hit(float amount,boolean arrow){
        if(mode!=5&&mode!=7)return true;
        long now=s.time();
        if(now>=deadline)return false;
        if(mode==7){
            if(!arrow)return false;
            score++;s.msg("§b命中 "+score+" 靶");return true;
        }
        if(!running){
            running=true;start=now;deadline=now+300;
            weapon=s.player.getMainHandItem().getHoverName().getString();
        }
        total+=amount;peak=Math.max(peak,amount);return true;
    }
    void nextTile(){
        tile=(tile+1+s.player.getRandom().nextInt(tile<0?4:3))%4;
        signal=s.time()+Math.max(20,60-score*2);
        s.msg("§e下一安全区 "+Course.TILE[tile]+" §f· "+new String[]{"西北","东北","西南","东南"}[tile]);
    }
    void tick(){
        if(!active())return;
        var p=s.player;long now=s.time();
        if(mode>=8){multiplayer(now);return;}
        if(mode<5){race(now);return;}
        if(mode==6){
            double dx=p.getX()-center(6)-.5,dz=p.getZ()-190.5;
            if(p.getY()<232 || Math.max(Math.abs(dx),Math.abs(dz))>9){
                lives--;move(new BlockPos(center(6),235,190),180);nextTile();
            }else if(now>=signal){
                if(Math.abs(dx)>.5 && Math.abs(dz)>.5 && Math.abs(dx)<7.5 && Math.abs(dz)<7.5 && p.getY()<237 && ((dx>0?1:0)+(dz>0?2:0))==tile)score++;
                else lives--;
                if(lives>0)nextTile();
            }
            if(lives<=0){finish(score,"安全区通过数");return;}
            if(now%4==0)bar("§f进入 "+Course.TILE[tile]+" §f"+Panel.fmt((signal-now)/20.0)+" 秒  §c♥ "+lives+" §a通过 "+score);
            return;
        }
        if(s.targets.isEmpty()){end(true);return;}
        if(now>=deadline){
            if(mode==7)finish(score,"30 秒");
            else if(!running)end(true);
            else finish(Math.round(total*100),Panel.label(s.role)+" · "+weapon+" · 峰值 "+Panel.fmt(peak)+" · DPS "+Panel.fmt(total/15));
        }else if(now%5==0)bar(!running?"§e首击开始 15 秒挑战":"§6"+Panel.fmt((deadline-now)/20.0)+" 秒  §b"+(mode==5?Panel.fmt(total)+" 伤害":score+" 靶"));
    }
    void race(long now){
        var p=s.player;Vec3 pos=p.position();boolean fly=mode==4;
        if(p.isPassenger() && (!fly || !Course.broom(s))){back();return;}
        if((!running && now>=deadline) || (running && now-start>12000)){s.msg("§e挑战超时");end(true);return;}
        var last=Course.checkpoint(mode,step);
        if(pos.y<last.getY()-6 || pos.distanceToSqr(Vec3.atCenterOf(last))>48*48){back();return;}
        if(!running && pos.x>last.getX()+3.5 && (!fly || Course.broom(s))){running=true;start=now;}
        if(fly&&!running&&!Course.broom(s)&&pos.x>last.getX()+4){back();return;}
        var next=Course.point(mode,step+1);
        double r=Course.radius(mode,step+1)+.55;
        boolean passed=fly?Course.broom(s)&&Course.crossed(prev,pos,next):p.onGround()&&Math.abs(pos.y-next.getY())<.15&&Math.abs(pos.x-next.getX()-.5)<r&&Math.abs(pos.z-next.getZ()-.5)<r;
        if(running&&passed){
            step++;s.msg("§a检查点 "+step+" / "+Course.count(mode));
            if(step==Course.count(mode)){finish(now-start,"全程");return;}
        }
        prev=pos;
        if(now%5==0)bar("§6"+NAMES[mode]+" §b"+step+"/"+Course.count(mode)+" §f"+(running?Panel.fmt((now-start)/20.0)+" 秒":"等待出发"));
    }
    int emptySlot(){for(int j=0;j<9;j++)if(s.player.getInventory().getItem(j).isEmpty())return j;return -1;}
    static boolean special(ItemStack a){return Training.loan(a)&&a.getTag().getBoolean(ROUND);}
    void removeWeapon(){
        var p=s.player;p.stopUsingItem();var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(special(inv.getItem(i)))inv.setItem(i,ItemStack.EMPTY);
        if(special(p.containerMenu.getCarried()))p.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=1;i<=4;i++)if(special(p.inventoryMenu.getSlot(i).getItem()))p.inventoryMenu.getSlot(i).set(ItemStack.EMPTY);
    }
    void arm(){
        removeWeapon();slot=emptySlot();
        if(slot<0){s.msg("§e快捷栏已满，退出本轮");end(true);return;}
        Item it=Items.STICK;
        if(mode==9){
            var pool=new ArrayList<Item>(List.of(Items.DIAMOND_SWORD,Items.NETHERITE_AXE));
            for(int i=0;i<9;i++){
                var w=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(Panel.KIT[i]));
                if(w!=null && w!=Items.AIR)pool.add(w);
            }
            pool.removeIf(a->a.toString().equals(weapon));
            it=pool.get(s.player.getRandom().nextInt(pool.size()));weapon=it.toString();
            slot=emptySlot();
            if(slot<0){end(true);return;}
        }
        var a=new ItemStack(it);
        a.getOrCreateTag().putUUID(Training.LOAN,s.player.getUUID());a.getOrCreateTag().putBoolean(ROUND,true);
        if(mode==8)a.setHoverName(Component.literal("§6击飞权杖"));
        var inv=s.player.getInventory();inv.setItem(slot,a);inv.selected=slot;
        s.player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(slot));
        s.msg("§b本轮装备 "+a.getHoverName().getString());
    }
    void spawn(int index){
        double angle=Math.PI*new int[]{0,4,2,6,1,5,3,7}[index%8]/4;
        int radius=mode==8?6:10;
        move(new BlockPos(center(mode)+(int)Math.round(radius*Math.sin(angle)),235,190+(int)Math.round(radius*Math.cos(angle))),180-(float)Math.toDegrees(angle));
        var p=s.player;p.clearFire();p.setHealth(p.getMaxHealth());p.invulnerableTime=0;
        for(var e:List.copyOf(p.getActiveEffects()))if(Arena.lobby(e)||e.getEffect().getCategory()==net.minecraft.world.effect.MobEffectCategory.HARMFUL)p.removeEffect(e.getEffect());
    }
    boolean ready(){return playing()&&s.time()>=shield;}
    boolean opposed(Games other){return other!=null && other!=this && other.mode==mode && other.ready() && ready() && Arena.present(other.s);}
    void down(Games attacker){
        if(!ready())return;
        if(mode==8){s.msg("§e已出局");end(true);return;}
        if(opposed(attacker))attacker.score++;
        spawn(s.player.getRandom().nextInt(8));shield=s.time()+40;
    }
    void multiplayer(long now){
        var list=group(mode);
        if(!running){
            if(s.player.getY()<232)spawn(list.indexOf(this));
            if(now>=deadline){s.msg("§e等候超时");end(true);return;}
            if(list.size()<2){signal=0;if(now%20==0)bar("§e等待其他玩家加入 · /train 退出");return;}
            if(signal==0){
                long until=list.stream().mapToLong(b->b.signal).max().orElse(0);
                for(var b:list)b.signal=until>0?until:now+160;
            }
            if(now<signal){if(now%10==0)bar("§6开赛倒计时 "+((signal-now+19)/20));return;}
            for(int i=0;i<list.size();i++){
                var b=list.get(i);b.running=true;b.start=now+60;b.deadline=b.start+1800;b.swap=b.start+240;
                b.spawn(i);b.arm();b.s.msg("§e3 秒保护后开战 · 90 秒限时");
            }
            return;
        }
        if(list.size()==1){finish(1,"本轮胜者");return;}
        if(now>=deadline){
            int max=list.stream().mapToInt(b->b.score).max().orElse(0);
            boolean tie=list.stream().filter(b->b.score==max).count()!=1;
            for(var b:list){
                if(!tie && b.score==max)b.finish(1,"击败 "+max);
                else {b.s.msg(tie?"§e本轮平局":"§e本轮结束 · 击败 "+b.score);b.end(true);}
            }
            return;
        }
        var p=s.player;
        if(p.getY()<231 || Math.hypot(p.getX()-center(mode)-.5,p.getZ()-190.5)>(mode==8?11:16)){
            if(ready())down(null);else spawn(list.indexOf(this));return;
        }
        if(mode==9 && now>=swap){swap=now+240;arm();}
        if(now%10==0)bar("§6剩余 "+((deadline-now+19)/20)+" 秒 §f"+list.size()+" 人 "+(mode==9?"§b击败 "+score:"§e留在台上"));
    }
}
