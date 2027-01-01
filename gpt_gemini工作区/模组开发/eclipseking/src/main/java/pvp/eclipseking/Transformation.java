package pvp.eclipseking;

import java.util.*;
import com.mojang.logging.LogUtils;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/** Journal and vanilla inventory share one player.dat save boundary. No sidecar to replay. */
public final class Transformation {
    static final String KEY = "eclipseking:trial_v1";
    private static final String BOUND = "eclipseking:bound";
    static final List<String> PREFIXES = List.of("pvp_class_", "pvp_dmg_", "pvp_skill_",
        "pvp_active_skill_", "pvp_cdr_", "pvp_mech_", "pvp_keystone_",
        "pvp_parabolic_jump", "pvp_triple_jump", "pvp_no_fall_damage");
    static boolean classTag(String t) { return PREFIXES.stream().anyMatch(t::startsWith); }
    public static boolean pending(Player p) { return p.getPersistentData().contains(KEY); }
    public static boolean active(Player p) {
        return pending(p) && "ACTIVE".equals(p.getPersistentData().getCompound(KEY).getString("phase"));
    }
    /** Training owns the outer loan/Curios snapshot. Never unpack it over a live raid. */
    public static boolean finishTrainingTrial(ServerPlayer p) {
        return !pending(p) || !RaidLink.marked(p) && end(p)==null;
    }
    /** Called only by authoritative match reset before clearing gear. */
    public static boolean finishForRoundReset(ServerPlayer p) {
        if (!pending(p)) return true;
        if (!RaidLink.marked(p)) return end(p)==null;
        RaidLink.discard(p);
        return !pending(p);
    }
    // Forge clones only PlayerPersisted automatically. Transfer just our journal, not all ForgeData.
    static void transferLiveClone(ServerPlayer old,ServerPlayer copy) {
        if (!pending(old) || !old.getUUID().equals(copy.getUUID()) || pending(copy)) return;
        CompoundTag j=old.getPersistentData().getCompound(KEY).copy();
        if (old.getMaxHealth()>0 && Float.isFinite(old.getHealth()))
            j.putFloat("cloneFraction",Math.min(1f,Math.max(0f,old.getHealth()/old.getMaxHealth())));
        copy.getPersistentData().put(KEY,j);
        Rewards.transfer(old,copy);
        KingCombat.detachClone(old);
        old.getPersistentData().remove(KEY);
    }
    static boolean bound(ItemStack s) {
        return s.getItem() instanceof EclipseKing.Plate || s.getItem() instanceof EclipseKing.Blade
            || (s.hasTag() && s.getTag().hasUUID(BOUND));
    }

    private static ItemStack kit(Item item, UUID tx) {
        ItemStack s = new ItemStack(item);
        s.getOrCreateTag().putUUID(BOUND,tx);
        s.getOrCreateTag().putBoolean("Unbreakable",true);
        return s;
    }
    static boolean intact(ServerPlayer p) { return checkKit(p,false); }
    // Only the authoritative participation check may repair a non-bound offhand grant.
    static boolean raidIntact(ServerPlayer p) { return checkKit(p,true); }
    private static boolean checkKit(ServerPlayer p, boolean repairOffhand) {
        Inventory inv=p.getInventory();
        CompoundTag journal=p.getPersistentData().getCompound(KEY);
        if (!journal.hasUUID("tx") || inv.selected != 0 || p.containerMenu != p.inventoryMenu
            || !p.inventoryMenu.getCarried().isEmpty() || !p.inventoryMenu.getCraftSlots().isEmpty()) return false;
        UUID tx=journal.getUUID("tx");
        // Arrow.playerTouch, /give and server rewards may bypass the ordinary ItemEntity pickup hook.
        // Only unopened, unequipped cargo is tolerated in a live raid. InventoryLock still prevents
        // selecting, clicking or swapping it. Prepared transactions and non-raid rollback stay strict.
        boolean raidCargo=journal.hasUUID("raid") && "ACTIVE".equals(journal.getString("phase"));
        for (int i=0;i<inv.getContainerSize();i++) {
            ItemStack s=inv.getItem(i);
            Item expected=i==0 ? EclipseKing.WEAPON.get() :
                i>=36 && i<40 ? EclipseKing.ARMOR.get(i-36).get() : null;
            if (expected==null) {
                if (s.isEmpty()) continue;
                if (!raidCargo || bound(s) || !(i>=1 && i<36 || i==40 && repairOffhand)) return false;
            } else if (!s.is(expected) || s.getCount()!=1 || !s.hasTag()
                || !s.getTag().hasUUID(BOUND) || !tx.equals(s.getTag().getUUID(BOUND))) return false;
        }
        // InventoryLock already rejects player-originated swaps. A server grant into the offhand
        // must not become an alternate loadout or cause a defeat. Never manufacture a missing kit.
        if (repairOffhand && raidCargo && !inv.getItem(40).isEmpty()) {
            ItemStack misplaced=inv.getItem(40);
            inv.setItem(40,ItemStack.EMPTY);
            inv.placeItemBackInInventory(misplaced,false); // vanilla drops the remainder when full
            inv.setChanged();
            p.inventoryMenu.broadcastChanges();
        }
        return true;
    }

