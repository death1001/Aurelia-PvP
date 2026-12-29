package pvp.academy;
import java.util.*;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod("aureliaacademy")
public final class Academy {
    static final ResourceKey<Level> DIM=ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new ResourceLocation("aurelia","training_ground"));
    static final int MAX=12;
    static final double LOBBY_X=13680.5, LOBBY_Y=75, LOBBY_Z=-2335.5;
    private static final Map<UUID,Motion> MOTION=new HashMap<>();
    static final class Motion {long nonce,lastAck=-99;Vec3 prev;double dist;int park;boolean armed;}
    public Academy(){AcademyNet.register();var bus=MinecraftForge.EVENT_BUS;bus.register(this);bus.register(new AcademyGuard());bus.register(new CombatLessons());bus.register(new SupplyLessons());}
    static int score(ServerPlayer p,String objective,String key){var board=p.getScoreboard();var o=board.getObjective(objective);return o!=null&&board.hasPlayerScore(key,o)?board.getOrCreatePlayerScore(key,o).getScore():-1;}
    static boolean inside(ServerPlayer p){return p.level().dimension().equals(DIM);}
    static boolean live(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&inside(p)&&score(p,"alba","#state")==0;}
    static void msg(ServerPlayer p,String m){p.sendSystemMessage(Component.literal("§6[白石学院] §r"+m));}
    public static boolean active(ServerPlayer p){return p.getPersistentData().contains(Player.PERSISTED_NBT_TAG)&&Journey.session(p)!=null;}
    static int index(ServerPlayer p){var n=Journey.session(p);return n!=null?n.getInt("hall"):-1;}
    public static String hall(ServerPlayer p){int i=index(p);return i>=0&&i<6?Coursebook.HALLS.get(i).id():"";}
    public static int step(ServerPlayer p){var n=Journey.session(p);return n==null?-1:n.getInt("step");}
    static boolean valid(ServerPlayer p,int i){return active(p)&&live(p)&&i>=0&&i<6&&Coursebook.inHall(i,p.getX(),p.getY(),p.getZ());}
    static Motion motion(ServerPlayer p){return MOTION.computeIfAbsent(p.getUUID(),id->new Motion());}
    static void resetProof(ServerPlayer p){var m=motion(p);m.nonce=java.util.concurrent.ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE);m.prev=p.position();m.dist=0;m.park=0;m.armed=false;}
    static Coursebook.Task task(ServerPlayer p){
        normalizeStep(p,false);
        int i=index(p),j=step(p);if(i<0||i>=6)return null;var steps=Coursebook.HALLS.get(i).tasks();return j>=0&&j<steps.size()?steps.get(j):null;
    }
    static boolean normalizeStep(ServerPlayer p,boolean notify){
        var n=Journey.session(p);if(n==null)return false;
        int i=n.getInt("hall");if(i<0||i>=6)return false;
        var steps=Coursebook.HALLS.get(i).tasks();
        if(steps.isEmpty())return false;
        int j=n.getInt("step");
        String prevTask=n.getString("taskId");
        boolean legacyCombat=i==1&&!n.getBoolean("v032Migrated")&&prevTask.isEmpty();
        int fixed=j;
        if(i==1&&"guard".equals(prevTask)){
            fixed=Math.min(2,steps.size()-1);
        }else if(legacyCombat){
            // Legacy 0.3.1 combat hall had no taskId: 0=combat_mode, 1=hit, 2=guard(removed), 3=dodge1, 4=dodge2, 5=target_lock.
            // Map 2->2(dodge1), 3->2(dodge1), 4->3(dodge2), 5->4(target_lock) once without skipping unfinished dodges.
            if(j<0)fixed=0;
            else if(j<=1)fixed=j;
            else if(j<=3)fixed=2;
            else fixed=Math.min(j-1,steps.size()-1);
        }else if(fixed<0){
            fixed=0;
        }else if(fixed>=steps.size()){
            fixed=steps.size()-1;
        }
        boolean shieldCleared=i==1&&FieldKit.cleanShield(p);
        String nextTask=steps.get(fixed).id();
        boolean migratedNow=legacyCombat||"guard".equals(prevTask)||(i==1&&!n.getBoolean("v032Migrated"));
        boolean changed=fixed!=j||!nextTask.equals(prevTask)||shieldCleared||migratedNow;
        if(fixed!=j)n.putInt("step",fixed);
        if(!nextTask.equals(prevTask))n.putString("taskId",nextTask);
        if(i==1&&!n.getBoolean("v032Migrated"))n.putBoolean("v032Migrated",true);
        if(notify&&(fixed!=j||"guard".equals(prevTask)||shieldCleared||(legacyCombat&&j>=2))){resetProof(p);send(p);}
        return changed;
    }
    static void send(ServerPlayer p){
        var t=task(p);var h=Journey.history(p);String id=hall(p),hint=t==null?"":t.hint();
        AcademyNet.snapshot(p,id,step(p),t==null?"":t.id(),hint,active(p)?motion(p).nonce:0,h.getInt("completed"),h.getInt("skipped"));
        if(t!=null)msg(p,"§f"+Coursebook.HALLS.get(index(p)).title()+" §7"+(step(p)+1)+"/"+Coursebook.HALLS.get(index(p)).tasks().size()+" §f"+hint);
    }
    static void dispose(ServerPlayer p){CombatLessons.leave(p);SupplyLessons.leave(p);FieldKit.clean(p);}
    static boolean pass(ServerPlayer p,String id,boolean ui){
        int i=index(p);if(!valid(p,i))return false;var t=task(p);
        if(t==null||t.ui()!=ui||!t.id().equals(id))return false;
        var n=Journey.session(p);int next=step(p)+1;
        if(next>=Coursebook.HALLS.get(i).tasks().size()){
            var h=Journey.history(p);h.putInt("completed",h.getInt("completed")|1<<i);h.putInt("skipped",h.getInt("skipped")&~(1<<i));
            dispose(p);n.putInt("last",i);n.putInt("hall",-1);n.putInt("step",0);n.remove("taskId");n.remove("v032Migrated");
            msg(p,"§a"+Coursebook.HALLS.get(i).title()+"实操通过。由回廊进入下一厅，或 /academy next。");
        }else {n.putInt("step",next);n.putString("taskId",Coursebook.HALLS.get(i).tasks().get(next).id());if(i==1)n.putBoolean("v032Migrated",true);SupplyLessons.prepare(p);}
        resetProof(p);send(p);return true;
    }
    public static boolean wants(ServerPlayer p,String id){var t=task(p);return valid(p,index(p))&&t!=null&&t.id().equals(id);}public static boolean proof(ServerPlayer p,String id){return pass(p,id,false);}
    public static boolean ui(ServerPlayer p,String id,long nonce){
        if(!active(p)||id==null)return false;var m=motion(p);long now=p.serverLevel().getGameTime();
        if(nonce!=m.nonce||now-m.lastAck<2)return false;m.lastAck=now;
        return pass(p,id,true);
    }
    static boolean safe(ServerLevel w,double x,double y,double z){
        var feet=BlockPos.containing(x,y,z);return !w.getBlockState(feet.below()).getCollisionShape(w,feet.below()).isEmpty()&&w.getBlockState(feet).getCollisionShape(w,feet).isEmpty()&&w.getBlockState(feet.above()).getCollisionShape(w,feet.above()).isEmpty();
    }
    static boolean built(ServerPlayer p,ServerLevel w){return w!=null&&score(p,"ac_build","#complete")==1&&safe(w,408.5,231,73.5);}
    static boolean start(ServerPlayer p){
        if(active(p)){status(p);return false;}
        if(p.serverLevel()!=p.server.overworld()||p.distanceToSqr(LOBBY_X,LOBBY_Y,LOBBY_Z)>128*128||p.getTags().contains("al_ready")||score(p,"alba","#state")!=0){
            msg(p,"仅候场且尚未准备时，从白昼圣殿大厅进入。旧演武场请先正常返回。");return false;
        }
        var world=p.server.getLevel(DIM);
        if(!built(p,world)){msg(p,"学院建筑尚未完成或入口不安全；未动你的行囊。");return false;}
        if(p.server.getPlayerList().getPlayers().stream().filter(Academy::active).count()>=MAX){msg(p,"学院当前满员，请稍后再试。");return false;}
        if(!CombatLessons.canEnter(p)){msg(p,"请先结束其它变身或临时职业试用；现有技能栏不会被覆盖。");return false;}
        if(!Journey.start(p)){msg(p,"请以生存/冒险身份关闭容器、收回光标及合成栏物品、归还旧借物并停止使用道具后再进。");return false;}
        CombatLessons.captureMode(p);p.teleportTo(world,408.5,231,73.5,180,0);resetProof(p);send(p);msg(p,"已入南门。原物品已寄存；教学物不带出。先去左前方步法庭，或 /academy next。/academy leave 随时返回。");return true;
    }
    static void lobby(ServerPlayer p){if(p.serverLevel()!=p.server.overworld()||p.distanceToSqr(LOBBY_X,LOBBY_Y,LOBBY_Z)>4)p.teleportTo(p.server.overworld(),LOBBY_X,LOBBY_Y,LOBBY_Z,180,-8);}
    static boolean end(ServerPlayer p,boolean go,String why){
        if(!active(p))return false;
        dispose(p);if(go)lobby(p);CombatLessons.restoreMode(p);Journey.restore(p);MOTION.remove(p.getUUID());send(p);msg(p,why+"；已归还入院时的装备、物品与经验。");return true;
    }
    static boolean beginHall(ServerPlayer p,int i,boolean warp){
        if(!live(p)||!active(p)||i<0||i>=6)return false;
        var h=Coursebook.HALLS.get(i);
        if(warp&&!safe(p.serverLevel(),h.x(),231,h.z())){msg(p,"该厅中心不可安全站立，未传送。");return false;}
        dispose(p);var n=Journey.session(p);n.putInt("hall",i);n.putInt("step",0);n.putString("taskId",h.tasks().get(0).id());if(i==1)n.putBoolean("v032Migrated",true);else n.remove("v032Migrated");
        if(warp)p.teleportTo(p.serverLevel(),h.x(),231,h.z(),i<3?90:-90,0);
        resetProof(p);FieldKit.arm(p,i);CombatLessons.prepare(p);SupplyLessons.prepare(p);send(p);return true;
    }
    static boolean skip(ServerPlayer p){if(!active(p)||index(p)<0)return false;var h=Journey.history(p);int i=index(p);
        if((h.getInt("completed")&1<<i)==0)h.putInt("skipped",h.getInt("skipped")|1<<i);
        dispose(p);var n=Journey.session(p);n.putInt("last",i);n.putInt("hall",-1);n.putInt("step",0);n.remove("taskId");n.remove("v032Migrated");resetProof(p);send(p);msg(p,"已跳过本厅，未计实操通过。可用 /academy lesson 重新修读。");return true;}
    static boolean next(ServerPlayer p){if(!active(p)||!live(p))return false;if(index(p)>=0){msg(p,"当前课程未结束。想跳过请用 /academy skip。");return false;}
        var h=Journey.history(p);int i=Coursebook.after(Journey.session(p).getInt("last"),h.getInt("completed"),h.getInt("skipped"));
        if(i<0)i=Coursebook.after(-1,h.getInt("completed"),h.getInt("skipped"));
        if(i>=0)return beginHall(p,i,true);
        msg(p,"课程已浏览。请走向北门离院，或 /academy leave。");return false;}
    static void status(ServerPlayer p){
        var h=Journey.history(p);var names=new StringJoiner("  ");
        for(int i=0;i<6;i++){int bit=1<<i;names.add(((h.getInt("completed")&bit)!=0?"§a✓":(h.getInt("skipped")&bit)!=0?"§e↷":"§7○")+Coursebook.HALLS.get(i).title());}
        msg(p,names.toString());if(active(p))send(p);else msg(p,"/academy enter 入院：原行囊暂存，结束原样归还。");
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        var base=Commands.literal("academy").executes(c->{status(c.getSource().getPlayerOrException());return 1;});
        var lesson=Commands.literal("lesson");for(int i=0;i<6;i++){final int n=i;lesson.then(Commands.literal(Coursebook.HALLS.get(i).id()).executes(c->beginHall(c.getSource().getPlayerOrException(),n,true)?1:0));}
        base.then(lesson).then(Commands.literal("enter").executes(c->start(c.getSource().getPlayerOrException())?1:0))
          .then(Commands.literal("status").executes(c->{status(c.getSource().getPlayerOrException());return 1;}))
          .then(Commands.literal("next").executes(c->next(c.getSource().getPlayerOrException())?1:0))
          .then(Commands.literal("skip").executes(c->skip(c.getSource().getPlayerOrException())?1:0))
          .then(Commands.literal("retry").executes(c->{var p=c.getSource().getPlayerOrException();return beginHall(p,index(p),true)?1:0;}))
          .then(Commands.literal("practice").executes(c->{var p=c.getSource().getPlayerOrException();return valid(p,index(p))&&(CombatLessons.interact(p)||SupplyLessons.interact(p))?1:0;}))
          .then(Commands.literal("leave").executes(c->end(c.getSource().getPlayerOrException(),true,"已离院")?1:0));
        e.getDispatcher().register(base);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void match(TickEvent.ServerTickEvent e){
        if(e.phase==TickEvent.Phase.START)for(var p:e.getServer().getPlayerList().getPlayers())
            if(active(p)&&p.isAlive()&&score(p,"alba","#state")!=0)end(p,true,"正式对局即将开始，已退出教学");
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.START||!(e.player instanceof ServerPlayer p)||!active(p))return;
        if(!p.isAlive())return;
        if(!live(p)||Journey.session(p).getBoolean("recover")){end(p,true,"学院会话已结束");return;}
        if(p.getY()<212||p.getX()<302||p.getX()>515||p.getZ()<-81||p.getZ()>82){
            end(p,true,"已离开教学边界");return;}
        if(p.containerMenu!=p.inventoryMenu&&p.containerMenu.getClass().getName().equals("pvp.training.Panel"))p.closeContainer();
        var n=Journey.session(p);int i=index(p);
        if(i<0){if((p.tickCount%5)==0){
            if(p.distanceToSqr(408.5,231,-70.5)<6.25){end(p,true,"从北门离院");return;}
            for(int k=0;k<6;k++){var h=Coursebook.HALLS.get(k);double x=h.x()+(k<3?14:-14);
                if(k!=n.getInt("last")&&p.distanceToSqr(x,231,h.z())<6.25){beginHall(p,k,false);break;}}
        }return;}
        if(!valid(p,i)){CombatLessons.leave(p);motion(p).prev=p.position();return;}
        normalizeStep(p,true);
        if(i==0)move(p);else{CombatLessons.tick(p);SupplyLessons.tick(p);}
    }
    static void move(ServerPlayer p){
        var m=motion(p);var pos=p.position();var prev=m.prev;m.prev=pos;if(prev==null||p.isPassenger()||p.getAbilities().flying)return;
        double d=Math.hypot(pos.x-prev.x,pos.z-prev.z);
        if(d>1.5||Math.abs(pos.y-prev.y)>2){m.dist=0;return;}
        int j=step(p);if(j==0){if(onPad(p,323.5,232))proof(p,"walk");}
        else if(j==1){if(!p.onGround())m.armed=true;
            if(m.armed&&onPad(p,333.5,233))m.park=1;
            if(m.armed&&m.park==1&&onPad(p,343.5,232))proof(p,"jump");}
        else if(j==2||j==3){boolean ok=j==2?p.isCrouching():p.isSprinting();
            if(ok){m.dist+=d;if(m.dist>=(j==2?2:5))proof(p,j==2?"sneak":"sprint");}else m.dist=0;}
    }
    static boolean onPad(ServerPlayer p,double x,double y){return p.onGround()&&p.getX()>=x-.55&&p.getX()<=x+2.55&&p.getZ()>=30.95&&p.getZ()<=34.05&&Math.abs(p.getY()-y)<0.26;}
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p&&active(p)){dispose(p);Journey.session(p).putBoolean("recover",true);MOTION.remove(p.getUUID());}}
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p&&active(p))Journey.session(p).putBoolean("recover",true);}
    @SubscribeEvent public void clone(PlayerEvent.Clone e){if(e.getOriginal() instanceof ServerPlayer old&&e.getEntity() instanceof ServerPlayer now){Journey.cloneRecord(old,now);if(active(now))Journey.session(now).putBoolean("recover",true);}}
    @SubscribeEvent public void dim(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p&&active(p)&&!inside(p))Journey.session(p).putBoolean("recover",true);}
    @SubscribeEvent public void stop(ServerStoppedEvent e){MOTION.clear();}
}
