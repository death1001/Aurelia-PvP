package pvp.eclipseking.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.eclipseking.KingSync;
import java.util.UUID;

/** Capture press edges before vanilla/Epic Fight's click queue. Never synthesize a target. */
@Mod.EventBusSubscriber(modid="eclipseking", value=Dist.CLIENT)
public final class HalberdKeys {
    private static boolean attack,use;
    private static UUID session;
    private static int serial;
    static KingSync current(){
        Minecraft mc=Minecraft.getInstance();
        return mc.player==null||mc.screen!=null||!mc.isWindowActive()||mc.isPaused()?null:KingSync.get(mc.player.getUUID());
    }
    static void edge(KingSync s,boolean left,boolean pressed){
        if(!s.session().equals(session)){session=s.session();serial=0;attack=use=false;}
        if(left?pressed==attack:pressed==use)return;
        if(left)attack=pressed;else use=pressed;
        if(!left||pressed)KingSync.request(session,++serial,left?0:pressed?1:2);
    }
    // Skill order follows the existing wire opcodes, not the screen order.
    static final int[] WEAPON={0,1,2}, PROFESSION={4,3,5};
    private static final KeyMapping[] slots=new KeyMapping[6];
    private static KeyMapping[] source;
    static KeyMapping slot(int n){
        var keys=Minecraft.getInstance().options.keyMappings;
        if(source!=keys){
            source=keys;
            java.util.Arrays.fill(slots,null);
            for(var key:keys)if(key!=null)for(int i=0;i<3;i++){
                if(key.getName().equals("key.alexweapon.skill_"+(i+1)))slots[WEAPON[i]]=key;
                if(key.getName().equals("key.classskills.slot_"+(i+1)))slots[PROFESSION[i]]=key;
            }
        }
        return slots[n];
    }
    static String label(int n){
        KeyMapping key=slot(n);
        return key==null||key.isUnbound()?"–":key.getTranslatedKeyMessage().getString();
    }
    static boolean same(KeyMapping m, InputConstants.Key k){
        return m!=null&&!m.isUnbound()&&m.getKey().equals(k)&&m.getKeyModifier().isActive(m.getKeyConflictContext());
    }
    static boolean handle(InputConstants.Key key,int action){
        var s=current();if(s==null||action==GLFW.GLFW_REPEAT)return false;
        var o=Minecraft.getInstance().options;
        if(action==GLFW.GLFW_PRESS)for(int i=0;i<slots.length;i++)if(same(slot(i),key)){if(!s.session().equals(session)){session=s.session();serial=0;attack=use=false;}KingSync.request(session,++serial,3+i);return true;}
        if(same(o.keyAttack,key)){if(nativeClick(s))return false;edge(s,true,action==GLFW.GLFW_PRESS);return true;}
        if(same(o.keyUse,key)){edge(s,false,action==GLFW.GLFW_PRESS);return true;}
        return false;
    }
    static boolean nativeClick(KingSync s){return !use && s.melee()!=4 && pvp.eclipseking.RoyalPolearm.battle(Minecraft.getInstance().player);}
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true) public static void mouse(InputEvent.MouseButton.Pre e){
        if(e.getButton()>=0&&handle(InputConstants.Type.MOUSE.getOrCreate(e.getButton()),e.getAction())&&e.getAction()==GLFW.GLFW_PRESS)e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void key(InputEvent.Key e){
        var k=InputConstants.getKey(e.getKey(),e.getScanCode());
        if(handle(k,e.getAction())&&e.getAction()==GLFW.GLFW_PRESS){
            var o=Minecraft.getInstance().options;
            for(var m:o.keyMappings)if((m!=null)&&same(m,k)){
                while(m.consumeClick()){} m.setDown(false);
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true) public static void vanilla(InputEvent.InteractionKeyMappingTriggered e){
        var state=current();if(state!=null&&(e.isUseItem()||e.isAttack()&&!nativeClick(state))){e.setSwingHand(false);e.setCanceled(true);}
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        var mc=Minecraft.getInstance();
        if(current()==null){
            if(use && session!=null && mc.getConnection()!=null)KingSync.request(session,++serial,2);
            use=attack=false;
            if(mc.level==null){session=null;serial=0;}
        }
    }
}