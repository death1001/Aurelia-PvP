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

    /** Accepted left input; right input deliberately never calls into chest scanning. */
    static String findChests(ServerPlayer sp,long now) {
        var sl=sp.serverLevel(); var dataTag=sp.getPersistentData();
        if(dataTag.getLong(ReconAction.CHEST_CD)>now)return "寻箱冷却中";
        dataTag.putLong(ReconAction.CHEST_CD,now+PvpLootConfig.COMPASS_COOLDOWN_TICKS.get());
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
            return "附近 "+radius+" 格无未开启宝箱";
        }
        int common=0,rare=0,legend=0;
        for(var h:hits)switch(h.tier()){case COMMON->common++;case RARE->rare++;case LEGENDARY->legend++;}
        sl.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .9f, 1.25f);
        sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, .45f, 1.4f);
        return "寻到 "+hits.size()+" 箱（普"+common+" / 稀"+rare+" / 传"+legend+"）";
    }
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pvploot.compass.1", PvpLootConfig.SCAN_RADIUS_BLOCKS.get(), PvpLootConfig.HIGHLIGHT_DURATION_TICKS.get()/20.0, PvpLootConfig.COMPASS_COOLDOWN_TICKS.get()/20.0));
        tooltip.add(Component.translatable("tooltip.pvploot.compass.2")); tooltip.add(Component.translatable("tooltip.pvploot.compass.3"));
    }
}
