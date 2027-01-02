package pvp.taotie;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Match death/return handshake. Do not copy normal loot or synthesize equipment. */
final class TaotieRoundReturn {
    private static final String OFFER = "pvpbattle_taotie_death_round";
    private static final String WAIT = "pvpbattle_taotie_wait_round";
    private static final String ACCEPT = "pvpbattle_taotie_return_round";
    private static final Map<UUID, Bag> BAGS = new HashMap<>();

    private record Bag(UUID token, long round, List<ItemStack> items) {}

    static boolean eligible(ServerPlayer p) {
        return p.getPersistentData().getLong(OFFER) > 0 && !p.isCreative() && !p.isSpectator()
            && !"aurelia:training_ground".equals(p.serverLevel().dimension().location().toString());
    }

    static boolean waiting(ServerPlayer p, TaotieSkills old) {
        long round = p.getPersistentData().getLong(WAIT);
        return old != null && old.player != p && old.player.server == p.server && round > 0
            && round == old.player.getPersistentData().getLong(OFFER) && eligible(old.player);
    }

    static void clearOffer(ServerPlayer p) { p.getPersistentData().remove(OFFER); }

    private static boolean owned(ItemStack s, UUID token) {
        return !s.isEmpty() && s.getCount() == 1 && TaotieManager.locked(s)
            && s.hasTag() && s.getTag().hasUUID(TaotieManager.TOKEN) && token.equals(s.getTag().getUUID(TaotieManager.TOKEN));
    }

    static void captureDrops(ServerPlayer p, TaotieSkills state, Collection<ItemEntity> drops) {
        if (state == null || state.player != p || !eligible(p)) return;
        long round = p.getPersistentData().getLong(OFFER);
        List<ItemStack> taken = new ArrayList<>();
        // Remove only session-owned form pieces from the actual drop list.
        // Untagged devices, other gear, and loot retain the normal game rule.
        for (Iterator<ItemEntity> it = drops.iterator(); it.hasNext();) {
            ItemEntity item = it.next();
            ItemStack s = item.getItem();
            if (!owned(s, state.token)) continue;
            it.remove();
            taken.add(s);
        }
        if (!taken.isEmpty()) {
            Bag bag = BAGS.computeIfAbsent(p.getUUID(), id -> new Bag(state.token, round, new ArrayList<>()));
            bag.items.addAll(taken);
        }
    }

    private static int free(ItemStack[] plan) {
        for (int i = 0; i < 36; i++) if (plan[i].isEmpty()) return i;
        return plan[40].isEmpty() ? 40 : -1;
    }

    private static int armorSlot(ItemStack stack) {
        for (var part : TaotieMod.SUIT.entrySet()) if (stack.is(part.getValue().get())) return 36 + part.getKey().getIndex();
        return -1;
    }

    static boolean rebind(ServerPlayer p, TaotieSkills old) {
        long round = p.getPersistentData().getLong(ACCEPT);
        p.getPersistentData().remove(ACCEPT);
        if (old.player == p || old.player.server != p.server || !p.isAlive() || p.isCreative() || p.isSpectator()
            || round == 0 || old.player.getPersistentData().getLong(OFFER) != round
            || !eligible(old.player) || !"minecraft:overworld".equals(p.serverLevel().dimension().location().toString())) return false;
        Bag bag = BAGS.get(p.getUUID());
        if (bag != null && (bag.round != round || !bag.token.equals(old.token))) return false;
        var inv = p.getInventory();
        // Inventory layout of the supported Forge 1.20.1 instance.
        if (inv.getContainerSize() != 41) return false;
        ItemStack[] plan = new ItemStack[41];
        for (int i = 0; i < 41; i++) plan[i] = inv.getItem(i);
        if (bag != null) for (ItemStack s : bag.items) {
            int slot = armorSlot(s);
            if (slot < 0) slot = free(plan);
            if (slot < 0) return false;
            if (!plan[slot].isEmpty()) {
                int other = free(plan);
                if (other < 0) return false;
                plan[other] = plan[slot];
            }
            plan[slot] = s;
        }
        int devices = 0, claws = 0, armor = 0;
        for (int i = 0; i < 41; i++) {
            ItemStack s = plan[i];
            if (!TaotieManager.locked(s)) continue;
            if (!owned(s, old.token)) return false;
            if (s.getItem() instanceof TaotieMod.MorpherItem) devices++;
            else if (s.getItem() instanceof InfernoClawItem) claws++;
            else if (armorSlot(s) == i && s.getTag().getBoolean(TaotieManager.BOUND)) armor++;
            else return false;
        }
        if (devices != 1 || claws != 1 || armor != 4) return false;
        // Plan first, commit only once. No clone, healing, XP, or real protective gear is granted.
        BAGS.remove(p.getUUID());
        for (int i = 0; i < 41; i++) if (inv.getItem(i) != plan[i]) inv.setItem(i, plan[i]);
        clearOffer(old.player);
        return true;
    }

    static void cancel(ServerPlayer p, TaotieSkills state) {
        clearOffer(p);
        p.getPersistentData().remove(WAIT);
        p.getPersistentData().remove(ACCEPT);
        Bag bag = BAGS.remove(p.getUUID());
        if (bag == null) return;
        // A no-keep death may already have surrendered the genuine device. On
        // elimination/exit return it exactly once at the old point of death; never create one.
        boolean alreadyOwned = false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof TaotieMod.MorpherItem && owned(s,bag.token)) alreadyOwned = true;
        }
        if (alreadyOwned) return;
        for (ItemStack s : bag.items) if (s.getItem() instanceof TaotieMod.MorpherItem && owned(s, bag.token)) {
            s.removeTagKey(TaotieManager.LOCK);
            s.removeTagKey(TaotieManager.TOKEN);
            ServerPlayer at = state != null ? state.player : p;
            at.serverLevel().addFreshEntity(new ItemEntity(at.serverLevel(), at.getX(), at.getY(), at.getZ(), s));
            break;
        }
    }
}
