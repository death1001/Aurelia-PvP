package test;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** Isolated QA helpers; no server components, no gameplay mode changes, no release classes. */
@Mod.EventBusSubscriber(modid="crownwitness",value=Dist.CLIENT)
public final class MotionStatsProbe {
    private static final String PREFIX="KING MOTION/STATS ";
    private static int strideStart=-1,menuState,menuFrames;
    private static Quaternionf firstThigh;
    private static InventoryScreen menu;
    private static boolean photographed; private static int menuCancelBefore,menuRenderBefore;
    private static Method method(Class<?> type,String name,Class<?>... sig)throws Exception {
        Method m=type.getDeclaredMethod(name,sig);m.setAccessible(true);return m;
    }
    private static Field field(Class<?> type,String name)throws Exception {
        Field f=type.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private static void require(boolean ok,String msg){if(!ok)throw new AssertionError(PREFIX+msg);}
    private static void capture(Minecraft mc,String name) {
        Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),name,mc.getMainRenderTarget(),c->{});
    }
    /** Call in a 30+ tick W+Ctrl sprint in THIRD PERSON. Does not drive or change input. */
    public static boolean sprint(Minecraft mc)throws Exception {
        if(strideStart==-2)return true;
        LocalPlayer p=mc.player;
        if(p==null||!p.isSprinting()||!p.onGround())return false;
        Class<?> kc=Class.forName("pvp.eclipseking.client.KingPose"),nc=Class.forName("pvp.eclipseking.client.NativeSpearPose");
        Object pose=method(kc,"sample",AbstractClientPlayer.class,float.class,int.class).invoke(null,p,1f,-100);
        Object body=method(nc,"read",AbstractClientPlayer.class,float.class,kc).invoke(null,p,1f,pose);
        if(body==null||field(nc,"sprintBlend").getFloat(body)<.99f)return false;
        @SuppressWarnings("unchecked") Map<String,Quaternionf> joints=(Map<String,Quaternionf>)field(nc,"local").get(body);
        require(joints.containsKey("red_grip")&&joints.containsKey("arm_l"),"interpolated native halberd/arm absent");
        Quaternionf thigh=joints.get("leg_l");require(thigh!=null&&thigh.isFinite(),"invalid native thigh");
        if(firstThigh==null){firstThigh=new Quaternionf(thigh);strideStart=p.tickCount;capture(mc,"royal_sprint_stride_a.png");return false;}
        float similarity=Math.abs(firstThigh.dot(thigh));
        if(p.tickCount-strideStart>=3 && similarity<.992f){
            capture(mc,"royal_sprint_stride_b.png");
            System.out.printf(Locale.ROOT,PREFIX+"SPRINT PASS: two real phases, dt=%d, thigh |dot|=%.4f, free native support arm and attached grip%n",p.tickCount-strideStart,similarity);
            strideStart=-2;return true;
        }
        return false;
    }
    /** Call once per client tick in an idle crowned stage. True = real UI captured and closed. */
    public static boolean inventory(Minecraft mc)throws Exception {
        if(menuState==3)return true;
        if(menuState==0){
            require(mc.player!=null&&mc.screen==null,"call inventory only while crowned with no other screen");
            Class<?> hud=Class.forName("pvp.hud.client.BattlePanel");menuCancelBefore=field(hud,"cancelHealth").getInt(null);menuRenderBefore=field(hud,"rendered").getInt(null);menu=new InventoryScreen(mc.player);mc.setScreen(menu);menuState=1;return false;
        }
        require(mc.screen==menu,"inventory unexpectedly closed");
        Class<?> ui=Class.forName("pvp.playerstats.PlayerStatsClient");
        if(menuState==1){
            var button=(Button)field(ui,"toggleButton").get(null);
            require(button!=null&&button.visible,"inventory 属性 button missing");
            if(!field(ui,"panelOpen").getBoolean(null))
                menu.mouseClicked(button.getX()+button.getWidth()/2d,button.getY()+button.getHeight()/2d,0);
            require(field(ui,"panelOpen").getBoolean(null),"real 属性 button did not open panel");
            Class<?> bridge=Class.forName("pvp.playerstats.PlayerStatsClient$CrownReadout");
            double[] vals=(double[])method(bridge,"read",LocalPlayer.class).invoke(null,mc.player);
            require(vals.length==4, "no server-synced crown state for inventory");
            double[] expected={.50,.15,.15,.40};for(int i=0;i<4;i++)require(Math.abs(vals[i]-expected[i])<.0001,"unexpected crown bonus: "+Arrays.toString(vals));
            var rows=(List<?>)method(ui,"buildRows",LocalPlayer.class,double[].class).invoke(null,mc.player,vals);
            String text=rows.toString();
            for(String label:List.of("王权物理增伤","王权基础减伤","王权吸血","王权基础移速"))
                require(text.contains(label),"missing displayed row "+label);
            String hp=String.format("%.1f / %.1f",mc.player.getHealth(),mc.player.getMaxHealth());
            require(text.contains(hp),"health does not match actual player: "+hp);
            System.out.println(PREFIX+"STATS ROWS PASS: actual HP="+hp+" bonuses="+Arrays.toString(vals));
            menuState=2;return false;
        }
        if(!photographed)return false;
        mc.player.closeContainer();menuState=3;return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drawn(ScreenEvent.Render.Post e){
        if(menuState!=2||photographed||e.getScreen()!=menu||++menuFrames<2)return;
        try{Class<?> hud=Class.forName("pvp.hud.client.BattlePanel");require(field(hud,"cancelHealth").getInt(null)>menuCancelBefore&&field(hud,"rendered").getInt(null)>menuRenderBefore,"menu compact vitals must replace native stacked hearts");System.out.println(PREFIX+"MENU VITALS PASS: native hearts canceled, real compact vitals retained");}catch(Exception ex){throw new RuntimeException(ex);}e.getGuiGraphics().flush();capture(Minecraft.getInstance(),"royal_inventory_attributes.png");
        photographed=true;System.out.println(PREFIX+"INVENTORY PASS: real open inventory panel rendered and captured");
    }
    private MotionStatsProbe(){}
}
