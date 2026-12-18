package sky;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import static net.minecraft.commands.Commands.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import java.util.*;

public class Transit {
 static final Map<UUID,State> active=new HashMap<>();

 static class State {Node node;UUID key;final Rules.Clock clock=new Rules.Clock();}
 static void msg(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}
 static boolean in(ServerPlayer p,Node n){
  var b=n.getBlockPos();double x=p.getX()-b.getX()-.5,z=p.getZ()-b.getZ()-.5,y=p.getY()-b.getY();
  return n.getLevel()==p.level()&&!n.isRemoved()&&Rules.within(x,y,z);
 }
 static Node near(ServerPlayer p,boolean linked){
  ServerLevel w=p.serverLevel();Node best=null;double min=Double.MAX_VALUE;
  for(BlockPos b:Index.of(w).entries.keySet()){
   double d=b.distToCenterSqr(p.position());
   if(d<6&&d<min&&w.hasChunkAt(b)&&w.getBlockEntity(b) instanceof Node n&&(!linked||n.target!=null)&&in(p,n)){best=n;min=d;}
  }return best;
 }
 static void reset(ServerPlayer p,boolean notify){
  State s=active.remove(p.getUUID());
  if(s!=null){
   s.clock.step(false);
   if(active.values().stream().noneMatch(v->v.node==s.node)&&!s.node.isRemoved())s.node.charge(false);
   if(notify)msg(p,"§7已取消传送");
  }
 }
 @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)reset(p,false);}
 @SubscribeEvent public static void stop(ServerStoppedEvent e){active.clear();}
 static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
 static void revoke(ServerPlayer p){p.getPersistentData().remove("SkyShield");}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent e){
  if(e.getEntity() instanceof ServerPlayer p)revoke(p);
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void damage(LivingAttackEvent e){
  if(e.getSource().getEntity() instanceof ServerPlayer a&&a!=e.getEntity())revoke(a);
  if(e.getEntity() instanceof ServerPlayer p&&p.getPersistentData().getLong("SkyShield")>now(p))e.setCanceled(true);
 }
 @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
  if(!p.isAlive()||p.isSpectator()){reset(p,false);return;}
  var tag=p.getPersistentData();long time=now(p);
  Node n=near(p,true); State s=active.get(p.getUUID());
  if(s!=null&&(s.node!=n||!s.key.equals(n.pair))){reset(p,true);s=null;}
  if(n==null){tag.remove("SkyExit");return;}
  long left=tag.getLong("SkyReady")-time;
  if(left>0){
   if(left<=30&&time%2==0)msg(p,"§c传送阵冷却中："+seconds(left));
   return;
  }
  if(tag.hasUUID("SkyExit")&&tag.getUUID("SkyExit").equals(n.id)){
   if(time%30==0)msg(p,"§7离开阵心后可再次传送");return;
  }
  if(s==null){s=new State();s.node=n;s.key=n.pair;active.put(p.getUUID(),s);n.charge(true);}
  int ticks=s.clock.step(true);
  if(ticks<Rules.CHARGE){
   int k=ticks/2;
   msg(p,"§b✦ 正在传送至 §f["+n.dest+"] §e"+seconds(20-ticks)+" §b"+"█".repeat(k)+"§7"+"░".repeat(10-k));return;
  }
  reset(p,false);
  Node b=n.peer();
  if(b==null){n.clear();msg(p,"§c目标已失效");return;}
  var w=p.serverLevel();BlockPos q=b.getBlockPos();
  double x=q.getX()+.5,y=q.getY()+.25,z=q.getZ()+.5;
  if(!w.getWorldBorder().isWithinBounds(q)||!b.getBlockState().canSurvive(w,q)||
     !w.noCollision(p,new AABB(x-.3,y,z-.3,x+.3,y+1.8,z+.3))||!w.getFluidState(q.above()).isEmpty()){
   msg(p,"§c目标落点受阻");tag.putUUID("SkyExit",n.id);return;
  }
  tag.putLong("SkyReady",time+Rules.COOLDOWN);tag.putLong("SkyShield",time+Rules.PROTECTION);tag.putUUID("SkyExit",b.id);
  Net.burst(w,n,p,false);
  p.stopRiding();if(p.isFallFlying())p.stopFallFlying();
  p.teleportTo(w,x,y,z,p.getYRot(),p.getXRot());
  p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
  Net.burst(w,b,p,true);
  msg(p,"§a✦ 已抵达 §f["+b.name+"] §7(1.5秒护盾保护)");
 }
 static String seconds(long t){return String.format(Locale.ROOT,"%.1fs",t/20.0);}
 @SubscribeEvent public static void commands(RegisterCommandsEvent e){
  var root=literal("skyportal").requires(s->s.hasPermission(2));
  root.then(literal("list").executes(c->{
   var values=Index.of(c.getSource().getLevel()).entries.values();
   c.getSource().sendSystemMessage(Component.literal("本维度法阵："+values.size()));
   for(String text:values)c.getSource().sendSystemMessage(Component.literal(text));return values.size();
  }));
  root.then(literal("name").then(argument("label",StringArgumentType.greedyString()).executes(c->manage(c.getSource(),"name",StringArgumentType.getString(c,"label")))));
  var style=literal("style");
  for(String mode:new String[]{"sky_gold","star_violet"})style.then(literal(mode).executes(c->manage(c.getSource(),"style",mode)));
  root.then(style);root.then(literal("unlink").executes(c->manage(c.getSource(),"unlink","")));e.getDispatcher().register(root);
 }
 static int manage(CommandSourceStack s,String op,String arg)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  var p=s.getPlayerOrException();var w=s.getLevel();var eye=p.getEyePosition();
  var hit=w.clip(new ClipContext(eye,eye.add(p.getLookAngle().scale(8)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  Node n=hit.getType()==HitResult.Type.BLOCK&&w.getBlockEntity(hit.getBlockPos()) instanceof Node a?a:near(p,false);
  if(n==null){s.sendFailure(Component.literal("请指向或站在法阵上"));return 0;}
  if(op.equals("unlink"))n.unlink();
  else if(op.equals("style"))n.change(n.name,arg.equals("star_violet"));
  else if(arg.isBlank()||arg.length()>48){s.sendFailure(Component.literal("名称限 1 到 48 个字符"));return 0;}
  else n.change(arg.trim(),n.violet);
  s.sendSystemMessage(Component.literal("已更新 "+n.name+" · "+(n.violet?"星辉紫":"青金色")));return 1;
 }
}
