package arcane.client;

import arcane.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;
import static arcane.S2CCablePacket.State.*;

@Mod.EventBusSubscriber(modid=Arcane.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GrappleClient {
    static final Map<Integer,Cable> cables=new HashMap<>();
    static final class Cable {
        final S2CCablePacket data;
        final Vec3 from;
        final int tick;
        Cable(S2CCablePacket p,Cable old){
            data=p;tick=clock;
            from=old!=null&&old.data.hook()==p.hook()&&p.state()==EXTENDING?old.data.point():p.point();
        }
        Vec3 tip(float partial){return from.lerp(data.point(),Math.min(1,clock-tick+partial));}
    }
    private static final Minecraft mc=Minecraft.getInstance();
    private static Object world;
    private static int clock,lastPull=-10;
    private static boolean held;
    private static final DustParticleOptions dust=new DustParticleOptions(new Vector3f(.07f,.9f,1),.79f);
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(Arcane.HOOK.get(),HookRenderer::new);
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            Arcane.receive=GrappleClient::packet;
            ItemProperties.register(Arcane.GUN.get(),Arcane.id("deployed"),(stack,level,entity,seed)->{
                if(entity==null)return 0;
                var c=cables.get(entity.getId());
                return c!=null&&stack==entity.getItemInHand(c.data.off()?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND)?1:0;
            });
            var b=MinecraftForge.EVENT_BUS;
            b.addListener(EventPriority.HIGHEST,GrappleClient::click);
            b.addListener(EventPriority.HIGHEST,GrappleClient::block);
            b.addListener(EventPriority.HIGHEST,GrappleClient::attack);
            b.addListener(GrappleClient::empty);
            b.addListener(GrappleClient::tick);
            b.addListener(GrappleClient::hud);
            b.addListener(HookRenderer::fallback);
        });
    }
    private static void reset(){
        if(world!=mc.level){world=mc.level;cables.clear();held=false;}
    }
    private static void packet(S2CCablePacket p){
        reset();
        if(p.state()==IDLE)cables.remove(p.owner());
        else cables.put(p.owner(),new Cable(p,cables.get(p.owner())));
    }
    private static boolean main(){return mc.player!=null&&mc.player.getMainHandItem().is(Arcane.GUN.get());}
    private static boolean pull(){
        if(!main())return false;
        var c=cables.get(mc.player.getId());
        if(c==null||c.data.state()==EXTENDING)return false;
        if(c.data.state()==LATCHED&&lastPull!=clock){
            lastPull=clock;
            Arcane.NET.sendToServer(new C2SGrapplePullPacket(c.data.hook()));
        }
        return true;
    }
    private static void click(InputEvent.InteractionKeyMappingTriggered e){
        if(mc.player==null||mc.player.isSpectator())return;
        if(e.isAttack()&&pull()){e.setCanceled(true);e.setSwingHand(false);}
        if(e.isUseItem()&&(main()||mc.player.getOffhandItem().is(Arcane.GUN.get()))){
            boolean off=!main();
            if(off&&e.getHand()==InteractionHand.MAIN_HAND)return;
            e.setCanceled(true);
            e.setSwingHand(false);
            if(!held){
                held=true;
                if(!mc.player.getCooldowns().isOnCooldown(Arcane.GUN.get())){
                    Arcane.NET.sendToServer(new Arcane.Toggle(off));
                    mc.player.swing(off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
                }
            }
        }
    }
    private static void block(PlayerInteractEvent.LeftClickBlock e){
        if(e.getEntity().level().isClientSide&&e.getEntity()==mc.player&&pull())e.setCanceled(true);
    }
    private static void attack(AttackEntityEvent e){
        if(e.getEntity().level().isClientSide&&e.getEntity()==mc.player&&pull())e.setCanceled(true);
    }
    private static void empty(PlayerInteractEvent.LeftClickEmpty e){if(e.getEntity()==mc.player)pull();}
    private static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||mc.isPaused())return;
        reset();
        clock++;
        if(!mc.options.keyUse.isDown())held=false;
        if(mc.level==null)return;
        cables.values().removeIf(c->clock-c.tick>45);
        for(var c:cables.values()){
            if(c.data.state()!=PULLING)continue;
            Entity owner=mc.level.getEntity(c.data.owner());
            if(owner==null)continue;
            for(int i=0;i<4;i++){
                Vec3 v=owner.getEyePosition().lerp(c.data.point(),mc.level.random.nextDouble());
                mc.level.addParticle(dust,v.x,v.y,v.z,0,.04,0);
            }
            Vec3 v=owner.position().add(0,.8,0);
            mc.level.addParticle(ParticleTypes.CLOUD,v.x,v.y,v.z,0,.01,0);
        }
    }
    private static void hud(RenderGuiEvent.Post e){
        if(mc.player==null||mc.options.hideGui)return;
        var c=cables.get(mc.player.getId());
        var g=e.getGuiGraphics();
        Component message;
        if(c!=null)message=Component.translatable("arcanegrapple."+c.data.state().name().toLowerCase(Locale.ROOT),
            Math.round(mc.player.getEyePosition().distanceTo(c.data.point())));
        else if(main())message=Component.translatable(mc.player.getCooldowns().isOnCooldown(Arcane.GUN.get())?
            "arcanegrapple.cooldown":"arcanegrapple.idle");
        else return;
        g.drawCenteredString(mc.font,message,g.guiWidth()/2,g.guiHeight()/2+19,0xff89faff);
    }
}