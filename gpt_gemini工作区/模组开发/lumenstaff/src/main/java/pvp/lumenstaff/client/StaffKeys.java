package pvp.lumenstaff.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.lumenstaff.*;

@Mod.EventBusSubscriber(modid=LumenStaff.ID,value=Dist.CLIENT)
public final class StaffKeys {
    private StaffKeys(){}
    private static final String CAT="key.categories.lumenstaff";
    public static final String[] NAMES={"orbs","seal","dragon"};
    static boolean active(){
        var mc=Minecraft.getInstance();return mc.level!=null && mc.screen==null && mc.isWindowActive() &&
            !mc.isPaused() && mc.player!=null && !mc.player.isUsingItem() && StaffHand.active(mc.player);
    }
    private static final IKeyConflictContext CONTEXT=new IKeyConflictContext(){
        public boolean isActive(){return active();}
        public boolean conflicts(IKeyConflictContext other){return other==this||other==KeyConflictContext.IN_GAME;}
    };
    static KeyMapping key(int i,int code){return new KeyMapping("key.lumenstaff."+NAMES[i],CONTEXT,InputConstants.Type.KEYSYM,code,CAT);}
    static final KeyMapping[] KEYS={key(0,GLFW.GLFW_KEY_Z),key(1,GLFW.GLFW_KEY_X),key(2,GLFW.GLFW_KEY_C)};
    @Mod.EventBusSubscriber(modid=LumenStaff.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
        @SubscribeEvent public static void hud(RegisterGuiOverlaysEvent e){e.registerAboveAll("piercer_skills",(gui,g,partial,w,h)->StaffHud.draw(g,w,h));}
    }
    private static final BeamInput INPUT=new BeamInput();
    private static boolean scanDown;
    private static long ticks;
    private static ClientLevel level;
    private static void emit(boolean active,boolean down){
        int action=INPUT.sample(active,down,ticks);
        if(action!=BeamInput.NONE && Minecraft.getInstance().getConnection()!=null)
            StaffNet.NET.sendToServer(new StaffNet.Hold(action==BeamInput.START_OR_REFRESH));
    }
    private static boolean sharedBinding(Minecraft mc){return matches(mc.options.keyAttack,mc.options.keyUse.getKey());}
    private static boolean beamAllowed(){var mc=Minecraft.getInstance();return active()&&!sharedBinding(mc)&&!GuardAccess.blocksBeam(mc.player);}
    private static boolean physical(Minecraft mc){
        var bind=mc.options.keyUse;var k=bind.getKey();int v=k.getValue();
        if(bind.isUnbound()||!bind.getKeyModifier().isActive(bind.getKeyConflictContext()))return false;
        long win=mc.getWindow().getWindow();
        if(k.getType()==InputConstants.Type.MOUSE)return v>=0&&v<=GLFW.GLFW_MOUSE_BUTTON_LAST&&GLFW.glfwGetMouseButton(win,v)==GLFW.GLFW_PRESS;
        if(k.getType()==InputConstants.Type.SCANCODE)return scanDown;
        return v>=GLFW.GLFW_KEY_SPACE && v<=GLFW.GLFW_KEY_LAST && InputConstants.isKeyDown(win,v);
    }
    private static boolean matches(KeyMapping k,InputConstants.Key physical){
        return !k.isUnbound() && k.getKey().equals(physical) && k.getKeyModifier().isActive(k.getKeyConflictContext());
    }
    // The two reference mods register the same defaults. Resolve our configured key only while
    // holding our weapon; do not consume either other mod's mappings or rely on their click queues.
    private static void skill(InputConstants.Key key,int action){
        if(action!=GLFW.GLFW_PRESS||!active())return;
        for(int i=0;i<3;i++)if(matches(KEYS[i],key)){StaffNet.NET.sendToServer(new StaffNet.Key(i+1));return;}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre e){
        var mc=Minecraft.getInstance();int b=e.getButton();if(b<0)return;
        var k=InputConstants.Type.MOUSE.getOrCreate(b);boolean here=active();
        // Right-use capture is upstream of vanilla use and Epic Fight queues; left belongs to common guard.
        // Release is allowed through to unwind prior native key state.
        if(matches(mc.options.keyUse,k)&&!sharedBinding(mc)){
            if(e.getAction()!=GLFW.GLFW_REPEAT)emit(beamAllowed(),e.getAction()==GLFW.GLFW_PRESS);
            if(here && e.getAction()==GLFW.GLFW_PRESS){e.setCanceled(true);return;}
        }
        skill(k,e.getAction());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void keyboard(InputEvent.Key e){
        var mc=Minecraft.getInstance();var k=InputConstants.getKey(e.getKey(),e.getScanCode());
        if(matches(mc.options.keyUse,k)&&!sharedBinding(mc)){
            scanDown=e.getAction()!=GLFW.GLFW_RELEASE;
            if(active()&&scanDown){
                // Forge's keyboard notification is post-vanilla. Only drain use/innate mappings sharing
                // the captured binding and only for this weapon, before Epic handles the next tick.
                for(KeyMapping mapping:mc.options.keyMappings){
                    String n=mapping.getName();
                    if((mapping==mc.options.keyUse||n.equals("key.epicfight.weapon_innate_skill"))
                        && matches(mapping,k)){while(mapping.consumeClick()){}mapping.setDown(false);}
                }
            }
            if(e.getAction()!=GLFW.GLFW_REPEAT)emit(beamAllowed(),scanDown);
            if(active())return;
        }
        skill(k,e.getAction());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public static void attack(InputEvent.InteractionKeyMappingTriggered e){
        if(e.isUseItem() && active()){e.setCanceled(true);e.setSwingHand(false);}
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        var mc=Minecraft.getInstance();ticks++;
        if(mc.level!=level){level=mc.level;INPUT.reset();scanDown=false;}
        for(var k:KEYS)while(k.consumeClick()){} // drain our own unused queues each tick, even when away
        if(level==null)return;
        emit(beamAllowed(),physical(mc));
        if(!mc.isPaused())StaffHud.tick();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        level=null;INPUT.reset();scanDown=false;StaffHud.clear();
    }
    @SubscribeEvent public static void tips(ItemTooltipEvent e){
        if(!e.getItemStack().is(LumenStaff.PIERCER.get()))return;
        for(int i=0;i<3;i++)e.getToolTip().add(Component.literal("[").withStyle(ChatFormatting.AQUA)
            .append(KEYS[i].getTranslatedKeyMessage()).append("] ").append(Component.translatable("skill.lumenstaff."+NAMES[i]).withStyle(ChatFormatting.WHITE)));
    }
}
