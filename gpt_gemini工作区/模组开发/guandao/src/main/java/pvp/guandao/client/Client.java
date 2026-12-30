package pvp.guandao.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.*;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import pvp.guandao.*;

@Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT)
public final class Client {
    private Client(){}
    static final String[] NAMES={"sweep","rush","dragon"};
    static final int[] remaining=new int[3],cds=new int[3],total={100,180,480};
    static int stacks,follow,charge;
    static boolean usable(){var m=Minecraft.getInstance();return m.screen==null&&Saber.holding(m.player);}
    private static final IKeyConflictContext CTX=new IKeyConflictContext(){
        public boolean isActive(){return usable();}
        public boolean conflicts(IKeyConflictContext o){return o==this||o==KeyConflictContext.IN_GAME;}
    };
    static final KeyMapping[] KEYS=new KeyMapping[3];
    static final ResourceLocation[] ICONS=new ResourceLocation[3];
    static{int[] codes={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_C};for(int i=0;i<3;i++){
        KEYS[i]=new KeyMapping("key.guandao."+NAMES[i],CTX,InputConstants.Type.KEYSYM,codes[i],"key.categories.guandao");
        ICONS[i]=new ResourceLocation("guandao","textures/gui/"+NAMES[i]+".png");
    }}
    @Mod.EventBusSubscriber(modid=Saber.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg{
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){for(var k:KEYS)e.register(k);}
        @SubscribeEvent public static void hud(RegisterGuiOverlaysEvent e){e.registerAboveAll("guandao_skills",(gui,g,pt,w,h)->draw(g,pt,w,h));}
    }
    private static void pollSkills(){
        boolean allowed=usable();
        for(int i=0;i<KEYS.length;i++){
            boolean pressed=false;
            while(KEYS[i].consumeClick()) pressed=true;
            if(pressed && allowed) Net.BUS.sendToServer(new Net.Press(i+1));
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        Dragons.tick();
        Echoes.tick();
        BladeEffects.tick();
        pollSkills();
        if(!Minecraft.getInstance().isPaused()){
            for(int i=0;i<3;i++)if(remaining[i]>0)remaining[i]--;
            updateAvailability(); if(follow>0)follow--;
            if(charge>0)charge--;
        }
    }
    private static void updateAvailability(){for(int i=0;i<3;i++)cds[i]=stacks==3?0:remaining[i];} // Both native and unified HUD consume cds; authoritative timers continue in remaining.
    public static void receive(Object packet){
        Echoes.receive(packet);
        BladeEffects.receive(packet);
        if(packet instanceof Net.Flight f&&f.kind()<8)Dragons.receive(f);
        if(packet instanceof Net.Hud h){
            remaining[0]=h.z();remaining[1]=h.x();remaining[2]=h.c();stacks=h.stacks();follow=h.follow();charge=h.charge();updateAvailability();
        }
    }
    @SubscribeEvent public static void removed(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide()&&e.getEntity() instanceof net.minecraft.world.entity.player.Player)
            BladeEffects.depart(e.getEntity().getId());
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
        Echoes.clear();
        Dragons.clear();
        BladeEffects.clear();
        receive(new Net.Hud(0,0,0,0,0,0));
    }
    @SubscribeEvent public static void tip(ItemTooltipEvent e){
        if(!e.getItemStack().is(Saber.SWORD.get()))return;
        var lines=e.getToolTip();
        lines.add(Component.translatable("tip.guandao.passive"));
        for(int i=0;i<3;i++)lines.add(Component.literal("§6[").append(KEYS[i].getTranslatedKeyMessage()).append("] ").append(Component.translatable("tip.guandao."+NAMES[i])));
    }
    static void draw(GuiGraphics g,float pt,int w,int h){
        var m=Minecraft.getInstance();
        if(m.options.hideGui||!Saber.holding(m.player))return;
        int x=w-84,y=h-40;
        for(int i=0;i<3;i++,x+=26){
            boolean again=i==1&&follow>0;
            int color=again||stacks==3?0xffffcc59:0xff5ce6bd;
            g.fill(x-1,y-1,x+21,y+21,color);
            g.blit(ICONS[i],x,y,0,0,20,20,20,20);
            if(cds[i]>0&&!again){
                g.fill(x,y+20-20*cds[i]/total[i],x+20,y+20,0xc0111523);
                g.drawCenteredString(m.font,""+((cds[i]+19)/20),x+10,y+6,0xffffff);
            }
            g.drawCenteredString(m.font,KEYS[i].getTranslatedKeyMessage(),x+10,y+23,color);
            g.fill(x,y-7,x+20,y-4,stacks>i?color:0xcc223537);
        }
        if(charge>0)g.fill(w-84,y-12,w-84+72*(24-charge)/24,y-10,0xffffce68);
        if(follow>0)g.fill(w-58,y+18,w-58+follow/2,y+20,0xffffce68);
    }
}

