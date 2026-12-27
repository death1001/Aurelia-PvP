package pvp.training;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import pvp.classskills.core.PvpCombatUtil;

final class Arena {
    static final String[] NAMES={"赤旗圆场","断桥遗迹","浮空七星台"};
    static final int[][] CENTERS={{112,221,120,46},{-152,225,0,46},{0,232,188,30}};
    final Practice s;
    Practice opponent,invite;
    int area=-1,choice,side,kills,falls,inviteArea;
    long safeUntil,expires,nextInvite,lastRespawn=-100;
    Arena(Practice session){s=session;}
    boolean active(){return area>=0;}
    boolean protectedNow(){return active() && s.time()<safeUntil;}
    static boolean present(Practice a){return a!=null && Training.sessions.get(a.player.getUUID())==a && Training.allowed(a.player);}
    boolean bounds(){
        if(!active())return false;
        var c=CENTERS[area];var p=s.player;
        return Math.hypot(p.getX()-c[0]-.5,p.getZ()-c[2]-.5)<=c[3] && p.getY()>=c[1]-9 && p.getY()<c[1]+64;
    }
    static boolean versus(Practice a,Practice b){
        return a!=b && present(a)&&present(b)&&a.arena.bounds()&&b.arena.bounds()
            &&a.arena.area==b.arena.area&&!a.arena.protectedNow()&&!b.arena.protectedNow()
            &&(a.arena.opponent==null && b.arena.opponent==null || a.arena.opponent==b && b.arena.opponent==a);
    }
    // Only fill air in the unused southern void, leaving existing blocks intact.
    static void platforms(ServerPlayer player){
        var w=player.serverLevel();
        for(int i=0;i<7;i++){
            double angle=i*Math.PI/3;
            int x=i==6?0:(int)Math.round(16*Math.sin(angle)),z=i==6?188:188+(int)Math.round(16*Math.cos(angle));
            int r=i==6?8:6;
            for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++){
                double d=Math.hypot(a,b);
                if(d>r+.25)continue;
                for(int h=0;h<3;h++){
                    if(h==2 && d>r-2)continue;
                    var pos=new BlockPos(x+a,231-h,z+b);
                    if(!w.isEmptyBlock(pos))continue;
                    var block=h==2?Blocks.DEEPSLATE_BRICKS:h==1?Blocks.QUARTZ_BRICKS:
                        d>r-.7?Blocks.GOLD_BLOCK:d<1||d>r-2 && a*b==0?Blocks.SEA_LANTERN:
                        d>r-2 || a*b==0?Blocks.BLUE_CONCRETE:Blocks.SMOOTH_QUARTZ;
                    w.setBlock(pos,block.defaultBlockState(),2);
                }
            }
        }
    }
    void ask(Practice target){
        if(active()||target==s||s.games.active()||target.games.active()||!present(target)||target.arena.active()){s.msg("§e对方暂不可用");return;}
        if(s.time()<nextInvite){s.msg("§e请稍后再邀请");return;}
        if(PvpCombatUtil.areAllies(s.player,target.player)){s.msg("§e当前同队有友伤保护，请先选择不同队伍。");return;}
        var b=target.arena;
        if(b.invite!=null && b.expires>s.time()){s.msg("§e对方有待处理邀请");return;}
        nextInvite=s.time()+100;
        b.invite=s;b.inviteArea=choice;b.expires=s.time()+400;
        target.msg("§6"+s.player.getScoreboardName()+" 邀请你在 "+NAMES[choice]+" 决斗，20 秒内打开 /train → 对战，接受或拒绝。");
        s.msg("§a已发送决斗邀请，等待对方接受。");
    }
    void answer(boolean yes){
        var other=invite;invite=null;
        if(!present(other)||s.games.active()||other.games.active()||other.arena.active()||active()||expires<=s.time()){s.msg("§e邀请已失效");return;}
        if(!yes){other.msg("§e对方拒绝了决斗。");return;}
        if(PvpCombatUtil.areAllies(s.player,other.player)){s.msg("§e同队保护生效");return;}
        start(inviteArea,other,0);other.arena.start(inviteArea,s,1);
    }
    void start(int id,Practice rival,int team){
        if(active()||s.games.active()||!present(s))return;
        if(id==2)platforms(s.player);
        area=id;opponent=rival;side=team;invite=null;kills=falls=0;
        s.armory.recall();s.clearTargets();s.cooldown.clear();s.sync();
        respawn();
        s.msg("§6"+NAMES[id]+(rival==null?" · 自由混战":" · 决斗 "+rival.player.getScoreboardName())+" §f3 秒保护，职业标准冷却。/train 可退出。");
    }
    void teleportSpawn(){
        var p=s.player;
        p.closeContainer();p.stopRiding();p.stopUsingItem();
        if(p.isFallFlying())p.stopFallFlying();
        int sign=side==0?1:-1;
        var c=CENTERS[area];
        int x=c[0],z=c[2];
        if(area==1)x+=sign*12;else z+=sign*16;
        p.teleportTo(p.serverLevel(),x+.5,c[1],z+.5,area==1?sign*90:side==0?180:0,0);
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;p.fallDistance=0;
        lastRespawn=s.time();
    }
    void respawn(){
        var p=s.player;
        teleportSpawn();
        p.clearFire();p.setHealth(p.getMaxHealth());p.invulnerableTime=0;
        for(var effect:java.util.List.copyOf(p.getActiveEffects()))
            if(effect.getEffect().getCategory()==net.minecraft.world.effect.MobEffectCategory.HARMFUL || lobby(effect))p.removeEffect(effect.getEffect());
        safeUntil=s.time()+60;
    }
    static boolean lobby(net.minecraft.world.effect.MobEffectInstance e){
        return e.getEffect()==MobEffects.DAMAGE_RESISTANCE && e.getAmplifier()==4 && e.getDuration()<=40 && !e.isVisible();
    }
    void down(Practice attacker){
        if(!active()||protectedNow())return;
        if(!versus(s,attacker))attacker=opponent;
        if(attacker!=null){
            attacker.arena.kills++;
            attacker.msg("§6击败 "+s.player.getScoreboardName()+" §f· 本场 "+attacker.arena.kills+" 击败");
        }
        falls++;side^=opponent==null?1:0;
        s.sweep();respawn();s.msg("§b已复活 · 保护 3 秒 §7本场倒下 "+falls+" 次");
    }
    void end(boolean home){
        invite=null;
        if(!active())return;
        var rival=opponent;opponent=null;area=-1;safeUntil=0;lastRespawn=-100;
        s.sweep();
        if(home && present(s)){
            var p=s.player;
            p.closeContainer();p.stopRiding();p.clearFire();p.fallDistance=0;
            p.teleportTo(p.serverLevel(),.5,231,44.5,180,0);
            p.setHealth(p.getMaxHealth());s.sync();
            s.msg("§6切磋结束 · 击败 "+kills+" · 倒下 "+falls);
        }
        if(rival!=null && rival.arena.opponent==s)rival.arena.end(true);
    }
    void tick(){
        if(invite!=null && (!present(invite)||invite.arena.active() || s.time()>=expires))invite=null;
        if(!active())return;
        if(opponent!=null && !present(opponent)){end(true);return;}
        if(!bounds()){
            if(s.time()-lastRespawn<10)return;
            if(protectedNow())teleportSpawn();else down(null);
        }else if(s.time()==safeUntil)s.msg("§c保护结束，开始战斗！");
    }
}
