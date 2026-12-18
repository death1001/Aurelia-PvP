package pvp.infinitygauntlet;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class Fx {
    static DustParticleOptions dust(Stone s,float scale){int x=s.rgb;return new DustParticleOptions(new Vector3f(((x>>16)&255)/255f,((x>>8)&255)/255f,(x&255)/255f),scale);}
    static void spark(ServerLevel w,Vec3 at,Stone s,int n,double spread){
        w.sendParticles(dust(s,1.15f),at.x,at.y,at.z,n,spread,spread,spread,.01);
    }
    static void point(ServerLevel w,Vec3 pos,Stone s,float size){
        w.sendParticles(dust(s,size),pos.x,pos.y,pos.z,1,0,0,0,0);
    }
    static void ring(ServerLevel w,Vec3 p,Stone s,double r,int points,boolean upright){
        for(int i=0;i<points;i++){
            double a=i*(Math.PI*2/points);
            point(w,p.add(Math.cos(a)*r,upright?Math.sin(a)*r:0,upright?0:Math.sin(a)*r),s,1.2f);
        }
    }
    static void sound(ServerLevel w,Vec3 p,SoundEvent e,float pitch){
        w.playSound(null,p.x,p.y,p.z,e,SoundSource.PLAYERS,.7f,pitch);
    }
    static void snap(ServerPlayer t){
        var w=t.serverLevel();var at=t.position().add(0,1,0);
        w.sendParticles(ParticleTypes.END_ROD,at.x,at.y,at.z,18,.4,.7,.4,.065);
        sound(w,at,SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),.8f);
    }
    private Fx(){}
}
