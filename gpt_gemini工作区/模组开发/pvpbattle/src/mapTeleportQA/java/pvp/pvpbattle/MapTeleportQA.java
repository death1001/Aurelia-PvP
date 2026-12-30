package pvp.pvpbattle;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.gui.*;
import dev.ftb.mods.ftbchunks.client.map.*;
import dev.ftb.mods.ftbchunks.client.mapicon.WaypointMapIcon;
import dev.ftb.mods.ftbchunks.net.TeleportFromMapPacket;
import dev.ftb.mods.ftblibrary.ui.*;
import dev.ftb.mods.ftblibrary.ui.input.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import java.lang.reflect.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID,value=Dist.CLIENT)
public final class MapTeleportQA {
    private static final String OUT=System.getProperty("taotie.vfx.capture","");
    private static int tick,count;
    private static volatile boolean done;
    private static volatile Runnable client;
    private static volatile String shot;
    private static List<String> iconOff,editorOff;
    private static WaypointImpl wp;
    private static final BlockPos DEST=new BlockPos(22,82,8);
    private static void ck(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("[MAPTP_PASS] "+(++count)+" "+s);}
    private static void finish(Throwable ex){if(done)return;done=true;if(ex!=null){System.out.println("[MAPTP_FAIL] "+ex);ex.printStackTrace();}else System.out.println("[MAPTP_COMPLETE] "+count);Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    private static LargeMapScreen openMap(){
        Minecraft mc=Minecraft.getInstance();mc.setScreen(null);FTBChunksClient.INSTANCE.keyPressed(mc,77,0,1,0);
        ck(mc.screen instanceof ScreenWrapper w&&w.getGui() instanceof LargeMapScreen,"native M opens");
        return (LargeMapScreen)((ScreenWrapper)mc.screen).getGui();
    }
    private static List<String> menu(BaseScreen screen)throws Exception{
        var mm=screen.getContextMenu().orElseThrow();Field f=ContextMenu.class.getDeclaredField("items");f.setAccessible(true);
        var items=(List<ContextMenuItem>)f.get(mm);return items.stream().map(i->i.getTitle().getContents() instanceof TranslatableContents tr?tr.getKey():i.getTitle().getString()).toList();
    }
    private static List<String> iconMenu()throws Exception{
        LargeMapScreen map=openMap();var m=WaypointMapIcon.class.getDeclaredMethod("openWPContextMenu",LargeMapScreen.class);m.setAccessible(true);m.invoke(new WaypointMapIcon(wp),map);return menu(map);
    }
    private static Widget row(Panel p){
        for(Widget w:p.getWidgets()){if(w.getClass().getName().endsWith("WaypointEditorScreen$RowPanel"))return w;
            if(w instanceof Panel down){Widget r=row(down);if(r!=null)return r;}}
        return null;
    }
    private static List<String> editorMenu()throws Exception{
        Minecraft.getInstance().setScreen(null);var e=new WaypointEditorScreen();e.openGui();
        Widget r=row(e);if(r==null)throw new AssertionError("editor row absent");var over=Widget.class.getDeclaredField("isMouseOver");over.setAccessible(true);over.setBoolean(r,true);
        ck(r.mousePressed(MouseButton.RIGHT),"native waypoint editor right click opens");return menu(e);
    }
    private static boolean hasTp(List<String> l){return l.contains("ftbchunks.gui.teleport");}
    private static void raw(BlockPos p,boolean unknown){new TeleportFromMapPacket(p,unknown,Level.OVERWORLD).sendToServer();}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent ev){
        if(done||OUT.isBlank()||ev.phase!=TickEvent.Phase.END||ev.getServer().getPlayerCount()==0)return;
        var s=ev.getServer();var p=s.getPlayerList().getPlayers().get(0);
        try{switch(++tick){
            case 10->{ck(FMLPaths.CONFIGDIR.get().toString().contains(".work"),"isolated only");ck(!MapTeleportPolicy.serverAllowed(),"default server policy false");
                s.getPlayerList().op(p.getGameProfile());ck(p.hasPermissions(2),"real integrated server OP");
                p.teleportTo(s.overworld(),.5,81,.5,0,0);}
            case 45->client=()->{try{var mc=Minecraft.getInstance();ck(mc.player.hasPermissions(2),"client OP synced");ck(!MapTeleportClient.allowed(),"default private policy received");
                openMap();var manager=MapManager.getInstance().orElseThrow().getDimension(Level.OVERWORLD).getWaypointManager();
                wp=(WaypointImpl)manager.addWaypointAt(new BlockPos(10,81,9),"QA-Waypoint");ck(manager.getAllWaypoints().contains(wp),"native manual waypoint created");
                iconOff=iconMenu();ck(!hasTp(iconOff)&&iconOff.size()>2,"map icon context keeps other actions but no teleport");shot="01-map-menu.png";
                }catch(Exception e){throw new RuntimeException(e);}};
            case 65->client=()->{try{editorOff=editorMenu();ck(!hasTp(editorOff)&&editorOff.size()>2,"waypoint editor context no teleport");shot="02-editor-menu.png";}catch(Exception e){throw new RuntimeException(e);}};
            case 80->client=()->{var mc=Minecraft.getInstance();var map=openMap();ck(map.keyPressed(new Key(84,0,0))&&mc.screen instanceof ScreenWrapper w&&w.getGui()==map,"T consumed, M stays open");ck(new WaypointMapIcon(wp).onKeyPressed(map,new Key(84,0,0))&&mc.screen instanceof ScreenWrapper w2&&w2.getGui()==map,"hovered icon T consumed, map stays open");mc.setScreen(null);raw(DEST,false);raw(new BlockPos(-20,82,-8),true);};
            case 100->{ck(Math.abs(p.getX()-.5)<1&&Math.abs(p.getZ()-.5)<1,"real forged known-Y and unknown-Y packets both blocked for OP");
                s.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"tp @s 12 82 12");ck(Math.abs(p.getX()-12)<1&&Math.abs(p.getZ()-12)<1,"vanilla OP tp unaffected");
                PvpBattleConfig.ALLOW_MAP_TELEPORT.set(true);}
            case 115->client=()->{try{ck(MapTeleportClient.allowed(),"server config opt-in synchronized");
                var i=iconMenu();var j=editorMenu();ck(hasTp(i)&&hasTp(j),"native menu teleport restored when explicitly enabled");
                var ii=new ArrayList<>(i);ii.remove("ftbchunks.gui.teleport");var jj=new ArrayList<>(j);jj.remove("ftbchunks.gui.teleport");
                ck(ii.equals(iconOff)&&jj.equals(editorOff),"all other menu items unchanged incl available sharing");
                Minecraft.getInstance().setScreen(null);raw(DEST,false);}catch(Exception ex){throw new RuntimeException(ex);}};
            case 140->{ck(Math.abs(p.getX()-22.5)<1&&Math.abs(p.getZ()-8.5)<1,"positive control: OP raw packet really reaches original handler if opt-in");
                PvpBattleConfig.ALLOW_MAP_TELEPORT.set(false);}
            case 155->client=()->{ck(!MapTeleportClient.allowed(),"disable config resynchronized");raw(new BlockPos(34,82,34),false);};
            case 175->{ck(Math.abs(p.getX()-22.5)<1&&Math.abs(p.getZ()-8.5)<1,"raw OP denied again");
                p.teleportTo(s.overworld(),32.5,82,32.5,0,0);ck(Math.abs(p.getX()-32.5)<1&&Math.abs(p.getZ()-32.5)<1,"direct server game teleport unchanged");
                ck(!MapTeleportPolicy.serverAllowed(),"final policy off");finish(null);}
            default->{if(tick>250)throw new AssertionError("timeout");}
        }}catch(Throwable ex){finish(ex);}
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent ev){if(done||ev.phase!=TickEvent.Phase.END)return;
        try{Runnable r=client;if(r!=null){client=null;r.run();}String f=shot;if(f!=null){shot=null;Screenshot.grab(new java.io.File(OUT),f,Minecraft.getInstance().getMainRenderTarget(),msg->{});}}
        catch(Throwable ex){finish(ex);} }
}