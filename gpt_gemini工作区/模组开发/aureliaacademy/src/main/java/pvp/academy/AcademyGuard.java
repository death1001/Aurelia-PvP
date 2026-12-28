package pvp.academy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;

/** Original arena Guard stays installed. This only constrains opt-in academy sessions. */
public final class AcademyGuard {
    private static boolean lesson(Entity e){return e instanceof ServerPlayer p&&Academy.active(p);}
    private static boolean learnerOwner(Entity e){return lesson(e)||e instanceof Projectile pr&&lesson(pr.getOwner())||e instanceof OwnableEntity ow&&lesson(ow.getOwner());}
    static boolean marked(ItemStack s){return s.hasTag()&&s.getTag().hasUUID(Journey.LOAN);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void command(CommandEvent e){
        var c=e.getParseResults().getContext().getSource();
        if(!(c.getEntity() instanceof ServerPlayer p)||!Academy.active(p)||c.hasPermission(2))return;
        var parsed=e.getParseResults().getContext().getNodes();
        if(parsed.isEmpty())return;String name=parsed.get(0).getNode().getName();
        if(name.equals("academy")||name.equals("msg")||name.equals("tell")||name.equals("w")||name.equals("help"))return;
        e.setCanceled(true);Academy.msg(p,"课程中不可操作其他训练台或更改对局，请先 /academy leave。");
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void place(BlockEvent.EntityPlaceEvent e){if(lesson(e.getEntity()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void breakB(BlockEvent.BreakEvent e){if(lesson(e.getPlayer()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void block(PlayerInteractEvent.RightClickBlock e){if(lesson(e.getEntity())){e.setUseBlock(Event.Result.DENY);e.setUseItem(Event.Result.DENY);e.setCanceled(true);}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void item(PlayerInteractEvent.RightClickItem e){
        if(!lesson(e.getEntity()))return;var s=e.getItemStack();
        if(!s.hasTag()||!s.getTag().hasUUID(Journey.LOAN)||!s.getTag().getUUID(Journey.LOAN).equals(e.getEntity().getUUID()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void tap(PlayerInteractEvent.EntityInteract e){if(lesson(e.getEntity())||lesson(e.getTarget()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void touch(PlayerInteractEvent.EntityInteractSpecific e){if(lesson(e.getEntity())||lesson(e.getTarget()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void pickup(EntityItemPickupEvent e){if(lesson(e.getEntity())||marked(e.getItem().getItem()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true) public void toss(ItemTossEvent e){if(lesson(e.getPlayer())||marked(e.getEntity().getItem()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void spawn(EntityJoinLevelEvent e){if(!e.getLevel().isClientSide()&&e.getEntity() instanceof ItemEntity item&&marked(item.getItem()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void hurt(LivingAttackEvent e){
        if(lesson(e.getEntity())){e.setCanceled(true);return;}
        if((learnerOwner(e.getSource().getEntity())||learnerOwner(e.getSource().getDirectEntity()))){
            var dealer=e.getSource().getEntity();String owner=dealer==null?"":dealer.getUUID().toString();
            if(dealer instanceof Projectile pr&&pr.getOwner()!=null)owner=pr.getOwner().getUUID().toString();
            if(!e.getEntity().getTags().contains("academy.owner."+owner))e.setCanceled(true);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void xp(PlayerXpEvent.PickupXp e){if(lesson(e.getEntity()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void drops(LivingDropsEvent e){if(lesson(e.getEntity()))e.getDrops().clear();}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p&&Academy.active(p)){e.setCanceled(true);p.setHealth(1);Journey.session(p).putBoolean("recover",true);}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void mounting(EntityMountEvent e){if(e.isMounting()&&lesson(e.getEntityMounting()))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void menus(PlayerContainerEvent.Open e){
        if(e.getEntity() instanceof ServerPlayer p&&Academy.active(p)&&p.containerMenu!=p.inventoryMenu){
            // Reject exterior storage and vanilla block menus; mod refit uses its own non-storage screen.
            if(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu||p.containerMenu.getClass().getName().equals("pvp.training.Panel"))p.closeContainer();
        }
    }
}
