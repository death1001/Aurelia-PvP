package pvp.excalibur.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.*;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.excalibur.*;

@Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT)
public final class Client {
    private Client(){}
    static final String[] NAMES={"wind","avalon","light"};
    static final int[] cds=new int[3],total=new int[3];
    static boolean usable(){var m=Minecraft.getInstance();return m.level!=null&&m.screen==null&&m.isWindowActive()&&!m.isPaused()&&Saber.holding(m.player)&&!m.player.isUsingItem();}
    private static final IKeyConflictContext CTX=new IKeyConflictContext(){
        public boolean isActive(){return usable();}
        public boolean conflicts(IKeyConflictContext o){return o==this;}
    };
    static final KeyMapping[] KEYS=new KeyMapping[3];
    static final ResourceLocation[] ICONS=new ResourceLocation[3];
    static{int[] codes={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_C};for(int i=0;i<3;i++){
        KEYS[i]=new KeyMapping("key.excalibur."+NAMES[i],CTX,InputConstants.Type.KEYSYM,codes[i],"key.categories.excalibur");
        ICONS[i]=new ResourceLocation("excalibur","textures/gui/"+NAMES[i]+".png");
    }}
    @Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg{
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e){e.register(ExcaliburFx.SHEATH);}
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
        @SubscribeEvent public static void hud(RegisterGuiOverlaysEvent e){e.registerAboveAll("saber_skills",(gui,g,pt,w,h)->draw(g,w,h));}
    }
    static void press(InputConstants.Key k,int action){if(action!=GLFW.GLFW_PRESS||!usable())return;
        for(int i=0;i<3;i++)if(!KEYS[i].isUnbound()&&KEYS[i].getKey().equals(k)&&KEYS[i].getKeyModifier().isActive(CTX)){
            Net.BUS.sendToServer(new Net.Press(i+1));break;
        }}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void key(InputEvent.Key e){press(InputConstants.getKey(e.getKey(),e.getScanCode()),e.getAction());}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mouse(InputEvent.MouseButton.Pre e){if(e.getButton()>=0)press(InputConstants.Type.MOUSE.getOrCreate(e.getButton()),e.getAction());}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase==TickEvent.Phase.START){ExcaliburFx.tick();return;}for(var k:KEYS)while(k.consumeClick()){} if(!Minecraft.getInstance().isPaused())for(int i=0;i<3;i++)if(cds[i]>0)cds[i]--;if(!Minecraft.getInstance().isPaused()&&shake>0)shake--;}
    @SubscribeEvent public static void departed(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide() && e.getEntity() instanceof net.minecraft.world.entity.player.Player)
            ExcaliburFx.depart(e.getEntity().getId());
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){ExcaliburFx.clear();java.util.Arrays.fill(cds,0);shake=0;}
    @SubscribeEvent public static void tip(ItemTooltipEvent e){if(e.getItemStack().is(Saber.SWORD.get()))for(int i=0;i<3;i++)e.getToolTip().add(Component.literal("§6[").append(KEYS[i].getTranslatedKeyMessage()).append("] §r").append(Component.translatable("key.excalibur."+NAMES[i])));}
    public static void receive(Object p){if(p instanceof Net.Fx fx){ExcaliburFx.receive(fx);
        var me=Minecraft.getInstance().player;
        if(me!=null&&fx.casterId()==me.getId()){
            if(fx instanceof Net.FxLightRelease)kick(11,2.2f);
            else if(fx instanceof Net.FxRiposte r&&r.countered())kick(5,1.0f);
        }}else if(p instanceof Net.Hud h){cds[0]=h.z();cds[1]=h.x();cds[2]=h.c();total[0]=h.za();total[1]=h.xa();total[2]=h.ca();}else if(p instanceof Net.Shake s)kick(Math.min(6,s.ticks()),1.2f);else if(p instanceof Net.Motion motion){
        var level=Minecraft.getInstance().level;
        if(level!=null && level.getEntity(motion.entityId()) instanceof net.minecraft.world.entity.player.Player entity
            && Float.isFinite(motion.yaw())&&Math.abs(motion.yaw())<=1e9&&Float.isFinite(motion.pitch())&&Math.abs(motion.pitch())<=90&&motion.charge()>=1
            &&motion.charge()<=60&&motion.phase()<=2)Motions.receiveAim(entity,motion);
    }}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){ExcaliburFx.render(e);}
    static int shake,shakeMax=6;
    static float shakeAmp=1.2f;
    static void kick(int ticks,float amp){shake=Math.max(shake,ticks);shakeMax=Math.max(1,shake);shakeAmp=Math.max(shakeAmp,amp);}
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
        if(shake<=0){shakeAmp=1.2f;return;}
        float t=shake-(float)e.getPartialTick();
        e.setRoll(e.getRoll()+(float)(shakeAmp*Math.sin(t*2.9)*Math.max(0,t)/Math.max(1,shakeMax)));
    }
    private static void draw(GuiGraphics g,int w,int h){
        var m=Minecraft.getInstance();if(m.options.hideGui||m.screen!=null||!Saber.holding(m.player))return;
        int y=h-66;for(int i=0;i<3;i++){int x=w-90+i*29;g.fill(x-2,y-2,x+25,y+25,0xde211525);g.fill(x-1,y-1,x+24,y+24,0xffd9a151);g.fill(x,y,x+23,y+23,0xff251d2a);
            g.blit(ICONS[i],x,y,23,23,0f,0f,32,32,32,32);
            if(cds[i]>0){int z=(int)Math.ceil(23.0*cds[i]/Math.max(1,total[i]));g.fill(x,y+23-z,x+23,y+23,0xbf180c20);g.drawCenteredString(m.font,Integer.toString((cds[i]+19)/20),x+12,y+8,0xfffff2ca);}
            var k=KEYS[i].getTranslatedKeyMessage();float sc=Math.min(1f,26f/Math.max(1,m.font.width(k)));var pos=g.pose();pos.pushPose();pos.translate(x+12,y+25,0);pos.scale(sc,sc,1);g.drawCenteredString(m.font,k,0,0,0xffffe7ad);pos.popPose();
        }}
}
