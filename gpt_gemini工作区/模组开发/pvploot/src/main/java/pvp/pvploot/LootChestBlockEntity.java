package pvp.pvploot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class LootChestBlockEntity extends BaseContainerBlockEntity {
    private static final int SIZE = 27;
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private long openedMatchId = 0L;

    public LootChestBlockEntity(BlockPos pos, BlockState state) {
        super(PvpLootMod.LOOT_CHEST_BE.get(), pos, state);
    }

    public LootTier getTier() {
        if (getBlockState().getBlock() instanceof LootChestBlock b) {
            return b.getTier();
        }
        return LootTier.COMMON;
    }

    public long getOpenedMatchId() {
        return openedMatchId;
    }

    public void setOpenedMatchId(long matchId) {
        this.openedMatchId = matchId;
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) {
            LootChestSavedData data = LootChestSavedData.get(sl);
            LootTier tier = getTier();
            data.syncChestState(worldPosition, tier, openedMatchId);
            boolean shouldBeOpened = (openedMatchId == data.getCurrentMatchId());
            BlockState st = getBlockState();
            if (st.getBlock() instanceof LootChestBlock && st.getValue(LootChestBlock.OPENED) != shouldBeOpened) {
                sl.setBlock(worldPosition, st.setValue(LootChestBlock.OPENED, shouldBeOpened), 3);
            }
        }
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal(getTier().displayName);
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory playerInventory) {
        return ChestMenu.threeRows(containerId, playerInventory, this);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack st : items) {
            if (!st.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(items, slot, amount);
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(net.minecraft.world.entity.player.Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) return false;
        return player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("openedMatchId", openedMatchId);
        ContainerHelper.saveAllItems(tag, items);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        openedMatchId = tag.getLong("openedMatchId");
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items);
    }
}