    static String begin(ServerPlayer p, InteractionHand hand, boolean consume) {
        if (Bridges.match()) return "对局中请戴蚀日王冠在安全区内引导加冕";
        return equip(p,hand,consume,null,4);
    }

    static String equip(ServerPlayer p,InteractionHand hand,boolean consume,UUID round,int opponents) {
        if (pending(p)) return "已变身或有待恢复记录";
        if (net.minecraftforge.fml.ModList.get().isLoaded("classskills") &&
                !pvp.classskills.ClassSkillsAPI.canActivateForm(p,"eclipseking")) return "请先解除当前英雄形态";
        if (!p.isAlive() || p.isSpectator() || p.isRemoved() || p.isPassenger() || p.isSleeping())
            return "当前状态无法变身";
        if (!p.level().noCollision(p,p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(p.position())))
            return "需要普通站立净空才能变身";
        if (p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()
            || !p.inventoryMenu.getCraftSlots().isEmpty()) return "请先清空合成栏、光标并关闭容器";
        Inventory inv=p.getInventory();
        if (!Inventory.isHotbarSlot(inv.selected)) return "快捷栏无效";
        for (int i=0;i<inv.getContainerSize();i++) if (bound(inv.getItem(i))) return "背包内有未解绑的君王专属物品";
        if(consume && hand==null && !Crowning.wearing(p)) return "请佩戴蚀日王冠";
        if (hand!=null && !p.getItemInHand(hand).is(EclipseKing.AUTHORITY.get())) return "未持有蚀日王权";

        CompoundTag j=new CompoundTag();
        UUID tx=UUID.randomUUID();
        j.putUUID("tx",tx);
        if(round!=null) j.putUUID("raid",round);
        j.putUUID("owner",p.getUUID());
        j.putInt("selected",inv.selected);
        j.putString("phase","PREPARED");
        j.put("inventory",inv.save(new ListTag()));
        ListTag tags=new ListTag();
        for (String t:p.getTags()) if (classTag(t)) tags.add(StringTag.valueOf(t));
        j.put("tags",tags);
        try {
            if (Bridges.curios()) {
                Tag accessories=Bridges.Accessories.save(p);
                if(accessories!=null) j.put("curios",accessories);
            }
            p.getPersistentData().put(KEY,j);
            p.stopUsingItem();
            Bridges.cancelSkills(p);
            Rewards.suspend(p);
            p.getTags().removeIf(Transformation::classTag);
            if (j.contains("curios")) Bridges.Accessories.clear(p);
            if (consume) (hand==null?inv.getItem(39):p.getItemInHand(hand)).shrink(1);
            ListTag committed=inv.save(new ListTag());
            inv.clearContent();
            inv.selected=0;
            inv.setItem(0,kit(EclipseKing.WEAPON.get(),tx));
            for (int i=0;i<4;i++) inv.setItem(36+i,kit(EclipseKing.ARMOR.get(i).get(),tx));
            if (!intact(p)) throw new IllegalStateException("Equipment transaction failed");
            KingCombat.start(p,opponents);
            sync(p,true);
            j.put("inventory",committed);
            j.putString("phase","ACTIVE");
            p.refreshDimensions();
            return null;
        } catch (RuntimeException | LinkageError e) {
            LogUtils.getLogger().error("Failed eclipse transaction {}",tx,e);
            j.remove("raid");
            if (pending(p)) end(p);
            return "变身失败，请检查恢复状态";
        }
    }

