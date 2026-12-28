package pvp.academy.qa;

import java.lang.reflect.Method;
import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import pvp.academy.client.AcademyClient;
import yesman.epicfight.api.client.camera.EpicFightCameraAPI;
import yesman.epicfight.client.ClientEngine;

/**
 * Opt-in client/server acceptance pilot, never distributed. Single integrated-server owner only.
 * Setup may move/orient the fixture to an empty square near its own trainer (not a lesson outcome).
 * Inputs go through the real Minecraft keyboard / mouse callbacks; tracking and progression
 * are the unchanged production code. Does not set health, cooldowns, target or academy proof.
 * Not an OS keyboard / human play test. Run with arena and native plugin set mounted.
 */
public final class CombatPilot {
    private CombatPilot(){}
    static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final Set<String> TASKS=Set.of("combat_mode","hit","guard","dodge1","dodge2","target_lock",
        "weapon_z","weapon_x","weapon_c","skill_tree","class_v","class_b","class_target_cancel","class_target_release");
    public static boolean handles(String s){return TASKS.contains(s);}
    private static final Set<String> held=new LinkedHashSet<>();
    private static String clientStep="",serverStep="";
    private static int frame,serverTicks,activeFrames;
    private static boolean inPosition;
    private static int selectorAge;
    private static LivingEntity getBot(ServerPlayer p){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(22,5,22),
            x->x.isAlive()&&x.getTags().contains("academy.owner."+p.getUUID())).stream().findFirst().orElse(null);
    }
    static LivingEntity clientBot(Minecraft mc){
        if(mc.player==null||mc.level==null)return null;
        // Ordinary command tags are server-only. Use the tracked entity UUID, not a translated name.
        for(var e:mc.level.entitiesForRendering())if(e instanceof LivingEntity l&&l.isAlive()&&e.getUUID().equals(botId))return l;
        return null;
    }
    static volatile UUID botId;
    private static void orient(Minecraft m,LivingEntity b,String step){
        var p=m.player;
        var v=b.getBoundingBox().getCenter().subtract(p.getEyePosition());if(v.lengthSqr()<.01)return;
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z)),pitch=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));
        // Face the incoming attack while looking beside the villager to use the shield, not trade.
        if("guard".equals(step))yaw+=24;
        if("target_lock".equals(step)){p.yRotO=yaw;p.xRotO=pitch;}
        p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(yaw);
        EpicFightCameraAPI.getInstance().setCameraRotations(pitch,yaw,true);
    }
    private static boolean pose(ServerPlayer p,LivingEntity t,String step){
        var w=p.serverLevel();double r="target_lock".equals(step)?(serverTicks>160?6:serverTicks>80?4.5:3):step.startsWith("weapon_")?3.15:2.15;
        for(int i=0;i<8;i++){
            double a=(i+("target_lock".equals(step)?serverTicks/80:0))*Math.PI/4, x=t.getX()+r*Math.sin(a), y=t.getY(),z=t.getZ()+r*Math.cos(a);
            var feet=BlockPos.containing(x,y-.1,z);
            AABB box=p.getBoundingBox().move(x-p.getX(),y-p.getY(),z-p.getZ());
            if(!w.hasChunkAt(feet)||w.getBlockState(feet).getCollisionShape(w,feet).isEmpty()||!w.noCollision(p,box))continue;
            float yaw=(float)Math.toDegrees(Math.atan2(x-t.getX(),t.getZ()-z));
            p.connection.teleport(x,y,z,yaw,8);return true;
        }
        return false;
    }
    public static void server(ServerPlayer p,String expected,int age){
        if(p==null||p.server==null||!p.server.isSingleplayer()||!p.getScoreboardName().equals("VfxTester"))return;
        if(!expected.equals(serverStep)){serverStep=expected;serverTicks=0;inPosition=false;botId=null;}
        if(!handles(expected))return;
        serverTicks++;var b=getBot(p);
        if(b!=null){
            botId=b.getUUID();
            if((!inPosition && serverTicks>=2 || expected.equals("target_lock") && serverTicks%80==1) && !"combat_mode".equals(expected) && !"skill_tree".equals(expected)
                && !expected.startsWith("dodge"))inPosition=pose(p,b,expected);
        }
        if(serverTicks==1||serverTicks%50==0)LOG.info("ACADEMY_COMBAT_PILOT_SERVER step={} age={} bot={} position={} gap={} health={} using={} successful-dodge-count={}",
            expected,serverTicks,botId,p.blockPosition(),b==null?-1:p.distanceTo(b),b==null?-1:b.getHealth(),
            p.isUsingItem(),p.getPersistentData().getLong("AureliaAfterstepCastCount"));
    }

    static KeyMapping mapping(String name){
        for(var k:Minecraft.getInstance().options.keyMappings)if(name.equals(k.getName()))return k;
        throw new IllegalStateException("missing actual key mapping "+name);
    }
    private static Method mouse(String srg,String official,Class<?>...args) {
        for(String n:new String[]{srg,official})try{
            var m=MouseHandler.class.getDeclaredMethod(n,args);m.setAccessible(true);return m;
        }catch(NoSuchMethodException ignored){}
        throw new IllegalStateException("Minecraft 1.20.1 mouse callback missing: "+official);
    }
    private static final Method BUTTON=mouse("m_91530_","onPress",long.class,int.class,int.class,int.class),
        WHEEL=mouse("m_91526_","onScroll",long.class,double.class,double.class);
    private static void mouseButton(int code,int action){
        var m=Minecraft.getInstance();try{BUTTON.invoke(m.mouseHandler,m.getWindow().getWindow(),code,action,0);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException("mouse callback",ex);}
    }
    private static void wheel(){
        var m=Minecraft.getInstance();try{WHEEL.invoke(m.mouseHandler,m.getWindow().getWindow(),0d,1d);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException("wheel callback",ex);}
    }
    static void press(String name,boolean down){
        if(down?!held.add(name):!held.remove(name))return;
        var k=mapping(name);var key=k.getKey();int code=key.getValue(),action=down?GLFW.GLFW_PRESS:GLFW.GLFW_RELEASE;
        if(k.isUnbound())throw new IllegalStateException("required key unbound "+name);
        var m=Minecraft.getInstance();
        if(key.getType()==InputConstants.Type.KEYSYM)m.keyboardHandler.keyPress(m.getWindow().getWindow(),code,GLFW.glfwGetKeyScancode(code),action,0);
        else if(key.getType()==InputConstants.Type.MOUSE)mouseButton(code,action);
        else throw new IllegalStateException("scan-code-only mapping not exercised: "+name);
        if(down)LOG.info("ACADEMY_COMBAT_NATIVE_INPUT {} {} step={} frame={}",name,key.getName(),clientStep,frame);
    }
    static void tap(String name,int f,int at){if(f==at)press(name,true);if(f==at+2)press(name,false);}
    public static void release(){for(String s:List.copyOf(held))press(s,false);}
    private static Object field(String id){
        try{var f=Class.forName("pvp.classskills.ClassSkillsClient").getDeclaredField(id);f.setAccessible(true);return f.get(null);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException("observing native selector",ex);}
    }

    public static void client(String expected,int age){
        Minecraft m=Minecraft.getInstance();
        if(m.player==null||m.level==null||m.getSingleplayerServer()==null||!"VfxTester".equals(m.player.getScoreboardName()))return;
        if(!expected.equals(clientStep)){
            release();clientStep=expected;frame=activeFrames=selectorAge=0;
        }
        if(!handles(expected))return;
        frame++;
        // Snapshot can arrive before the client has rendered the fresh location. Don't drive stale steps.
        if(!AcademyClient.view().expects(expected))return;
        activeFrames++;
        int f=activeFrames;var b=clientBot(m);
        if(b!=null&&!expected.startsWith("dodge"))orient(m,b,expected);
        if(f==1||f%50==0)LOG.info("ACADEMY_COMBAT_PILOT_CLIENT step={} tick={} bot={} mode={} focus={} screen={}",expected,f,b!=null,
            ClientEngine.getInstance().getPlayerPatch()!=null&&ClientEngine.getInstance().getPlayerPatch().isEpicFightMode(),
            m.isWindowActive(),m.screen==null?"game":m.screen.getClass().getName());
        if(m.screen!=null){
            // Close after the rendered screen has been observable, even when the screen pauses the world.
            if(!"skill_tree".equals(expected)||f%14==0){m.screen.onClose();}
            return;
        }
        switch(expected){
            case "combat_mode" -> tap("key.epicfight.switch_mode",f%32,11);
            case "hit" -> {
                if(b!=null)tap("key.attack",f%28,13);
                if(f==84 && ClientEngine.getInstance().getPlayerPatch().isEpicFightMode())press("key.epicfight.switch_mode",true);
                if(f==86)press("key.epicfight.switch_mode",false);
            }
            case "guard" -> {
                // Vanilla shield is supplied by the tutorial; toggle out through N if necessary.
                if(f==5 && ClientEngine.getInstance().getPlayerPatch().isEpicFightMode())press("key.epicfight.switch_mode",true);
                if(f==7)press("key.epicfight.switch_mode",false);
                int t=f%60;
                if(t==14)m.player.connection.sendCommand("academy practice");
                if(t==17)press("key.use",true);if(t==53)press("key.use",false);
            }
            case "dodge1","dodge2" -> {
                // Side input once only; different directions keep the real student within its hall.
                String dir=expected.equals("dodge1")?"key.left":"key.right";int t=f%35;
                if(t==7)press(dir,true);tap("key.epicfight.dodge",t,9);if(t==13)press(dir,false);
            }
            case "target_lock" -> {
                if(f==6&&!ClientEngine.getInstance().getPlayerPatch().isEpicFightMode())press("key.epicfight.switch_mode",true);
                if(f==8)press("key.epicfight.switch_mode",false);
                // Use a clear first-person aiming fixture. With Epic Fight's lock already correct,
                // preserve it for the real academy client observation instead of toggling it off.
                var cam=EpicFightCameraAPI.getInstance();
                if(!m.options.getCameraType().isFirstPerson())m.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                if(b!=null){
                    var focus=cam.getFocusingEntity();
                    boolean correct=cam.isLockingOnTarget()&&b==focus;
                    // The objective requires a fresh lock even if the player entered already locked.
                    if(f==12&&cam.isLockingOnTarget())press("key.epicfight.lock_on",true);
                    if(f==14)press("key.epicfight.lock_on",false);
                    if(!correct && f%36==22)press("key.epicfight.lock_on",true);
                    if(f%36==24)press("key.epicfight.lock_on",false);
                    if(f%36==20||f%36==25){
                        var camera=m.gameRenderer.getMainCamera();
                        LOG.info("ACADEMY_LOCK_OBS age={} bound={} down={} locked={} actual={} expected={} cameraPos={} cameraRot=({}, {}) eyeLOS={} canAttack={} crosshair={}",
                          f,mapping("key.epicfight.lock_on").getKey().getName(),mapping("key.epicfight.lock_on").isDown(),
                          cam.isLockingOnTarget(),focus==null?"none":focus.getUUID(),b.getUUID(),camera.getPosition(),
                          camera.getYRot(),camera.getXRot(),m.player.hasLineOfSight(b),m.player.canAttack(b),cam.getCrosshairHitResult());
                    }
                }
            }
            case "weapon_z","weapon_x","weapon_c" -> {
                String k=expected.endsWith("z")?"sweep":expected.endsWith("x")?"rush":"dragon";
                if(b!=null)tap("key.guandao."+k,f%32,18);
            }
            case "skill_tree" -> tap("key.puffish_skills.open",f%38,13);
            case "class_v","class_b" -> {if(b!=null)tap("key.classskills.slot_"+(expected.endsWith("v")?"1":"2"),f%25,10);}
            case "class_target_cancel","class_target_release" -> {
                int t=f%75;if(t==9)press("key.classskills.slot_3",true);
                if(((Integer)field("selectingSlot"))==2 && b!=null && b.getUUID().equals(field("selectedUuid"))){
                    selectorAge++;
                    if(selectorAge==6)wheel();
                    if(selectorAge==11){
                        if(expected.endsWith("cancel")){mouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT,GLFW.GLFW_PRESS);mouseButton(GLFW.GLFW_MOUSE_BUTTON_RIGHT,GLFW.GLFW_RELEASE);}
                        else press("key.classskills.slot_3",false);
                    }
                }
                if(t==55){press("key.classskills.slot_3",false);selectorAge=0;}
            }
        }
    }
}
