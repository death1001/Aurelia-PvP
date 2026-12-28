package pvp.academy.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.UUID;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.academy.AcademyNet;

/** All client types and optional external symbols stay behind the physical client boundary. */
@Mod.EventBusSubscriber(modid="aureliaacademy",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class AcademyClient {
    private AcademyClient(){}
    private static final String PUFF="net.puffish.skillsmod.client.gui.SkillsScreen";
    private static final AcademyNet.View OFF=new AcademyNet.View("",0,"","",0,0,0);
    private static AcademyNet.View view=OFF;
    private static boolean sent, armed, rosterArmed, soloRosterHeld, sawSelection;
    private static int priorTarget, selectedWitness=-1;
    private static CameraType perspective;
    private static Screen baselineScreen, protectedTree;
    private static final String EPIC_EDITOR="yesman.epicfight.client.gui.screen.SkillEditScreen";
    private static long sharedTreePress;

    /** Read-only, client-thread API for the optional navigation HUD and rebinding display. */
    public static AcademyNet.View view(){return view;}
    public static Component bindingLabel(String mappingName){
        for(KeyMapping key : Minecraft.getInstance().options.keyMappings)
            if(key.getName().equals(mappingName)) return key.getTranslatedKeyMessage();
        return Component.translatable("key.keyboard.unknown");
    }
    public static void receive(AcademyNet.View v){
        boolean same=v.nonce()==view.nonce() && v.hall().equals(view.hall()) && v.step()==view.step() && v.expected().equals(view.expected());
        view=v;
        if(!v.active())soloRosterHeld=false;
        if(same)return;
        Minecraft mc=Minecraft.getInstance();
        sharedTreePress=0; sent=false; sawSelection=false; selectedWitness=-1;
        baselineScreen=mc.screen;
        if(v.active() && named(mc.screen,PUFF))protectedTree=mc.screen;
        perspective=mc.options.getCameraType();
        armed=!v.expects("combat_mode") || !Foreign.battle();
        priorTarget=v.expects("target_lock") ? Foreign.target(mc) : -1;
        rosterArmed=!mc.options.keyPlayerList.isDown();
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
        view=OFF; sharedTreePress=0; baselineScreen=null; protectedTree=null; soloRosterHeld=false; sawSelection=false; selectedWitness=-1;
    }
    @SubscribeEvent public static void key(InputEvent.Key e){
        if(e.getAction()==1)sharedPress(k->k.matches(e.getKey(),e.getScanCode()));
    }
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Post e){
        if(e.getAction()==1)sharedPress(k->k.matchesMouse(e.getButton()));
    }
    private static void sharedPress(Predicate<KeyMapping> match){
        if(!view.expects("skill_tree") || sent)return;
        Minecraft mc=Minecraft.getInstance();
        if(!live(mc) || (mc.screen!=null && (!named(mc.screen,EPIC_EDITOR) || mc.screen==baselineScreen)))return;
        KeyMapping puff=null, epic=null;
        for(KeyMapping k:mc.options.keyMappings){
            if(k.getName().equals("key.puffish_skills.open"))puff=k;
            if(k.getName().equals("key.epicfight.skill_gui"))epic=k;
        }
        if(puff!=null && epic!=null && !puff.isUnbound() && puff.getKey().equals(epic.getKey()) &&
           puff.getKeyModifier()==epic.getKeyModifier() && puff.getKeyModifier().isActive(KeyConflictContext.UNIVERSAL) && match.test(puff))
            sharedTreePress=System.nanoTime();
    }
    private static boolean named(Object o,String name){
        for(Class<?> c=o==null?null:o.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(name))return true;
        return false;
    }
    private static boolean live(Minecraft mc){return mc.player!=null && mc.level!=null && mc.getConnection()!=null && view.active();}
    private static void confirm(String id,int witness){
        if(!sent && view.expects(id)){sent=true; AcademyNet.report(id,view.nonce(),witness);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.getInstance();
        if(protectedTree!=null && protectedTree!=mc.screen)protectedTree=null;
        if(!live(mc))return;
        if(view.expects("skill_tree") && sharedTreePress!=0){
            if(System.nanoTime()-sharedTreePress>1_000_000_000L)sharedTreePress=0;
            else if(named(mc.screen,EPIC_EDITOR) && mc.screen!=baselineScreen){
                // Actual conflicting transition. Reuse Puffish's native K action, never award from the key.
                sharedTreePress=0; Foreign.openTree();
            }else if(mc.screen!=null)sharedTreePress=0;
        }
        if(!mc.options.keyPlayerList.isDown()){rosterArmed=true;soloRosterHeld=false;}
        if(baselineScreen!=null && mc.screen!=baselineScreen)baselineScreen=null;
        if(sent || mc.screen!=null || mc.isPaused()){
            sawSelection=false;selectedWitness=-1;
            return;
        }
        switch(view.expected()){
            case "camera" -> {if(mc.options.getCameraType()!=perspective)confirm("camera",-1);}
            case "combat_mode" -> {boolean now=Foreign.battle(); if(!now)armed=true; else if(armed)confirm("combat_mode",-1);}
            case "target_lock" -> {
                int now=Foreign.target(mc);
                if(now!=-1 && now!=priorTarget)AcademyNet.report("target_lock",view.nonce(),now);
                priorTarget=now; // if another player's dummy was rejected, retargeting the right one can still succeed
            }
            case "class_target_cancel","class_target_release" -> selector(mc);
        }
    }
    private static void selector(Minecraft mc){
        Foreign.Selection sel=Foreign.selection(); if(sel==null){sawSelection=false;selectedWitness=-1;return;}
        if(sel.slot==2){
            // The actual R slot is open. Renders an empty list too, but require real populated native candidates.
            sawSelection=sel.uuid!=null && !sel.canceled && sel.populated;
            selectedWitness=-1;
            if(sawSelection && view.expects("class_target_release")){
                for(Entity ent:mc.level.entitiesForRendering())if(ent.getUUID().equals(sel.uuid)){
                    selectedWitness=ent.getId(); break;
                }
            }
        }else{
            if(sawSelection && sel.slot==-1){
                if(sel.canceled)confirm("class_target_cancel",-1);
                else if(view.expects("class_target_release") && selectedWitness!=-1)
                    AcademyNet.report("class_selector_released",view.nonce(),selectedWitness);
            }
            sawSelection=false;selectedWitness=-1;
        }
    }
    /** Post-render, not merely ScreenEvent.Opening (which another mod may cancel/replace). */
    @SubscribeEvent public static void screen(ScreenEvent.Render.Post e){
        Minecraft mc=Minecraft.getInstance(); Screen s=e.getScreen();
        boolean tree=named(s,PUFF);
        if(tree && view.active())protectedTree=s;
        if(tree && s==protectedTree){
            e.getGuiGraphics().drawString(mc.font,"学院只读预览 · 可拖动、缩放，Esc 返回",6,6,0xffd8eced,true);
        }
        if(!live(mc)||sent || s!=mc.screen || s==baselineScreen)return;
        switch(view.expected()){
            case "skill_tree" -> {if(tree)confirm("skill_tree",-1);}
            case "loot_inventory" -> {if(s instanceof InventoryScreen || s instanceof CreativeModeInventoryScreen)confirm("loot_inventory",-1);}
            case "team_map" -> {if(Foreign.bigMap(s))confirm("team_map",-1);}
        }
    }
    /** This installed Puffish 0.19.2 sends both SkillClickOutPacket and BuyPointOutPacket only on release.
        Press/drag handles pan/category tabs and scroll handles zoom. Keyboard only closes or navigates the screen. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void readOnly(ScreenEvent.MouseButtonReleased.Pre e){
        if((view.active() || e.getScreen()==protectedTree) && named(e.getScreen(),PUFF)){
            protectedTree=e.getScreen(); e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void roster(RenderGuiOverlayEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(!live(mc) || !view.hall().equals("team") || mc.screen!=null || mc.options.hideGui || !rosterArmed ||
           (!view.expects("team_roster") && !soloRosterHeld) || !mc.options.keyPlayerList.isDown() ||
           !e.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_LIST.id()))return;
        var board=mc.level.getScoreboard();
        var objective=board.getDisplayObjective(0);
        // Exact 47.4.10 ForgeGui.renderPlayerList predicate. In solo vanilla suppresses the roster;
        // render the identical real player list here, only while this lesson's actual binding is held.
        boolean renderedNatively=!mc.isLocalServer() || mc.player.connection.getOnlinePlayers().size()>1 || objective!=null;
        if(!renderedNatively){
            soloRosterHeld=true;
            mc.gui.getTabList().render(e.getGuiGraphics(),mc.getWindow().getGuiScaledWidth(),board,objective);
        }
        confirm("team_roster",-1);
    }

    /** Optional class names are verified against installed jars. Missing integration never substitutes key presses. */
    private static final class Foreign {
        static Method method(String cls,String name,Class<?>... args) {
            try{return Class.forName(cls,false,AcademyClient.class.getClassLoader()).getMethod(name,args);}
            catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return null;}
        }
        static Field field(String cls,String name){
            try{Field f=Class.forName(cls,false,AcademyClient.class.getClassLoader()).getDeclaredField(name);
                return f.trySetAccessible()?f:null;
            }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return null;}
        }
        static final String ENGINE="yesman.epicfight.client.ClientEngine", PATCH="yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch";
        static final Method ENGINE_GET=method(ENGINE,"getInstance"), PATCH_GET=method(ENGINE,"getPlayerPatch"),
            BATTLE=method(PATCH,"isEpicFightMode"), LOCK=method(PATCH,"isTargetLockedOn"), TARGET=method(PATCH,"getTarget"),
            MAP_GUI=method("dev.ftb.mods.ftblibrary.ui.ScreenWrapper","getGui");
        static final String PUFF_MOD="net.puffish.skillsmod.client.SkillsClientMod";
        static final Method PUFF_GET=method(PUFF_MOD,"getInstance"), PUFF_OPEN=method(PUFF_MOD,"openScreen",Optional.class);
        static void openTree(){
            Object mod=invoke(PUFF_GET,null); if(mod==null || PUFF_OPEN==null)return;
            try{PUFF_OPEN.invoke(mod,Optional.empty());}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        }
        static final String SKILLS="pvp.classskills.ClassSkillsClient";
        static final Field SLOT=field(SKILLS,"selectingSlot"), CANCELED=field(SKILLS,"selectionCanceled"),
            CHOSEN=field(SKILLS,"selectedUuid"), LIST=field(SKILLS,"targetCandidates");
        static Object invoke(Method method,Object receiver){try{return method==null?null:method.invoke(receiver);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}}
        static Object patch(){Object engine=invoke(ENGINE_GET,null);return engine==null?null:invoke(PATCH_GET,engine);}
        static boolean battle(){Object p=patch(); return p!=null && Boolean.TRUE.equals(invoke(BATTLE,p));}
        static int target(Minecraft mc){
            Object p=patch(); if(p==null || !Boolean.TRUE.equals(invoke(LOCK,p)))return -1;
            return invoke(TARGET,p) instanceof LivingEntity e && e.level()==mc.level && e.isAlive() ? e.getId():-1;
        }
        static boolean bigMap(Screen s){return named(s,"dev.ftb.mods.ftblibrary.ui.ScreenWrapper") &&
            named(invoke(MAP_GUI,s),"dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen");}
        record Selection(int slot, boolean canceled, UUID uuid,boolean populated){}
        static Selection selection(){
            if(SLOT==null || CANCELED==null || CHOSEN==null || LIST==null)return null;
            try{return new Selection(SLOT.getInt(null),CANCELED.getBoolean(null),(UUID)CHOSEN.get(null),
                                     LIST.get(null) instanceof Collection<?> list && !list.isEmpty());}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
        }
    }
}