    private static boolean validImage(CompoundTag j) {
        if (!j.contains("selected",Tag.TAG_INT) || !j.contains("inventory",Tag.TAG_LIST)
            || !j.contains("tags",Tag.TAG_LIST) || !Set.of("ACTIVE","PREPARED","RESTORING").contains(j.getString("phase")))
            return false;
        var seen=new HashSet<Integer>();
        for(Tag entry:(ListTag)j.get("inventory")) {
            if(!(entry instanceof CompoundTag s) || !s.contains("Slot",Tag.TAG_BYTE)) return false;
            int slot=Byte.toUnsignedInt(s.getByte("Slot"));
            if(!(slot<36 || slot>=100 && slot<=103 || slot==150) || !seen.add(slot)
                || ItemStack.of(s).isEmpty()) return false;
        }
        return true;
    }

    public static String end(ServerPlayer p) {
        if (!pending(p)) return "没有变身记录";
        if (RaidLink.marked(p)) return "讨伐期间不能主动解除王权";
        CompoundTag j=p.getPersistentData().getCompound(KEY);
        if (!j.hasUUID("owner") || !p.getUUID().equals(j.getUUID("owner")) || !j.hasUUID("tx")
            || !validImage(j)
            || !Inventory.isHotbarSlot(j.getInt("selected")) || (j.contains("curios") && !Bridges.curios()))
            return "记录异常或缺少饰品依赖，已保留原记录";
        try {
            Inventory inv=p.getInventory();
            // Preserve unexpected grants, e.g. /give. Bound gear never enters the restore image.
            if ("ACTIVE".equals(j.getString("phase"))) {
                ListTag extra=new ListTag();
                for(int i=0;i<inv.getContainerSize();i++) {
                    ItemStack s=inv.getItem(i);
                    if(!s.isEmpty() && !bound(s)) extra.add(s.save(new CompoundTag()));
                }
                j.put("extra",extra);
            }
            j.putString("phase","RESTORING");
            p.stopUsingItem();
            if (bound(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
            if (p.containerMenu!=p.inventoryMenu) p.closeContainer();
            var craft=p.inventoryMenu.getCraftSlots();
            for(int i=0;i<craft.getContainerSize();i++) if(bound(craft.getItem(i))) craft.setItem(i,ItemStack.EMPTY);
            if (j.contains("curios")) Bridges.Accessories.restore(p,j.get("curios"));
            inv.load(j.getList("inventory",Tag.TAG_COMPOUND));
            inv.selected=j.getInt("selected");
            KingCombat.remove(p);
            Rewards.restore(p);
            for (Tag t:j.getList("tags",Tag.TAG_STRING)) p.addTag(t.getAsString());
            p.getPersistentData().remove(KEY);
            p.refreshDimensions();
            for (Tag extra:j.getList("extra",Tag.TAG_COMPOUND))
                inv.placeItemBackInInventory(ItemStack.of((CompoundTag)extra));
            sync(p,false);
            return null;
        } catch (RuntimeException | LinkageError e) {
            LogUtils.getLogger().error("Eclipse recovery failed for {}",p.getUUID(),e);
            return "恢复失败，请检查日志";
        }
    }

    static void sync(ServerPlayer p, boolean on) {
        p.getInventory().setChanged();
        if (p.connection!=null && !(p instanceof net.minecraftforge.common.util.FakePlayer)) {
            p.connection.send(new ClientboundSetCarriedItemPacket(p.getInventory().selected));
            p.inventoryMenu.sendAllDataToRemote();
            KingSync.broadcast(p,on);
        }
    }
}

