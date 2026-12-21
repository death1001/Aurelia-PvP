package pvp.witherstorm;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

final class StormAura extends AbstractTickableSoundInstance {
    private static final Map<UUID,StormAura> active=new HashMap<>();
    private final Player caster;
    private final long start;
    private final ArrayDeque<Vec3> trail=new ArrayDeque<>();

    private StormAura(Player p) {
        super(StormSounds.LOOP.get(),SoundSource.PLAYERS,RandomSource.create());
        caster=p;
        start=p.level().getGameTime();
        looping=true;
        volume=.5f;
        updatePosition();
    }

    static void open(UUID owner) {
        clear(owner);
        Minecraft mc=Minecraft.getInstance();
        Player p=mc.level.getPlayerByUUID(owner);
        if (p==null) return;
        var aura=new StormAura(p);
        active.put(owner,aura);
        mc.getSoundManager().play(aura);
    }
    static void clear(UUID id) {
        StormAura aura=active.remove(id);
        if (aura!=null) aura.stop();
    }
    static void reset() {
        active.values().forEach(a->a.stop());
        active.clear();
    }
    static boolean any() { return !active.isEmpty(); }
    static double age(UUID id) {
        StormAura a=active.get(id);
        return a==null?-1:a.caster.level().getGameTime()-a.start;
    }
    private void updatePosition() {
        x=caster.getX(); y=caster.getY()+1; z=caster.getZ();
    }
    @Override public void tick() { updatePosition(); }

    // Keep visual lifetime independent of muted sounds.
    static void update() {
        active.values().removeIf(a->{
            Player p=a.caster;
            if (!p.isAlive() || p.isRemoved() || p.level().getGameTime()-a.start>=StormSkills.DURATION) {
                a.stop();
                return true;
            }
            if (a.trail.size()>=6) a.trail.removeLast();
            a.trail.addFirst(p.position());
            return false;
        });
    }
    static void render(StormDraw d,double time,float partial,boolean first) {
        for (var a:active.values()) {
            Player p=a.caster;
            if (first && p==Minecraft.getInstance().player || !d.near(p.position()) || p.isInvisible()) continue;
            d.local=false;
            double age=time-a.start;
            Vec3 feet=p.getPosition(partial);
            Vec3 back=StormDraw.radial(toRadians(p.yBodyRot)+PI/2,-1);
            // Body yaw zero faces +Z. Keep the disc behind the shoulders.
            Vec3 core=feet.add(0,1.75,0).add(back.scale(1.22));
            double size=min(1,max(.01,age/7))*(1+.045*sin(age*1.25));
            d.ring(0,core,2.5*size,age*.04,1,0x9d36fa,.68);
            d.ring(1,core,1.86*size,-age*.084,1,0xf19aff,.75);
            d.ring(5,core,1.55*size,age*.31,1,0xc050ff,1);
            d.ring(4,core,.78*size,0,1,0x080211,1);
            d.ring(6,core,.84*size,0,1,0xf3aaff,1);
            d.ring(5,core,1.85*size,.27+.12*sin(age*.16),.24,0xf8caff,1);
            if (!d.detail(core)) continue;
            int i=0;
            for (Vec3 old:a.trail) {
                i++;
                if (old.distanceToSqr(feet)>.06)
                    d.spark(7,old.add(0,.14,0),.45,0xb240ff,(7-i)*.15);
            }
            for (int k=0;k<16;k++) {
                double progress=(age*.043+k*.618)%1;
                Vec3 shard=core.add(StormDraw.radial(age*.17+4*k,2.7*(1-progress)))
                    .add(0,sin(k*19)*(1-progress)*1.9,0);
                d.spark(k%3==0?4:2,shard,.08+.11*progress,k%3==0?0x10041a:0xea87ff,.94);
                if (k<3) d.arc(core,shard,.3,0xc560ff,.75,floor(age)*1.6+k,8);
            }
            for (int side:new int[]{-1,1}) {
                Vec3 arm=feet.add(0,1.45,0).add(StormDraw.radial(toRadians(p.yBodyRot),side*.53));
                d.arc(arm,arm.add(0,.36,0).add(back.scale(.5)),.24,0xef92ff,.85,age,6);
            }
            d.spark(7,feet.add(0,1.27,0).subtract(back.scale(.36)),.5+.12*sin(age),0xfa76ff,.95);
        }
    }
}
