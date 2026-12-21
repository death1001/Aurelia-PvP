package pvp.spiderman.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import pvp.spiderman.SpidermanMod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 客户端本地渲染蜘蛛侠领域彩色圆形屏障粒子，零服务端粒子带宽开销。
 */
@Mod.EventBusSubscriber(modid = SpidermanMod.MODID, value = Dist.CLIENT)
public final class ClientDomainHandler {

    private static final DustParticleOptions[] COLORS = {
            new DustParticleOptions(new Vector3f(0.20f, 0.55f, 1.0f), 1.4f),
            new DustParticleOptions(new Vector3f(1.0f, 0.18f, 0.25f), 1.4f),
            new DustParticleOptions(new Vector3f(0.45f, 0.95f, 1.0f), 1.4f)
    };

    private static final class ClientDomain {
        float radius;
        int remaining;

        ClientDomain(float radius, int remaining) {
            this.radius = radius;
            this.remaining = remaining;
        }
    }

    private static final Map<Integer, ClientDomain> ACTIVE = new HashMap<>();
    private static int clientTick = 0;

    private ClientDomainHandler() {}

    public static void onSync(int ownerEntityId, float radius, int remainingTicks) {
        if (ownerEntityId < 0) {
            ACTIVE.clear();
            return;
        }
        if (remainingTicks <= 0) {
            ACTIVE.remove(ownerEntityId);
        } else {
            ACTIVE.put(ownerEntityId, new ClientDomain(radius, remainingTicks));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        if (ACTIVE.isEmpty()) return;

        clientTick++;
        boolean spawn = (clientTick % 3 == 0);
        Iterator<Map.Entry<Integer, ClientDomain>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, ClientDomain> entry = it.next();
            ClientDomain d = entry.getValue();
            d.remaining--;
            if (d.remaining <= 0) {
                it.remove();
                continue;
            }
            if (!spawn) continue;
            Entity owner = level.getEntity(entry.getKey());
            if (owner == null || owner.isRemoved()) continue;
            drawBarrier(level, owner.position(), d.radius);
        }
    }

    private static void drawBarrier(ClientLevel level, Vec3 c, double radius) {
        int points = 64;
        for (int i = 0; i < points; i++) {
            double ang = 2.0 * Math.PI * i / (double) points;
            double x = c.x + Math.cos(ang) * radius;
            double z = c.z + Math.sin(ang) * radius;
            for (int h = 0; h < 5; h++) {
                level.addParticle(COLORS[(i / 12 + h) % COLORS.length],
                        x, c.y + 0.2D + h * 0.8D, z, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE.clear();
    }
}
