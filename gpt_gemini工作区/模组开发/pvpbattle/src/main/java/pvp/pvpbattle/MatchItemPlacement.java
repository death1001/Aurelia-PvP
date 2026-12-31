package pvp.pvpbattle;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Adventure-mode exception for gameplay entities, not for altering the map.
 * Forge's normal ItemStack.useOn skips the item itself without a CanPlaceOn list.
 * Let region handlers veto first; never grant build permission or mutate CanPlaceOn tags. */
@Mod.EventBusSubscriber(modid = PvpBattleMod.MOD_ID)
public final class MatchItemPlacement {
    static final Set<String> LOOT_EGGS = Set.of("joker","ironman","captainamerica","spiderman","hulk","thanos");
    private MatchItemPlacement() {}
    static boolean lootEgg(ItemStack st) {
        ResourceLocation id=ForgeRegistries.ITEMS.getKey(st.getItem());
        return st.getItem() instanceof SpawnEggItem && id!=null && "spawn_egg".equals(id.getPath()) && LOOT_EGGS.contains(id.getNamespace());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void rightClick(PlayerInteractEvent.RightClickBlock e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || p.gameMode.getGameModeForPlayer()!=GameType.ADVENTURE
                || e.getUseItem()==Event.Result.DENY || !BattleManager.bossKillActive() || !BattleManager.inCombatArea(p)
                || !BattleManager.scrollView(p).actor() || Judgment.participant(p.getUUID()) || p.isSleeping() || p.isPassenger()) return;
        ItemStack st=e.getItemStack();
        boolean bell=st.is(HolyBell.ITEM.get());
        if(!bell && !lootEgg(st))return;
        ServerLevel w=p.serverLevel();
        BlockPos hit=e.getPos();
        // Do not hijack containers/other block entities or use eggs to reconfigure a spawner.
        if(!w.hasChunkAt(hit) || w.getBlockState(hit).hasBlockEntity() || w.getBlockState(hit).getMenuProvider(w,hit)!=null || w.getBlockState(hit).is(Blocks.SPAWNER))return;
        if(e.getFace()!=Direction.UP || !w.getBlockState(hit).isFaceSturdy(w,hit,Direction.UP))return;
        BlockPos at=hit.above();
        Vec3 center=Vec3.atBottomCenterOf(at);
        if (!w.hasChunkAt(at) || w.isOutsideBuildHeight(at) || !w.mayInteract(p,hit) || !w.mayInteract(p,at)
                || !w.getWorldBorder().isWithinBounds(at) || !ArenaBounds.insideXZ(at.getX(),at.getZ())
                || ArenaBounds.insideCathedral(center.x,center.z) || Judgment.protectedArea(w,center)
                || p.distanceToSqr(center)>36 || p.getCooldowns().isOnCooldown(st.getItem()))return;
        var usedItem=st.getItem();
        InteractionResult result;
        if(bell){
            result=HolyBell.place(p,st,at); // existing ledger, range, collision, cooldown, no double spend
        }else{
            result=spawn(p,st,at,center);
        }
        e.setCanceled(true);
        e.setCancellationResult(result);
        if(result.consumesAction()) p.awardStat(Stats.ITEM_USED.get(usedItem));
    }
    private static InteractionResult spawn(ServerPlayer p,ItemStack st,BlockPos at,Vec3 center) {
        ServerLevel w=p.serverLevel();
        if(HolyBell.blocksActiveSkill(p) || st.isEmpty() || st.getTagElement("EntityTag")!=null)return InteractionResult.FAIL;
        var type=((SpawnEggItem)st.getItem()).getType(null);
        var key=ForgeRegistries.ENTITY_TYPES.getKey(type);
        if(key==null || !FollowerCleanupRules.isUntamedMatchHeroType(key.toString()) || !type.isEnabled(w.enabledFeatures()))return InteractionResult.FAIL;
        var box=type.getAABB(center.x,center.y,center.z);
        if(!w.getWorldBorder().isWithinBounds(box) || !w.noCollision(box))return InteractionResult.FAIL;
        var mob=type.spawn(w,null,p,at,MobSpawnType.SPAWN_EGG,false,false);
        if(mob==null || mob.isRemoved() || w.getEntity(mob.getUUID())!=mob)return InteractionResult.FAIL;
        if(st.hasCustomHoverName())mob.setCustomName(st.getHoverName());
        st.shrink(1);
        w.gameEvent(p,net.minecraft.world.level.gameevent.GameEvent.ENTITY_PLACE,at);
        p.inventoryMenu.broadcastChanges();
        return InteractionResult.CONSUME;
    }
}
