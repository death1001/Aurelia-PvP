package battleblockguard.client;
import battleblockguard.*;
import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="battleblockguard",value=Dist.CLIENT)
public final class GuardClient {
    private record Remote(long seen,long since){}
    private static final Map<UUID,Remote> active=new LinkedHashMap<>();
    private static ClientLevel world;
    private static GuardApi.Button heldButton;
    private static int heldSlot,clientTick,lastSent,startedAt;
    private static long sequence;
    private static boolean canceled;
    private static float feedback;
    private static int feedbackEnd;

    private static KeyMapping mapping(GuardApi.Button b){var m=Minecraft.getInstance();return b==GuardApi.Button.LEFT?m.options.keyAttack:m.options.keyUse;}
    private static boolean physical(GuardApi.Button b){
        var m=Minecraft.getInstance();var key=mapping(b).getKey();long w=m.getWindow().getWindow();
        if(key.getType()==InputConstants.Type.MOUSE)return key.getValue()>=0&&GLFW.glfwGetMouseButton(w,key.getValue())==GLFW.GLFW_PRESS;
        if(key.getType()==InputConstants.Type.KEYSYM)return key.getValue()>=0&&InputConstants.isKeyDown(w,key.getValue());
        return mapping(b).isDown();
    }
    private static boolean usable(Minecraft m){return m.player!=null&&m.level!=null&&m.screen==null&&m.isWindowActive()&&!m.isPaused()&&GuardApi.profile(m.player)!=null;}
    private static void send(int action){if(Minecraft.getInstance().getConnection()==null||heldButton==null)return;GuardNet.NET.sendToServer(new GuardNet.Input(++sequence,action,heldButton.ordinal(),heldSlot));lastSent=clientTick;}
    private static void resetWorld(Minecraft m){if(world==m.level)return;world=m.level;active.clear();heldButton=null;canceled=false;feedbackEnd=0;}
    private static void sample(){
        var m=Minecraft.getInstance();resetWorld(m);
        if(m.player==null||m.level==null)return;
        if(heldButton!=null){
            if(!physical(heldButton)){
                send(0);active.remove(m.player.getUUID());heldButton=null;canceled=false;return;
            }
            if(!usable(m)||GuardApi.profile(m.player).button()!=heldButton||m.player.getInventory().selected!=heldSlot){
                cancelForAction();return;
            }
            if(!canceled&&clientTick-lastSent>=4)send(1);
            return;
        }
        if(!usable(m))return;
        var pr=GuardApi.profile(m.player);if(!physical(pr.button()))return;
        heldButton=pr.button();heldSlot=m.player.getInventory().selected;canceled=false;startedAt=clientTick;send(1);
    }
    public static void cancelForAction(){
        var m=Minecraft.getInstance();if(heldButton==null||canceled)return;canceled=true;send(2);
        if(m.player!=null)active.remove(m.player.getUUID());
    }
    public static boolean input(Player p){
        var m=Minecraft.getInstance();if(p!=m.player)return active(p);
        var pr=GuardApi.profile(p);return pr!=null&&m.screen==null&&m.isWindowActive()&&physical(pr.button());
    }
    public static boolean active(Player p){
        if(p==null)return false;var m=Minecraft.getInstance();resetWorld(m);
        if(p==m.player&&heldButton!=null&&!canceled&&clientTick-startedAt<=6&&GuardApi.profile(p)!=null&&physical(heldButton)&&m.screen==null)return true;
        var s=active.get(p.getUUID());return s!=null&&clientTick-s.seen()<=60&&p.isAlive()&&p.level()==m.level;
    }
    public static void receive(GuardNet.State state){
        var m=Minecraft.getInstance();resetWorld(m);if(m.level==null)return;
        if(!state.on()){active.remove(state.actor());if(m.player!=null&&state.actor().equals(m.player.getUUID())&&heldButton!=null)startedAt=-100000;return;}
        if(active.size()>=128&&!active.containsKey(state.actor()))active.remove(active.keySet().iterator().next());
        active.put(state.actor(),new Remote(clientTick,state.since()));
    }
    public static void feedback(GuardNet.Feedback data){
        if(!Float.isFinite(data.fraction())||data.fraction()<.099f||data.fraction()>.701f)return;
        feedback=data.fraction();feedbackEnd=clientTick+18;
        var p=Minecraft.getInstance().player;if(p!=null)p.playSound(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,.45f,1.15f);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void input(InputEvent.InteractionKeyMappingTriggered e){
        var m=Minecraft.getInstance();if(!usable(m))return;
        var p=GuardApi.profile(m.player);
        if(e.isAttack()&&p.button()==GuardApi.Button.RIGHT&&heldButton!=null){cancelForAction();return;}
        if(e.isUseItem()&&p.button()==GuardApi.Button.RIGHT||e.isAttack()&&p.button()==GuardApi.Button.LEFT){
            sample();e.setCanceled(true);e.setSwingHand(false);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void skill(InputEvent.Key e){
        if(e.getAction()!=GLFW.GLFW_PRESS||heldButton==null)return;
        // Official project skill key defaults; never consume them. Server also checks EF action state.
        int k=e.getKey();if(k==GLFW.GLFW_KEY_Z||k==GLFW.GLFW_KEY_X||k==GLFW.GLFW_KEY_C||k==GLFW.GLFW_KEY_V||k==GLFW.GLFW_KEY_B||k==GLFW.GLFW_KEY_R||k==GLFW.GLFW_KEY_LEFT_ALT)cancelForAction();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;clientTick++;sample();active.values().removeIf(s->clientTick-s.seen()>60);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){active.clear();heldButton=null;canceled=false;sequence=0;world=null;feedbackEnd=0;}
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var m=Minecraft.getInstance();if(m.player==null||m.level==null||m.player.isSpectator()||m.options.hideGui||m.screen!=null)return;
        int x=e.getWindow().getGuiScaledWidth()/2,y=e.getWindow().getGuiScaledHeight()/2+27;
        if(clientTick>=feedbackEnd)return;
        String text="◇ 格挡减伤 "+Math.round(feedback*100)+"%";var g=e.getGuiGraphics();int w=m.font.width(text);g.fill(x-w/2-4,y-3,x+w/2+4,y+11,0xb0181b22);g.drawCenteredString(m.font,text,x,y,0xffb7e4ff);
    }
    private GuardClient(){}
}
