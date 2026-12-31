package pvp.dodge;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.client.input.EpicFightKeyMappings;
@Mod.EventBusSubscriber(modid=Dodge.ID,value=Dist.CLIENT) public final class Client {
 static final class ActiveDash {
  final double dx,dz,dist; final boolean air; int step;
  ActiveDash(double dx,double dz,double dist,boolean air){this.dx=dx;this.dz=dz;this.dist=dist;this.air=air;}
 }
 static int bufferTicks; static long sequence;static boolean enabled,held;static Object world;
 static ActiveDash dash;
 static void update(Net.State s){var m=Minecraft.getInstance();world=m.level;enabled=s.enabled();if(!enabled){dash=null;bufferTicks=0;}}
 static void impulse(Net.Impulse v){bufferTicks=0;dash=new ActiveDash(v.dx(),v.dz(),v.dist(),v.air());}
 static void sendIntent(Minecraft m){var o=m.options;Net.CH.sendToServer(new Net.Intent((o.keyUp.isDown()?1:0)-(o.keyDown.isDown()?1:0),(o.keyLeft.isDown()?1:0)-(o.keyRight.isDown()?1:0),sequence));}
 static void finishDash(net.minecraft.world.entity.player.Player p){
  if(dash==null)return;
  double carry=dash.dist*Rules.CARRY_FRAC;
  p.setDeltaMovement(dash.dx*carry,p.getDeltaMovement().y,dash.dz*carry);
  dash=null;
 }
 static void edge(boolean down){if(!down){held=false;return;}if(held)return;held=true;var m=Minecraft.getInstance();if(!enabled||m.player==null||m.screen!=null||!m.isWindowActive()||m.player.isSpectator())return;
  sequence++;bufferTicks=Rules.BUFFER_TICKS;sendIntent(m);}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void key(InputEvent.Key e){if(e.getAction()!=2&&EpicFightKeyMappings.DODGE.matches(e.getKey(),e.getScanCode()))edge(e.getAction()==1);}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mouse(InputEvent.MouseButton.Post e){if(EpicFightKeyMappings.DODGE.matchesMouse(e.getButton()))edge(e.getAction()==1);}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var m=Minecraft.getInstance();
  if(m.level!=world){world=m.level;enabled=false;held=false;dash=null;bufferTicks=0;}
  if(!m.isWindowActive()){held=false;bufferTicks=0;}
  if(bufferTicks>0){bufferTicks--;if(dash==null&&enabled&&m.player!=null&&m.screen==null&&m.isWindowActive()&&!m.player.isSpectator())sendIntent(m);else if(dash!=null)bufferTicks=0;}
 }
 @SubscribeEvent public static void playerTick(TickEvent.PlayerTickEvent e){
  if(e.phase!=TickEvent.Phase.START)return;
  var m=Minecraft.getInstance();if(m.player==null||e.player!=m.player||dash==null)return;
  var p=m.player;
  if(!enabled||!p.isAlive()||p.isSpectator()||p.isSleeping()||p.isPassenger()||p.isFallFlying()||p.isInWater()||p.getAbilities().flying){dash=null;return;}
  if(dash.step<Rules.DASH_TICKS){
   double spd=dash.dist*Rules.weight(dash.step);
   double vy=(dash.air&&dash.step<3)?Math.max(p.getDeltaMovement().y,0.04):p.getDeltaMovement().y;
   p.setDeltaMovement(dash.dx*spd,vy,dash.dz*spd);
   dash.step++;
  }else{
   finishDash(p);
  }
 }
 @SubscribeEvent public static void moveInput(MovementInputUpdateEvent e){
  var m=Minecraft.getInstance();if(dash==null||m.player==null||e.getEntity()!=m.player)return;
  if(dash.step>=3&&e.getInput().jumping){finishDash(m.player);return;}
  e.getInput().forwardImpulse=0;e.getInput().leftImpulse=0;
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void interact(InputEvent.InteractionKeyMappingTriggered e){
  var m=Minecraft.getInstance();if(m.player==null||(!e.isAttack()&&!e.isUseItem()))return;
  if(dash!=null&&dash.step<Rules.PROTECTED_INPUT_TICKS){e.setSwingHand(false);e.setCanceled(true);return;}
  if(dash!=null)finishDash(m.player);
 }
 @SubscribeEvent public static void hud(RenderGuiOverlayEvent.Post e){var m=Minecraft.getInstance();if(!e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())||!enabled||m.options.hideGui||m.player==null)return;
 var pp=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(m.player,yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class);if(pp==null||pp.isEpicFightMode())return;
 float cost=Server.cost(pp);var g=e.getGuiGraphics();String stamina=String.format(java.util.Locale.ROOT,"%.1f / %.1f",pp.getStamina(),pp.getMaxStamina());g.drawString(m.font,Component.translatable("hud.aureliadodge.stamina",stamina,String.format(java.util.Locale.ROOT,"%.1f",cost)),8,e.getWindow().getGuiScaledHeight()-38,Rules.canSpend(pp.getStamina(),cost)?0xD6F6FF:0xFFA080); }
}