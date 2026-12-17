package pvp.pvploot;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;

public final class TreasureCompassItem extends Item {
    public TreasureCompassItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }

        int cd = PvpLootConfig.COMPASS_COOLDOWN_TICKS.get();
        if (sp.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (cd > 0) {
            sp.getCooldowns().addCooldown(this, cd);
        }

        int radius = PvpLootConfig.SCAN_RADIUS_BLOCKS.get();
        int maxCount = PvpLootConfig.MAX_HIGHLIGHT_CHESTS.get();
        int durationTicks = PvpLootConfig.HIGHLIGHT_DURATION_TICKS.get();

        LootChestSavedData data = LootChestSavedData.get(sl);
        List<LootChestSavedData.ScanHit> hits = data.findNearbyUnopened(sl, sp.blockPosition(), radius, maxCount);

        PvpLootMod.NET.send(
            PacketDistributor.PLAYER.with(() -> sp),
            new PvpLootMod.S2CHighlightChestsPacket(hits, durationTicks)
        );

        if (hits.isEmpty()) {
            sl.playSound(null, sp.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 0.8f);
            sp.displayClientMessage(Component.literal("§7附近 " + radius + " 格内暂无未开启的战利品宝箱"), true);
        } else {
            int cCommon = 0, cRare = 0, cLegend = 0;
            for (LootChestSavedData.ScanHit h : hits) {
                switch (h.tier()) {
                    case COMMON -> cCommon++;
                    case RARE -> cRare++;
                    case LEGENDARY -> cLegend++;
                }
            }
            sl.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.25f);
            sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.45f, 1.4f);
            sp.displayClientMessage(Component.literal(
                String.format("§b扫描完成：附近 %d 格内发现 §e%d§b 个未开启宝箱（§a普通 %d §7/ §d稀有 %d §7/ §6传说 %d§b）",
                    radius, hits.size(), cCommon, cRare, cLegend)
            ), true);
        }

        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pvploot.compass.1"));
        tooltip.add(Component.translatable("tooltip.pvploot.compass.2"));
    }
}
