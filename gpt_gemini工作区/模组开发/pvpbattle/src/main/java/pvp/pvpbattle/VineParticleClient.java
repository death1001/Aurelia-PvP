package pvp.pvpbattle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Loaded only by physical clients; the synthetic violet vine always uses full bright light. */
@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class VineParticleClient {
    private VineParticleClient() {}
    @SubscribeEvent public static void register(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(VineParticles.VINE.get(), Factory::new);
    }
    private record Factory(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z,
                                       double dx, double dy, double dz) {
            Glow last=null;
            for (int arm=0;arm<2;arm++) for (int i=0;i<10;i++) {
                double u=i/9.0,a=dz+arm*Math.PI+u*2.35*Math.PI;
                Glow v=new Glow(world,x+dx*Math.cos(a),y+0.06+u*dy*0.90,z+dx*Math.sin(a));
                v.pickSprite(sprites);
                if (last != null) net.minecraft.client.Minecraft.getInstance().particleEngine.add(last);
                last=v;
            }
            return last;
        }
    }
    private static final class Glow extends TextureSheetParticle {
        Glow(ClientLevel world,double x,double y,double z) {
            super(world,x,y,z);
            hasPhysics=false; lifetime=7; quadSize=0.077F; setColor(0.77F,0.28F,1.0F);
        }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override public int getLightColor(float tick) { return 0xF000F0; }
        @Override public void tick() { super.tick(); alpha=Math.max(0F,1F-(float)age/lifetime); }
    }
}
