package pvp.taotie;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pvp.classskills.core.PvpCombatUtil;

/** All targeting, landing, effect ownership and modifier changes live on the logical server. */
final class ShadowHunger {
    static final List<MobEffect> BUFFS = List.of(MobEffects.DAMAGE_BOOST, MobEffects.DAMAGE_RESISTANCE,
        MobEffects.REGENERATION, MobEffects.MOVEMENT_SPEED, MobEffects.FIRE_RESISTANCE, MobEffects.JUMP);
    private ShadowHunger() {}

    static boolean enemy(ServerPlayer p, LivingEntity e) {
        if (e.level() != p.level() || e.isRemoved() || !e.isAlive() || e.isSpectator() || e == p) return false;
        if (e instanceof ServerPlayer other) {
            if (other.isCreative() || !p.server.isPvpAllowed() || !p.canHarmPlayer(other)) return false;
        } else if (e instanceof Player || e instanceof ArmorStand) return false;
        return !PvpCombatUtil.areAllies(p, e);
    }
    private static BlockHitResult ray(ServerPlayer p, Vec3 start, Vec3 end) {
        return p.serverLevel().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }
    private static boolean visible(ServerPlayer p, Vec3 start, Vec3 end) {
        return ray(p, start, end).getType() == HitResult.Type.MISS;
    }
    static LivingEntity aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(HungerRules.SHADOW_REACH));
        BlockHitResult wall = ray(p, eye, end);
        double wallDistance = wall.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : eye.distanceToSqr(wall.getLocation());
        LivingEntity best = null; double bestD = wallDistance;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(eye,end).inflate(.3), v -> enemy(p,v))) {
            AABB hitbox = e.getBoundingBox().inflate(.12);
            Vec3 hit = hitbox.contains(eye) ? eye : hitbox.clip(eye,end).orElse(null);
            if (hit == null || !p.hasLineOfSight(e)) continue;
            double d = eye.distanceToSqr(hit);
            if (d < bestD || (d == bestD && best != null && e.getId() < best.getId())) { best = e; bestD = d; }
        }
        return best;
    }
    private static boolean dangerous(BlockState s) {
        return !s.getFluidState().isEmpty() || s.is(BlockTags.FIRE) || s.is(Blocks.CACTUS) || s.is(Blocks.MAGMA_BLOCK)
            || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.WITHER_ROSE)
            || s.is(Blocks.COBWEB) || s.is(Blocks.POINTED_DRIPSTONE) || CampfireBlock.isLitCampfire(s)
            || s.is(Blocks.NETHER_PORTAL) || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY);
    }
    static Vec3 landing(ServerPlayer p, LivingEntity e) {
        ServerLevel world = p.serverLevel();
        double radius = Math.max(1.45, (e.getBbWidth() + p.getBbWidth()) * .5 + .4);
        Vec3 eyeLine = e.position().add(0, Math.min(.95,e.getBbHeight()*.6),0);
        for (int i = 0; i < HungerRules.candidates(); i++) {
            HungerRules.Offset offset = HungerRules.behind(e.getYRot(),radius,i);
            double x = e.getX()+offset.x(), z = e.getZ()+offset.z(), y = e.getY();
            BlockPos a = BlockPos.containing(x-1,y-2,z-1), b = BlockPos.containing(x+1,y+3,z+1);
            if (!world.hasChunksAt(a,b)) continue;
            BlockHitResult surface = ray(p, new Vec3(x,y+1.05,z), new Vec3(x,y-1.55,z));
            if (surface.getType()!=HitResult.Type.BLOCK || surface.getDirection()!=Direction.UP) continue;
            Vec3 feet = surface.getLocation();
            AABB body = p.getBoundingBox().move(feet.subtract(p.position())).deflate(.00001);
            if (body.minY < world.getMinBuildHeight() || body.maxY >= world.getMaxBuildHeight()
                || !world.getWorldBorder().isWithinBounds(BlockPos.containing(body.minX,feet.y,body.minZ))
                || !world.getWorldBorder().isWithinBounds(BlockPos.containing(body.maxX,feet.y,body.maxZ))
                || !world.noCollision(p,body) || e.getBoundingBox().intersects(body)
                || !world.getEntitiesOfClass(LivingEntity.class,body,v -> v!=p && !v.isSpectator() && v.isAlive()).isEmpty()
                || !visible(p,eyeLine,feet.add(0,.8,0))
                || !visible(p,e.getEyePosition(),feet.add(0,p.getEyeHeight(),0))) continue;
            boolean bad = false;
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX,feet.y-.05,body.minZ),
                    BlockPos.containing(body.maxX,body.maxY,body.maxZ))) {
                if (dangerous(world.getBlockState(pos))) { bad = true; break; }
            }
            if (!bad) return feet;
        }
        return null;
    }
    static boolean isRooted(ServerPlayer p) {
        MobEffectInstance jump = p.getEffect(MobEffects.JUMP);
        MobEffectInstance slow = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return jump != null && jump.getAmplifier() >= 128 && slow != null && slow.getAmplifier() >= 100;
    }
    static boolean shadow(ServerPlayer p) {
        if (isRooted(p)) { hint(p,"rooted"); return false; }
        LivingEntity target = aim(p);
        if (target == null) { hint(p,"no_target"); return false; }
        if (p.isPassenger() || p.isVehicle() || p.isSleeping()) { hint(p,"no_landing"); return false; }
        Vec3 to = landing(p,target);
        if (to == null) { hint(p,"no_landing"); return false; }
        Vec3 from = p.position(), face = target.position().subtract(to);
        float oldYaw = p.getYRot(), oldPitch = p.getXRot();
        float yaw = (float)Math.toDegrees(Math.atan2(-face.x,face.z));
        p.teleportTo(p.serverLevel(),to.x,to.y,to.z,yaw,oldPitch);
        p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0; p.hurtMarked = true;
        TaotieVfx.emit(p,TaotieVfx.SKILL_B_ECHO,from,new Vec3(oldYaw,oldPitch,0),p.getId());
        TaotieVfx.emit(p,TaotieVfx.SKILL_B_ARRIVE,to,Vec3.ZERO,0);
        p.serverLevel().playSound(null,to.x,to.y,to.z,TaotieSounds.SKILL_B_STEP.get(),SoundSource.PLAYERS,.90F,1.0F);
        return true;
    }
    static List<MobEffectInstance> eligible(LivingEntity e) {
        List<MobEffectInstance> list = new ArrayList<>();
        for (MobEffect type : BUFFS) {
            MobEffectInstance f=e.getEffect(type);
            // removeEffect removes the whole vanilla chain. Decline layered effects rather than deleting
            // a hidden long-lived potion or beacon layer which does not belong to this cast.
            if (f!=null && HungerRules.eligibleEffect(f.getDuration(),f.isAmbient(),f.getAmplifier(),
                    type==MobEffects.JUMP,type==MobEffects.DAMAGE_RESISTANCE)
                && !f.save(new CompoundTag()).contains("HiddenEffect",Tag.TAG_COMPOUND)) list.add(f);
        }
        list.sort(Comparator.comparingInt(MobEffectInstance::getAmplifier).reversed()
            .thenComparing(Comparator.comparingInt(MobEffectInstance::getDuration).reversed())
            .thenComparingInt(f->BUFFS.indexOf(f.getEffect())));
        return list;
    }
    static HungerRules.Harvest harvest(ServerPlayer p) {
        double r = HungerRules.HARVEST_RADIUS;
        var candidates = p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(r),
            v -> enemy(p,v) && p.distanceToSqr(v)<=r*r && p.hasLineOfSight(v));
        candidates.sort(Comparator.<LivingEntity>comparingDouble(v -> p.distanceToSqr(v)).thenComparingInt(LivingEntity::getId));
        var result = HungerRules.harvest(candidates,ShadowHunger::eligible,(target,f) -> {
            if (target.getEffect(f.getEffect())!=f || !target.removeEffect(f.getEffect())) return false;
            Vec3 start=target.position().add(0,target.getBbHeight()*.62,0);
            Vec3 travel=p.position().add(0,1,0).subtract(start);
            TaotieVfx.emit(p,TaotieVfx.SKILL_R_SIPHON,start,travel,0);
            return true;
        },MobEffectInstance::getAmplifier);
        if (result.removed()==0) hint(p,"no_buffs");
        else {
            TaotieVfx.emit(p,TaotieVfx.SKILL_R_ABSORB,p.position().add(0,1,0),Vec3.ZERO,result.power());
            p.serverLevel().playSound(null,p.blockPosition(),TaotieSounds.SKILL_R_HARVEST.get(),SoundSource.PLAYERS,.92F,1.0F);
            p.displayClientMessage(Component.translatable("skill.taotie.harvest_gain",result.removed(),result.power()),true);
        }
        return result;
    }
    private static void hint(ServerPlayer p,String name) {
        p.displayClientMessage(Component.translatable("skill.taotie."+name),true);
    }
}
