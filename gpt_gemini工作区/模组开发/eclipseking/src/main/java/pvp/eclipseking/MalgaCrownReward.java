package pvp.eclipseking;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional Malga reward bridge; neither side needs a compile/runtime dependency on Malga. */
@Mod.EventBusSubscriber(modid=EclipseKing.ID)
public final class MalgaCrownReward {
    private static final ResourceLocation DUKE = new ResourceLocation("malga", "ashen_grand_duke");
    static final String SETTLED = "eclipseking:malga_crown_settled";
    private MalgaCrownReward() {}

    static boolean genuine(RandomSource random) { return random.nextBoolean(); }

    static ServerPlayer responsible(LivingEntity victim, DamageSource cause, boolean recentlyHit) {
        // Administrative generic-kill/void disposal is not a successful hunt, even if recently attacked.
        if (cause.is(DamageTypes.GENERIC_KILL) || cause.is(DamageTypes.FELL_OUT_OF_WORLD)) return null;
        Entity attacker = cause.getEntity();
        if (attacker == null) attacker = cause.getDirectEntity();
        if (attacker instanceof Projectile projectile) attacker = projectile.getOwner();
        if (attacker instanceof OwnableEntity pet) attacker = pet.getOwner();
        if (attacker == null && recentlyHit && !cause.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) attacker = victim.getKillCredit();
        return attacker instanceof ServerPlayer player && player.level() == victim.level()
            && !(player instanceof net.minecraftforge.common.util.FakePlayer)
            && !player.isCreative() && !player.isSpectator() ? player : null;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void reward(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !DUKE.equals(ForgeRegistries.ENTITY_TYPES.getKey(victim.getType()))
                || !victim.isDeadOrDying() || !victim.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
                || victim.getPersistentData().getBoolean(SETTLED) || responsible(victim, event.getSource(), event.isRecentlyHit()) == null) return;
        // Add exclusively one stack to the normal Forge drops collection, never spawn during a reset or reload.
        // The persistent data travels with the boss; a repeated death callback cannot award a second crown.
        ItemStack prize = new ItemStack((genuine(victim.getRandom()) ? EclipseKing.AUTHORITY : EclipseKing.AUTHORITY_REPLICA).get());
        ItemEntity drop = new ItemEntity(victim.level(), victim.getX(), victim.getY()+0.5, victim.getZ(), prize);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
        victim.getPersistentData().putBoolean(SETTLED, true);
    }
}
