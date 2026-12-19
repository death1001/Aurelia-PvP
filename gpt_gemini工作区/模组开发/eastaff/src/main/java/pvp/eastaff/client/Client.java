package pvp.eastaff.client;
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
import pvp.eastaff.*;

@Mod.EventBusSubscriber(modid=Ea.ID,value=Dist.CLIENT)
public final class Client {
    private Client(){}
    static final String[] NAMES={"rift","chain","crown"};
    static final int[] cds=new int[3],total=new int[3];
    static boolean usable(){var m=Minecraft.getInstance();return m.level!=null&&m.screen==null&&m.isWindowActive()&&!m.isPaused()&&Ea.holding(m.player)&&!m.player.isUsingItem();}
    private static final IKeyConflictContext CTX=new IKeyConflictContext(){
        public boolean isActive(){return usable();}
        public boolean conflicts(IKeyConflictContext o){return o==this;}
    };
    static final KeyMapping[] KEYS=new KeyMapping[3];
    static final ResourceLocation[] ICONS=new ResourceLocation[3];
    static{int[] codes={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_C};for(int i=0;i<3;i++){
        KEYS[i]=new KeyMapping("key.eastaff."+NAMES[i],CTX,InputConstants.Type.KEYSYM,codes[i],"key.categories.eastaff");
        ICONS[i]=new ResourceLocation("eastaff","textures/gui/"+NAMES[i]+".png");
    }}
    @Mod.EventBusSubscriber(modid=Ea.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg{
        @SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e){if(net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) EpicMotion.install();
            e.enqueueWork(()->net.minecraft.client.renderer.item.ItemProperties.register(Ea.STAFF.get(),new ResourceLocation(Ea.ID,"phase"),(stack,world,entity,seed)->Fx.phase(entity)));}
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
        @SubscribeEvent public static void hud(RegisterGuiOverlaysEvent e){e.registerAboveAll("ea_skills",(gui,g,pt,w,h)->draw(g,w,h));}
    }
    static void press(InputConstants.Key k,int action){if(action!=GLFW.GLFW_PRESS||!usable())return;
        for(int i=0;i<3;i++)if(!KEYS[i].isUnbound()&&KEYS[i].getKey().equals(k)&&KEYS[i].getKeyModifier().isActive(CTX)){
            Net.BUS.sendToServer(new Net.Press(i+1));break;
        }}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void key(InputEvent.Key e){press(InputConstants.getKey(e.getKey(),e.getScanCode()),e.getAction());}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mouse(InputEvent.MouseButton.Pre e){if(e.getButton()>=0)press(InputConstants.Type.MOUSE.getOrCreate(e.getButton()),e.getAction());}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase!=TickEvent.Phase.END)return;for(var k:KEYS)while(k.consumeClick()){} if(!Minecraft.getInstance().isPaused())for(int i=0;i<3;i++)if(cds[i]>0)cds[i]--;Fx.tick();}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){java.util.Arrays.fill(cds,0);Fx.clear();}
    private static String num(double v){return Math.abs(v-Math.rint(v))<1e-3?Long.toString(Math.round(v)):String.format(java.util.Locale.ROOT,"%.1f",v);}
    @SubscribeEvent public static void tip(ItemTooltipEvent e){
        if(!e.getItemStack().is(Ea.STAFF.get()))return;
        var tip=e.getToolTip();
        tip.add(Component.translatable("tooltip.eastaff.tagline"));
        tip.add(Component.translatable("tooltip.eastaff.rift.head",KEYS[0].getTranslatedKeyMessage(),num(Config.riftCd()/20.0)));
        tip.add(Component.translatable("tooltip.eastaff.rift.desc",num(Config.riftAngle()),num(Config.riftDmg())));
        tip.add(Component.translatable("tooltip.eastaff.chain.head",KEYS[1].getTranslatedKeyMessage(),num(Config.chainCd()/20.0)));
        tip.add(Component.translatable("tooltip.eastaff.chain.desc1",num(Config.chainRadius())));
        tip.add(Component.translatable("tooltip.eastaff.chain.desc2",num(Config.chainDmg()),num(Config.chainDmg()*4.0)));
        double dur=((Config.gateWaves()-1)*Config.gatePeriod()+Config.gateWarning())/20.0;
        tip.add(Component.translatable("tooltip.eastaff.crown.head",KEYS[2].getTranslatedKeyMessage(),num(Config.gateCd()/20.0)));
        tip.add(Component.translatable("tooltip.eastaff.crown.desc1",Config.gateRadius(),Config.gateHeight(),Config.gatePortals()));
        tip.add(Component.translatable("tooltip.eastaff.crown.desc2",Config.gateWaves(),num(dur),num(Config.gateDmg())));
        tip.add(Component.translatable("tooltip.eastaff.crown.desc3"));
    }
    public static void receive(Object p){if(p instanceof Net.Hud h){cds[0]=h.z();cds[1]=h.x();cds[2]=h.c();total[0]=h.za();total[1]=h.xa();total[2]=h.ca();}else Fx.receive(p);}
    private static void draw(GuiGraphics g,int w,int h){
        var m=Minecraft.getInstance();if(m.options.hideGui||m.screen!=null||!Ea.holding(m.player))return;
        int y=h-66;for(int i=0;i<3;i++){int x=w-90+i*29;g.fill(x-2,y-2,x+25,y+25,0xde211525);g.fill(x-1,y-1,x+24,y+24,0xffd9a151);g.fill(x,y,x+23,y+23,0xff251d2a);
            g.blit(ICONS[i],x,y,23,23,0f,0f,32,32,32,32);
            if(cds[i]>0){int z=(int)Math.ceil(23.0*cds[i]/Math.max(1,total[i]));g.fill(x,y+23-z,x+23,y+23,0xbf180c20);g.drawCenteredString(m.font,Integer.toString((cds[i]+19)/20),x+12,y+8,0xfffff2ca);}
            var k=KEYS[i].getTranslatedKeyMessage();float sc=Math.min(1f,26f/Math.max(1,m.font.width(k)));var pos=g.pose();pos.pushPose();pos.translate(x+12,y+25,0);pos.scale(sc,sc,1);g.drawCenteredString(m.font,k,0,0,0xffffe7ad);pos.popPose();
        }}
}
