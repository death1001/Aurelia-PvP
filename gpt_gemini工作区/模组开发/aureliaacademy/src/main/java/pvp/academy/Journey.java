package pvp.academy;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Journal lives in ForgeData.PlayerPersisted beside this player's vanilla inventory. 
 * Both are written by the same atomic player-.dat replacement; there is never a second world chest/copy.
 * Escrow occurs exclusively at explicitly confirmed enter, from idle lobby, with an empty cursor.
 * No storing/replaying full entity NBT or plugin capabilities. */
final class Journey {
    static final String KEY="AureliaAcademyEscrow_v1", HISTORY="AureliaAcademyHistory_v1", LOAN="AureliaAcademyLoan";
    // Both installed native mods store absolute OVERWORLD ticks, not remaining ticks.
    // Preserve key absence too. Never take a new snapshot when a player switches halls.
    private static final String CD_RECORD="nativeCooldowns";
    private static final String[] CDS={"AureliaAfterstepFullAt","guandao_cd1","guandao_cd2","guandao_cd3"};
    private static CompoundTag captureCooldowns(ServerPlayer p){
        var original=new CompoundTag();var nativeData=p.getPersistentData();
        for(String key:CDS){var value=nativeData.get(key);if(value!=null)original.put(key,value.copy());}
        return original;
    }
    static void freshPracticeCooldowns(ServerPlayer p,int hall){
        var escrow=session(p);
        if(escrow==null||!escrow.contains(CD_RECORD,Tag.TAG_COMPOUND))return;
        var data=p.getPersistentData();
        if(hall==1&&escrow.contains("nativeStamina",Tag.TAG_FLOAT)){var ep=stamina(p);if(ep!=null){ep.setStamina(ep.getMaxStamina());ep.setStaminaRegenAwaitTicks(0);}}
        else if(hall==2)for(int i=1;i<CDS.length;i++)data.remove(CDS[i]);
    }
    private static void restoreCooldowns(ServerPlayer p,CompoundTag escrow){
        if(!escrow.contains(CD_RECORD,Tag.TAG_COMPOUND))return; // Older journal, no baseline to restore.
        var original=escrow.getCompound(CD_RECORD);var data=p.getPersistentData();
        for(String key:CDS){
            var value=original.get(key);
            if(value==null)data.remove(key);else data.put(key,value.copy());
        }
    }
    private static CompoundTag persisted(ServerPlayer p){
        CompoundTag root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG,Tag.TAG_COMPOUND))root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
    static CompoundTag session(ServerPlayer p){var r=persisted(p);return r.contains(KEY,Tag.TAG_COMPOUND)?r.getCompound(KEY):null;}
    static CompoundTag history(ServerPlayer p){var r=persisted(p);if(!r.contains(HISTORY,Tag.TAG_COMPOUND))r.put(HISTORY,new CompoundTag());return r.getCompound(HISTORY);}
    static yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch stamina(ServerPlayer p){return yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(p,yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch.class);}
    static boolean start(ServerPlayer p){
        if(session(p)!=null||p.containerMenu!=p.inventoryMenu||!p.inventoryMenu.getCarried().isEmpty()||p.isUsingItem()||p.isPassenger()||p.isSleeping()||!p.isAlive()||p.isCreative()||p.isSpectator())return false;
        for(int i=1;i<=4;i++)if(!p.inventoryMenu.getSlot(i).getItem().isEmpty())return false;
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            ItemStack st=p.getInventory().getItem(i);
            if(st.hasTag()&&(st.getTag().contains("AureliaTrainingLoan")||st.getTag().contains(LOAN)))return false;
        }
        var n=new CompoundTag();n.putUUID("owner",p.getUUID());n.put("originalInventory",p.getInventory().save(new ListTag()));
        n.putInt("slot",p.getInventory().selected);n.putFloat("hp",p.getHealth());n.putFloat("abs",p.getAbsorptionAmount());
        n.putInt("xpLv",p.experienceLevel);n.putInt("xpTotal",p.totalExperience);n.putFloat("xpProgress",p.experienceProgress);
        n.put(CD_RECORD,captureCooldowns(p));var ep=stamina(p);if(ep!=null){n.putFloat("nativeStamina",ep.getStamina());n.putInt("nativeStaminaWait",ep.getStaminaRegenAwaitTicks());}
        var food=new CompoundTag();p.getFoodData().addAdditionalSaveData(food);n.put("food",food);
        n.putInt("hall",-1);n.putInt("last",-1);n.putInt("step",0);
        persisted(p).put(KEY,n);p.getInventory().clearContent();p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();return true;
    }
    static void restore(ServerPlayer p){
        var n=session(p);
        if(n==null||!n.hasUUID("owner")||!p.getUUID().equals(n.getUUID("owner"))||!n.contains("originalInventory",Tag.TAG_LIST))return;
        // All current slots are the isolated lesson inventory, never the originals.
        p.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=1;i<=4;i++)p.inventoryMenu.getSlot(i).set(ItemStack.EMPTY);
        if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
        restoreCooldowns(p,n);
        p.getInventory().load(n.getList("originalInventory",Tag.TAG_COMPOUND));p.getInventory().selected=n.getInt("slot");
        var ep=stamina(p);if(ep!=null&&n.contains("nativeStamina",Tag.TAG_FLOAT)){ep.setStamina(n.getFloat("nativeStamina"));ep.setStaminaRegenAwaitTicks(Math.max(0,n.getInt("nativeStaminaWait")));}
        p.setHealth(Math.min(n.getFloat("hp"),p.getMaxHealth()));p.setAbsorptionAmount(n.getFloat("abs"));
        p.experienceLevel=n.getInt("xpLv");p.totalExperience=n.getInt("xpTotal");p.experienceProgress=n.getFloat("xpProgress");
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetExperiencePacket(p.experienceProgress,p.totalExperience,p.experienceLevel));
        p.getFoodData().readAdditionalSaveData(n.getCompound("food"));p.clearFire();p.fallDistance=0;
        p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();persisted(p).remove(KEY);
    }
    static void cloneRecord(ServerPlayer old,ServerPlayer now){
        CompoundTag source=persisted(old),dest=persisted(now);
        if(source.contains(KEY))dest.put(KEY,source.getCompound(KEY).copy());
        if(source.contains(HISTORY))dest.put(HISTORY,source.getCompound(HISTORY).copy());
    }
    private Journey(){}
}