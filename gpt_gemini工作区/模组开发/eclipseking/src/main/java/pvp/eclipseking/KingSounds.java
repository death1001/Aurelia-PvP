package pvp.eclipseking;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries;

/** Game-authoritative one-shot cues. No client replay, lingering loops or client-only imports. */
final class KingSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,EclipseKing.ID);
    private static RegistryObject<SoundEvent> cue(String id){
        return SOUNDS.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(EclipseKing.ID,id)));
    }
    static final RegistryObject<SoundEvent> SWEEP_WINDUP=cue("sweep_windup");
    static final RegistryObject<SoundEvent> RISE_WINDUP=cue("rise_windup");
    static final RegistryObject<SoundEvent> SLAM_WINDUP=cue("slam_windup");
    static final RegistryObject<SoundEvent> WARD_RAISE=cue("ward_raise");
    static final RegistryObject<SoundEvent> COUNTER_WINDUP=cue("counter_windup");
    static final RegistryObject<SoundEvent> SWEEP_RELEASE=cue("sweep_release");
    static final RegistryObject<SoundEvent> RISE_RELEASE=cue("rise_release");
    static final RegistryObject<SoundEvent> SLAM_IMPACT=cue("slam_impact");
    static final RegistryObject<SoundEvent> SLAM_AFTERSHOCK=cue("slam_aftershock");
    static final RegistryObject<SoundEvent> COUNTER_IMPACT=cue("counter_impact");
    static final RegistryObject<SoundEvent> MELEE_CONTACT=cue("melee_contact");
    static final RegistryObject<SoundEvent> WARD_PERFECT=cue("ward_perfect");
    static final RegistryObject<SoundEvent> WARD_BLOCK=cue("ward_block");
    static final RegistryObject<SoundEvent> WARD_BREAK=cue("ward_break");
    static final RegistryObject<SoundEvent> WARD_RELEASE=cue("ward_release");
    static final RegistryObject<SoundEvent> STOMP_CHARGE=cue("stomp_charge");
    static final RegistryObject<SoundEvent> STOMP_RING_INNER=cue("stomp_ring_inner");
    static final RegistryObject<SoundEvent> STOMP_RING_MID=cue("stomp_ring_mid");
    static final RegistryObject<SoundEvent> STOMP_RING_OUTER=cue("stomp_ring_outer");
    static final RegistryObject<SoundEvent> CHARGE_WINDUP=cue("charge_windup");
    static final RegistryObject<SoundEvent> CHARGE_LAUNCH=cue("charge_launch");
    static final RegistryObject<SoundEvent> CHARGE_IMPACT=cue("charge_impact");
    static final RegistryObject<SoundEvent> SPEAR_CHARGE=cue("spear_charge");
    static final RegistryObject<SoundEvent> SPEAR_LOCK=cue("spear_lock");
    static final RegistryObject<SoundEvent> SPEAR_IMPACT=cue("spear_impact");
    static final RegistryObject<SoundEvent> VORTEX_CHARGE=cue("vortex_charge");
    static final RegistryObject<SoundEvent> VORTEX_PULL=cue("vortex_pull");
    static final RegistryObject<SoundEvent> VORTEX_CANCEL=cue("vortex_cancel");
    static final RegistryObject<SoundEvent> VORTEX_BURST=cue("vortex_burst");
    static final RegistryObject<SoundEvent> DOMAIN_DECLARE=cue("domain_declare");
    static final RegistryObject<SoundEvent> DOMAIN_OPEN=cue("domain_open");
    static final RegistryObject<SoundEvent> DOMAIN_PULSE=cue("domain_pulse");
    static final RegistryObject<SoundEvent> DOMAIN_CLOSE=cue("domain_close");
    static final RegistryObject<SoundEvent> TOTALITY_START=cue("totality_start");
    static final RegistryObject<SoundEvent> TOTALITY_RISE=cue("totality_rise");
    static final RegistryObject<SoundEvent> TOTALITY_CHARGE=cue("totality_charge");
    static final RegistryObject<SoundEvent> TOTALITY_PILLAR=cue("totality_pillar");
    static final RegistryObject<SoundEvent> TOTALITY_IMPACT=cue("totality_impact");
    static final RegistryObject<SoundEvent> TOTALITY_LANDING=cue("totality_landing");
    static final RegistryObject<SoundEvent> CROWN_RITUAL=cue("crown_ritual");
    static final RegistryObject<SoundEvent> CROWN_CANCEL=cue("crown_cancel");
    static final RegistryObject<SoundEvent> CROWN_COMMIT=cue("crown_commit");
    static final RegistryObject<SoundEvent> KING_DEATH=cue("king_death");
    static final RegistryObject<SoundEvent> PHASE_TWO=cue("phase_two");
    static final RegistryObject<SoundEvent> PHASE_THREE=cue("phase_three");
    static final RegistryObject<SoundEvent> ARMOR_BREAK=cue("armor_break");
    static final RegistryObject<SoundEvent> ARMOR_RECOVER=cue("armor_recover");
    static final RegistryObject<SoundEvent> KING_VICTORY=cue("king_victory");
    static final RegistryObject<SoundEvent> HUNTER_VICTORY=cue("hunter_victory");
    static void register(IEventBus bus){SOUNDS.register(bus);}
    static void at(ServerLevel level,Vec3 pos,RegistryObject<SoundEvent> sound,float volume,float pitch){
        level.playSound(null,pos.x,pos.y,pos.z,sound.get(),SoundSource.PLAYERS,volume,pitch);
    }
    static void play(ServerPlayer player,RegistryObject<SoundEvent> sound,float volume,float pitch){
        at(player.serverLevel(),player.position().add(0,1,0),sound,volume,pitch);
    }
    static void privateTo(ServerPlayer player,RegistryObject<SoundEvent> sound,float volume){
        player.playNotifySound(sound.get(),SoundSource.PLAYERS,volume,1f);
    }
    // Shared tick budget for a volley. No entity references or cross-dimension suppression.
    private static final java.util.Map<ServerLevel,long[]> volleys=new java.util.WeakHashMap<>();
    static void guard(ServerLevel level, Vec3 point, boolean launch){
        long[] time=volleys.computeIfAbsent(level,k->new long[]{Long.MIN_VALUE,Long.MIN_VALUE});
        int i=launch?0:1;
        long now=level.getGameTime();
        if(now<time[i])return;
        time[i]=now+2;
        at(level,point,launch?WARD_RELEASE:MELEE_CONTACT,launch?.29f:.36f,launch?1.32f:1.16f);
    }
    private KingSounds(){}
}
