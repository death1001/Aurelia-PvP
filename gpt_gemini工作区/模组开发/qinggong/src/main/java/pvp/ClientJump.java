package pvp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static pvp.Qinggong.*;

@Mod.EventBusSubscriber(modid="qinggong",value=Dist.CLIENT)
public final class ClientJump {
    private static boolean down;
    private static LocalPlayer owner;
    private static int remaining;
    private static Profile arc;

    @SubscribeEvent public static void input(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START) return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        boolean pressed=mc.options.keyJump.isDown();
        boolean edge=pressed && !down;
        down=pressed;
        if(owner!=p){ owner=p; remaining=0; return; }
        if(edge && p!=null && mc.screen==null && !mc.isPaused() && !p.onGround() && !blocked(p))
            NET.sendToServer(new Request(p.getYRot()));
    }

    static void launch(Launch m){
        var p=Minecraft.getInstance().player;
        if(p==null || p!=owner || p.onGround() || blocked(p)) return;
        arc=profile(m.plus());
        remaining=arc.ticks();
        p.fallDistance=0;
        p.setDeltaMovement(velocity(m.yaw(),arc));
    }

    @SubscribeEvent public static void advance(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof LocalPlayer p) || p!=owner || remaining<=0) return;
        if(p.onGround() || p.horizontalCollision || p.verticalCollision || blocked(p)){
            remaining=0; return;
        }
        remaining--;
        var v=p.getDeltaMovement();
        double speed=v.horizontalDistance();
        // 补回本 tick 的部分水平损耗，不放大击退，不恢复已被碰撞消除的速度。
        if(speed<.001 || speed>=arc.speed()) return;
        double scale=Math.min(arc.retain()/AIR_DRAG,arc.speed()/speed);
        p.setDeltaMovement(v.x*scale,v.y,v.z*scale);
    }
}
