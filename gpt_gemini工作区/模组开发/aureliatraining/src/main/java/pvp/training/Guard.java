package pvp.training;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.item.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.classskills.core.PvpCombatUtil;

public final class Guard {
    static final net.minecraft.resources.ResourceLocation TITAN=net.minecraft.resources.ResourceLocation.parse("zulan_titan:zulan_titan");
    static final String TEMP="aurelia_practice_transient";
    static boolean field(LevelAccessor w){return w instanceof Level l && l.dimension().location().toString().equals(Training.DIM);}
    static boolean blocked(ItemStack stack){
        var id=ForgeRegistries.ITEMS.getKey(stack.getItem());
        if(id==null)return false;
        if(Training.loan(stack)&&Armory.permitted(id.toString()))return false;
        return "infinitygauntlet".equals(id.getNamespace()) ||
            stack.getItem() instanceof BucketItem || stack.getItem() instanceof SpawnEggItem ||
            stack.is(Items.FLINT_AND_STEEL)||stack.is(Items.FIRE_CHARGE)||stack.is(Items.END_CRYSTAL)||stack.is(Items.ENDER_EYE);
    }
    @SubscribeEvent public void breakBlock(BlockEvent.BreakEvent e){if(field(e.getLevel()))e.setCanceled(true);}
    @SubscribeEvent public void place(BlockEvent.EntityPlaceEvent e){if(field(e.getLevel()))e.setCanceled(true);}
    @SubscribeEvent public void portal(BlockEvent.PortalSpawnEvent e){if(field(e.getLevel()))e.setCanceled(true);}
    @SubscribeEvent public void destroy(LivingDestroyBlockEvent e){if(Training.inside(e.getEntity()))e.setCanceled(true);}
    @SubscribeEvent public void grief(EntityMobGriefingEvent e){
        if(e.getEntity()!=null && Training.inside(e.getEntity()))e.setResult(Event.Result.DENY);
    }
    @SubscribeEvent public void travel(EntityTravelToDimensionEvent e){
        if(Training.inside(e.getEntity()) && e.getDimension()!=Level.OVERWORLD)e.setCanceled(true);
    }
    @SubscribeEvent public void item(PlayerInteractEvent.RightClickItem e){
        if(Training.inside(e.getEntity())&&blocked(e.getItemStack())){
            e.setCanceled(true);
            if(e.getEntity() instanceof ServerPlayer p)p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§e该物品在演武场内禁用。"));
        }
    }
    @SubscribeEvent(priority=EventPriority.LOW) public void block(PlayerInteractEvent.RightClickBlock e){
        if(!Training.inside(e.getEntity()))return;
        if(blocked(e.getItemStack())||e.getItemStack().getItem() instanceof BlockItem){e.setCanceled(true);return;}
        e.setUseBlock(Event.Result.DENY);
    }
    static boolean linked(Practice a,Practice b){
        return a!=null && b!=null && (a==b || Arena.versus(a,b) || a.games.opposed(b.games));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void harmful(MobEffectEvent.Applicable e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!Training.inside(p)||e.getEffectInstance().getEffect().getCategory()!=MobEffectCategory.HARMFUL)return;
        var s=Training.sessions.get(p.getUUID());
        if(s==null || !(s.arena.bounds()&&!s.arena.protectedNow() || s.games.ready()))e.setResult(Event.Result.DENY);
    }
    @SubscribeEvent public void projectile(ProjectileImpactEvent e){
        var shot=e.getProjectile();
        if(!Training.inside(shot)||!(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit))return;
        if(!(hit.getEntity() instanceof ServerPlayer other)||!(shot.getOwner() instanceof ServerPlayer owner)||other==owner)return;
        if(!linked(Training.sessions.get(owner.getUUID()),Training.sessions.get(other.getUUID())))e.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
    }
    @SubscribeEvent public void spawn(EntityJoinLevelEvent e){
        var entity=e.getEntity();
        if(e.getLevel().isClientSide || !Training.inside(entity))return;
        if(e.loadedFromDisk() && entity.getTags().contains(TEMP)){e.setCanceled(true);return;}
        if(entity instanceof OwnableEntity owned && TITAN.equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()))){
                var owner=owned.getOwnerUUID();
                if(owner==null)return;
                var session=Training.sessions.get(owner);
                if(session==null||!Training.allowed(session.player)){e.setCanceled(true);return;}
                session.armory.recall();
                entity.addTag(TEMP);
                session.armory.mini=entity;
            return;
        }
        if(!(entity instanceof Projectile) && !(entity instanceof OwnableEntity) && !(entity instanceof AreaEffectCloud))return;
        if(entity instanceof ThrownTrident t){
            var data=t.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            if(!Training.loan(ItemStack.of(data.getCompound("Trident"))))return;
        }
        var owner=entity instanceof AreaEffectCloud cloud?cloud.getOwner():PvpCombatUtil.resolveOwner(entity);
        if(!(owner instanceof ServerPlayer p))return;
        var s=Training.sessions.get(p.getUUID());
        if(s==null || !Training.allowed(p))return;
        if(entity instanceof net.minecraft.world.entity.TamableAnimal)return;
        if(s.shots.size()>=96 || !s.permitSpawn()){e.setCanceled(true);return;}
        entity.addTag(TEMP);s.shots.add(entity);
    }
}
