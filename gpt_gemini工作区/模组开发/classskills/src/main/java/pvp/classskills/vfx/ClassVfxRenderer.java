package pvp.classskills.vfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsMod;
import pvp.classskills.skills.ArcherSkills;
import pvp.classskills.skills.MageSkills;
import pvp.classskills.skills.WarriorSkills;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@Mod.EventBusSubscriber(modid = ClassSkillsMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClassVfxRenderer {
    public static final class ActiveVfx {
        public final String vfxId;
        final Vec3 start,end;
        final List<Vec3> history = new ArrayList<>(9);
        Vec3 stop;
        Vec3[] traps;
        int tail;

        Entity entity(int id) { return world.getEntity(id); }
        Vec3 caster(float pt) {
            Entity e=entity(casterEntityId);
            return e==null ? start : e.getPosition(pt);
        }
        double fade(double t,double ticks) { return ClassVfxDraw.unit((totalTicks-t)/ticks); }
        public final float radius;
        public final int totalTicks;
        public final int casterEntityId;
        public final int primaryTargetId;
        public final int[] extraEntityIds;
        public int ageTicks;

        public ActiveVfx(ClassSkillsMod.S2CSkillVfxPacket p) {
            this.vfxId = p.vfxId() == null ? "" : p.vfxId();
            start=new Vec3(p.x(),p.y(),p.z());
            end=new Vec3(p.tx(),p.ty(),p.tz());
            this.radius = p.radius();
            this.totalTicks = Math.max(1, p.durationTicks());
            this.casterEntityId = p.casterEntityId();
            this.primaryTargetId = p.primaryTargetId();
            this.extraEntityIds = p.extraEntityIds() == null ? new int[0] : p.extraEntityIds();
        }
    }

    private static final List<ActiveVfx> ACTIVE = new ArrayList<>();
    private static ClientLevel world;

    private ClassVfxRenderer() {}

    private static void syncWorld(ClientLevel level) {
        if (world != level) {
            ACTIVE.clear();
            world = level;
        }
    }

    public static void onVfxPacket(ClassSkillsMod.S2CSkillVfxPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (world == null || pkt.vfxId() == null || pkt.vfxId().isEmpty()) return;
        if (ACTIVE.size() >= 96) ACTIVE.remove(0);
        ActiveVfx v = new ActiveVfx(pkt);
        switch (v.vfxId) {
            case ArcherSkills.VFX_WIND_LEAP -> v.traps=ArcherVfx.traps(world,v);
            case ArcherSkills.VFX_TRAP_TRIGGER -> {
                v.tail=7;
                ArcherVfx.trigger(ACTIVE,v);
            }
            case MageSkills.VFX_GRAVITY_WELL -> v.tail=9;
        }
        ACTIVE.add(v);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        syncWorld(mc.level);
        if (world == null || mc.isPaused()) return;

        Iterator<ActiveVfx> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveVfx v = it.next();
            ++v.ageTicks;
            if (v.ageTicks==10 && WarriorSkills.VFX_CHARGE.equals(v.vfxId)) {
                Entity e=v.entity(v.casterEntityId);
                v.stop=e==null ? v.end : e.position();
            }
            if (WarriorSkills.VFX_BLOOD_EXECUTE.equals(v.vfxId)
                || (WarriorSkills.VFX_CHARGE.equals(v.vfxId) && v.ageTicks<10)
                || (ArcherSkills.VFX_WIND_LEAP.equals(v.vfxId) && v.ageTicks<13)) {
                Vec3 point=v.caster(0);
                if (!v.history.isEmpty() && point.distanceToSqr(v.history.get(0))>16) v.history.clear();
                v.history.add(0,point);
                if (v.history.size()>8) v.history.remove(8);
            }
            if (v.ageTicks >= v.totalTicks+v.tail) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc=Minecraft.getInstance();
        syncWorld(mc.level);
        if (ACTIVE.isEmpty()) return;
        ClassVfxDraw d=new ClassVfxDraw(event.getPoseStack(),event.getCamera(),mc.options.getCameraType().isFirstPerson());
        try {
            float pt=event.getPartialTick();
            for (ActiveVfx v:ACTIVE) {
                double t=v.ageTicks+pt;
                Entity caster=v.entity(v.casterEntityId);
                if (!d.near(v.start) && !d.near(v.end) && (caster==null || !d.near(caster.position()))) continue;
                d.target(caster);
                switch (v.vfxId) {
                    case WarriorSkills.VFX_IRON_WILL -> WarriorVfx.ironWill(d,v,t,pt);
                    case WarriorSkills.VFX_EARTHSHATTER -> WarriorVfx.earthshatter(d,v,t,pt);
                    case WarriorSkills.VFX_CHARGE -> WarriorVfx.charge(d,v,t,pt);
                    case WarriorSkills.VFX_BLOOD_EXECUTE -> WarriorVfx.bloodExecute(d,v,t,pt);
                    case MageSkills.VFX_BLINK_DECOY -> MageVfx.blinkDecoy(d,v,t,pt);
                    case MageSkills.VFX_GRAVITY_WELL -> MageVfx.gravityWell(d,v,t,pt);
                    case MageSkills.VFX_ARCANE_OVERLOAD -> MageVfx.arcaneOverload(d,v,t,pt);
                    case MageSkills.VFX_ARCANE_OVERLOAD_BREAK -> MageVfx.arcaneOverloadBreak(d,v,t,pt);
                    case MageSkills.VFX_STAR_BARRAGE -> MageVfx.starBarrage(d,v,t,pt);
                    case ArcherSkills.VFX_WIND_LEAP -> ArcherVfx.windLeap(d,v,t,pt);
                    case ArcherSkills.VFX_TRAP_TRIGGER -> ArcherVfx.trapTrigger(d,v,t,pt);
                    case ArcherSkills.VFX_HAWK_MARK -> ArcherVfx.hawkMark(d,v,t,pt);
                    case ArcherSkills.VFX_PIERCING_SNIPE -> ArcherVfx.piercingSnipe(d,v,t,pt);
                    case ArcherSkills.VFX_ARROW_RAIN -> ArcherVfx.arrowRain(d,v,t,pt);
                }
            }
        } finally {
            d.finish();
        }
    }
}
