package pvp.training;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class ShelfCustody {
    public static boolean denyVirtualRefit(ServerPlayer p){
        var a=p.getMainHandItem();
        if(!Training.loan(a) && !(a.hasTag() && (a.getTag().contains(TrialShelf.SEAL)||a.getTag().getBoolean(TrialShelf.MARK))))return false;
        return !TrialShelf.Guns.valid(Training.sessions.get(p.getUUID()),a);
    }
    static boolean restricted(ItemStack a){
        if(!Training.loan(a))return false;
        if(a.getTag().getBoolean(TrialShelf.MARK))return true;
        var id=ForgeRegistries.ITEMS.getKey(a.getItem());if(id==null)return false;
        if("minecraft".equals(id.getNamespace()))for(String armor:TrialShelf.ARMOR)if(armor.equals(id.getPath()))return true;
        if("farmersdelight".equals(id.getNamespace()))for(String food:TrialShelf.SNACKS)if(food.equals(id.getPath()))return true;
        return false;
    }
    private static boolean storage(ItemStack a){
        return !a.isEmpty() && (a.getItem() instanceof BundleItem || a.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent());
    }
    public static boolean reject(AbstractContainerMenu menu,ServerPlayer p,int pos,int mouse,ClickType type){
        if(menu instanceof Panel || !Training.inside(p))return false;
        ItemStack held=menu.getCarried();
        if(type==ClickType.QUICK_CRAFT && restricted(held))return true;
        if(pos<0||pos>=menu.slots.size())return false;
        var slot=menu.getSlot(pos);var target=slot.getItem();
        ItemStack incoming=type==ClickType.SWAP && (mouse==40||mouse>=0&&mouse<9)?p.getInventory().getItem(mouse):held;
        boolean own=slot.container==p.getInventory(),craftOrStorage=!own;
        if(craftOrStorage && restricted(incoming))return true;
        if(menu!=p.inventoryMenu&&type==ClickType.QUICK_MOVE&&restricted(target))return true;
        return restricted(target)&&storage(incoming)||restricted(incoming)&&storage(target);
    }
    @SubscribeEvent public static void entity(PlayerInteractEvent.EntityInteract e){
        if(Training.inside(e.getEntity())&&restricted(e.getItemStack()))e.setCanceled(true);
    }
    @SubscribeEvent public static void entitySpecific(PlayerInteractEvent.EntityInteractSpecific e){
        if(Training.inside(e.getEntity())&&restricted(e.getItemStack()))e.setCanceled(true);
    }
}
