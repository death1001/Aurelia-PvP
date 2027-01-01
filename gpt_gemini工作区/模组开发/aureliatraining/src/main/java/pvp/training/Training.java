package pvp.training;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;


@Mod("aureliatraining")
public final class Training {
    static final String DIM="aurelia:training_ground", DUMMY="aurelia_training_dummy", LOAN="AureliaTrainingLoan";
    private static final String LOAN_SESSION="AureliaTrainingLeaseV1";
    private static final Map<UUID,Bridge> cloneBridge=new HashMap<>();
    private static boolean custody(ServerPlayer p){
        var n=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        return n.getBoolean(LOAN_SESSION)||n.contains(Armory.STASH)||n.getBoolean(Practice.SKILLS_DIRTY);
    }
    private static final net.minecraft.resources.ResourceLocation WORLD=net.minecraft.resources.ResourceLocation.parse(DIM);
    static final Map<UUID,Practice> sessions=new HashMap<>();
    public Training(){MinecraftForge.EVENT_BUS.register(this);MinecraftForge.EVENT_BUS.register(Bridge.class);MinecraftForge.EVENT_BUS.register(new Guard());MinecraftForge.EVENT_BUS.register(ShelfCustody.class);}
    static boolean inside(Entity e){return WORLD.equals(e.level().dimension().location());}
    static boolean allowed(ServerPlayer p){
        if(!inside(p)||!p.isAlive()||p.isSpectator())return false;
        var b=p.getScoreboard();
        var o=b.getObjective("alba");
        if(o==null||!b.hasPlayerScore("#state",o))return false;
        int state=b.getOrCreatePlayerScore("#state",o).getScore();
        return state==0;
    }
    public static boolean odmAllowed(ServerPlayer p){
        if(!inside(p))return true;
        if(!allowed(p))return false;
        var s=sessions.get(p.getUUID());
        if(s==null)return false;
        if(s.games.active())return s.games.mode==2||s.games.mode==3;
        return !s.arena.active()||!s.arena.protectedNow();
    }
    static boolean credited(Practice s,Entity cause){
        return cause!=null && (cause==s.player||cause==s.armory.mini||pvp.classskills.core.PvpCombatUtil.resolveOwner(cause)==s.player);
    }
    static boolean loan(ItemStack a){return a.hasTag() && a.getTag().hasUUID(LOAN);}
    static boolean reclaim(ServerPlayer p,boolean keepMenu){
        var practice=sessions.get(p.getUUID());
        if((practice!=null||custody(p))&&!Armory.stopFor(p,practice==null?null:practice.armory))return false;
        if(practice!=null){
            p.stopUsingItem();
            if(inside(p))p.stopRiding();
            practice.armory.cleanupAfterStop();practice.sweep();
        }
        removeLoans(p,keepMenu);
        if(practice==null||Bridge.prefs(p).contains(Armory.STASH))Armory.clearJewels(p);
        if(!keepMenu && !allowed(p)){
            Practice.clearDirtySkills(p);
            if(!Bridge.prefs(p).contains(Armory.STASH)&&!Bridge.prefs(p).getBoolean(Practice.SKILLS_DIRTY))
                Bridge.prefs(p).remove(LOAN_SESSION);
        }
        return !Bridge.prefs(p).contains(Armory.STASH);
    }
    static void removeLoans(ServerPlayer p,boolean keepMenu){
        var current=sessions.get(p.getUUID());if(current!=null){current.rangeTicket=null;current.rangeModel=null;}
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            var a=inv.getItem(i);
            if(loan(a) && (!keepMenu || !a.is(Items.NETHER_STAR)))inv.setItem(i,ItemStack.EMPTY);
        }
        var cursor=p.containerMenu.getCarried();
        if(loan(cursor))p.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=1;i<=4;i++){
            var slot=p.inventoryMenu.getSlot(i);
            if(loan(slot.getItem()))slot.set(ItemStack.EMPTY);
        }
    }
    static boolean lend(Practice s,Item item,int count){
        var p=s.player;var inv=p.getInventory();
        if(!allowed(p)||item==null||item==Items.AIR)return false;
        for(int i=0;i<inv.getContainerSize();i++){
            var a=inv.getItem(i);
            if(loan(a)&&a.is(item)){
                if(count>1)a.setCount(Math.min(count,a.getMaxStackSize()));
                return true;
            }
        }
        int index=inv.getFreeSlot();
        if(index<0){s.msg("§e背包已满，请先腾出空位。可用 /train 打开菜单。");return false;}
        var stack=new ItemStack(item,count);
        stack.getOrCreateTag().putUUID(LOAN,p.getUUID());
        if(item==Items.NETHER_STAR)stack.setHoverName(Component.literal("§b✦ 演武手册 §7· 右键打开"));
        else s.issued.add(item);
        inv.setItem(index,stack);
        inv.setChanged();
        p.inventoryMenu.broadcastChanges();
        return true;
    }
    static Practice enter(ServerPlayer p){
        var s=new Practice(p);sessions.put(p.getUUID(),s);
        Bridge.prefs(p).putBoolean(LOAN_SESSION,true);
        lend(s,Items.NETHER_STAR,1);
        s.msg("§6✦ 英灵演武场 §f右键下界之星或输入 §b/train §f打开控制台，离场自动归还借物。");
        return s;
    }
    static boolean leave(ServerPlayer p){
        var s=sessions.get(p.getUUID());
        if(s!=null&&s.player!=p)return false;
        if(s!=null&&!s.armory.stop())return false;
        if(s!=null)sessions.remove(p.getUUID());
        if(p.containerMenu instanceof Panel)p.closeContainer();
        if(s!=null){
            p.stopUsingItem();
            if(inside(p))p.stopRiding();
            s.games.end(false);s.arena.end(false);
            s.clearTargets();s.clearSkills();s.armory.cleanupAfterStop();s.bridge.restore(p);
            for(var other:sessions.values())if(other.arena.invite==s)other.arena.invite=null;
            for(var item:s.issued)p.getCooldowns().removeCooldown(item);
            s.issued.clear();
            removeLoans(p,false);
            if(Bridge.prefs(p).contains(Armory.STASH))Armory.clearJewels(p);
            Practice.clearDirtySkills(p);
            if(!Bridge.prefs(p).contains(Armory.STASH)&&!Bridge.prefs(p).getBoolean(Practice.SKILLS_DIRTY))
                Bridge.prefs(p).remove(LOAN_SESSION);
            return !custody(p);
        }
        return reclaim(p,false);
    }
    @SubscribeEvent public void externalContainer(PlayerContainerEvent.Open e){
        if(e.getEntity() instanceof ServerPlayer p && inside(p) && !(e.getContainer() instanceof Panel) && e.getContainer()!=p.inventoryMenu)
            TrialShelf.clear(p);
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("train").then(Commands.literal("snap").executes(c->{
            var session=sessions.get(c.getSource().getPlayerOrException().getUUID());
            return session==null?0:session.armory.snap();
        })).executes(c->{
            var p=c.getSource().getPlayerOrException();
            if(!allowed(p)){p.sendSystemMessage(Component.literal("§e请在候场时用 /trigger training 进入演武场。"));return 0;}
            request(p,0);return 1;
        }));
    }
    static void request(ServerPlayer p,int page){
        if(!allowed(p))return;
        var s=sessions.get(p.getUUID());
        if(s==null)s=enter(p);
        s.nextPage=s.games.active()?10:s.arena.active()?7:page;
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var s=sessions.get(p.getUUID());
        if(!allowed(p)){
            if(s!=null)leave(p);
            // Mounted or returning equipment may arrive after the dimension event.
            else if((p.tickCount+p.getId())%20==0){
                if(custody(p))reclaim(p,false);else removeLoans(p,false);
            }
            return;
        }
        if(s==null)s=enter(p);
        s.tick();
        if(s.nextPage>=0 && s.time()-s.lastMenu>=2){
            int page=s.nextPage;s.nextPage=-1;s.lastMenu=s.time();
            Panel.open(s,page);
        }
    }
    @SubscribeEvent public void right(PlayerInteractEvent.RightClickItem e){
        if(e.getEntity() instanceof ServerPlayer sp && inside(sp)){
            var s=sessions.get(sp.getUUID());
            if(s!=null && s.games.active() && !e.getItemStack().is(Items.NETHER_STAR)){
                int g=s.games.mode;
                if(g<2||g==6||g==8||g==9&&(!s.games.ready()||!Games.special(e.getItemStack()))) {e.setCanceled(true);return;}
            }
        }
        if(e.getEntity() instanceof ServerPlayer p && loan(e.getItemStack()) && e.getItemStack().is(Items.NETHER_STAR)){
            request(p,0);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    @SubscribeEvent public void block(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!allowed(p))return;
        var b=e.getPos();
        int page=-1;
        if(loan(e.getItemStack())&&e.getItemStack().is(Items.NETHER_STAR))page=0;
        else if(Math.abs(b.getX())==29 && b.getY()>=225 && b.getY()<=228 && Math.abs(b.getZ())<=24 && Math.abs(b.getZ())>=8)page=b.getX()<0?1:2;
        else if(b.getX()*b.getX()+(b.getZ()+11)*(b.getZ()+11)<=100 && b.getY()>=224)page=0;
        if(page>=0){request(p,page);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);}
    }
    @SubscribeEvent public void use(PlayerInteractEvent.EntityInteract e){
        if(e.getEntity() instanceof ServerPlayer p && dummy(e.getTarget())){
            request(p,3);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    static boolean dummy(Entity m){return m instanceof net.minecraft.world.entity.Mob && m.getTags().contains(DUMMY)&&inside(m);}
    static Practice owner(Entity m){
        return m.getPersistentData().hasUUID("trainer")?sessions.get(m.getPersistentData().getUUID("trainer")):null;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void attack(LivingAttackEvent e){
        if(e.getEntity() instanceof ServerPlayer p && inside(p)){
            var b=sessions.get(p.getUUID());
            if(!allowed(p))return;
            var cause=e.getSource().getEntity();
            if(cause!=null)cause=pvp.classskills.core.PvpCombatUtil.resolveOwner(cause);
            var aGame=cause instanceof ServerPlayer source?sessions.get(source.getUUID()):null;
            if(b!=null && b.games.multi()){
                var g=b.games;var rival=aGame==null?null:aGame.games;
                if(!g.opposed(rival)||!Games.special(aGame.player.getMainHandItem())){e.setCanceled(true);return;}
                if(g.mode==8){
                    e.setCanceled(true);
                    if(e.getSource().getDirectEntity()==aGame.player && p.distanceToSqr(aGame.player)<36 && b.time()>=g.peakTick){
                        g.peakTick=b.time()+10;
                        var d=p.position().subtract(aGame.player.position()).multiply(1,0,1).normalize();
                        p.push(d.x*1.25,.43,d.z*1.25);p.hurtMarked=true;
                    }
                }
                return;
            }
            if(b==null || !b.arena.active() || b.arena.protectedNow() ||
                cause!=null && cause!=p && (!(cause instanceof ServerPlayer a) || !Arena.versus(sessions.get(a.getUUID()),b)))e.setCanceled(true);
            return;
        }
        if(!dummy(e.getEntity()))return;
        var s=owner(e.getEntity());
        if(s==null||!allowed(s.player)||!credited(s,e.getSource().getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent public void knockback(LivingKnockBackEvent e){
        if(e.getEntity() instanceof ServerPlayer p && inside(p)){
            var b=sessions.get(p.getUUID());
            if(b!=null && b.arena.active() && b.arena.protectedNow())e.setCanceled(true);
        }
    }
    @SubscribeEvent public void protection(MobEffectEvent.Applicable e){
        if(e.getEntity() instanceof ServerPlayer p && inside(p) && Arena.lobby(e.getEffectInstance())){
            var s=sessions.get(p.getUUID());
            if(s!=null && (s.arena.active()||s.games.multi()) && allowed(p))e.setResult(Event.Result.DENY);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void damage(LivingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer p && allowed(p)){
            var b=sessions.get(p.getUUID());
            if(b!=null && b.games.multi()){
                if(b.games.mode==8||!b.games.ready()||e.getAmount()>=p.getHealth()){
                    e.setCanceled(true);
                    var src=e.getSource().getEntity();
                    var a=src==null?null:sessions.get(src.getUUID());
                    if(b.games.mode==9)b.games.down(a==null?null:a.games);
                }
                return;
            }
            if(b==null || !b.arena.active() || b.arena.protectedNow()){e.setCanceled(true);return;}
            if(e.getAmount()>=p.getHealth()){
                e.setCanceled(true);
                var src=e.getSource().getEntity();
                b.arena.down(src==null?null:sessions.get(src.getUUID()));
            }
            return;
        }
        if(!dummy(e.getEntity()))return;
        var s=owner(e.getEntity());
        if(s!=null && credited(s,e.getSource().getEntity()) && e.getAmount()>0){
            if(!s.games.hit(e.getAmount(),e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow)){e.setCanceled(true);return;}
            long pause=s.time()-s.meter.last;
            if(pause>=100)s.bestCombo=0;
            s.combo=pause<=30?s.combo+1:1;
            s.bestCombo=Math.max(s.combo,s.bestCombo);
            s.meter.hit(s.time(),e.getAmount());
            e.getEntity().setCustomName(Component.literal(s.meter.brief()));
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p && inside(p) && sessions.containsKey(p.getUUID())){
            var b=sessions.get(p.getUUID());
            e.setCanceled(true);p.setHealth(p.getMaxHealth());
            if(b.games.multi())b.games.down(null);else if(b.arena.active())b.arena.down(null);
        }else if(dummy(e.getEntity())){
            e.setCanceled(true);
            e.getEntity().setHealth(e.getEntity().getMaxHealth());
        }
    }
    @SubscribeEvent public void drops(LivingDropsEvent e){
        if(dummy(e.getEntity()))e.getDrops().clear();
        else if(e.getEntity() instanceof ServerPlayer)e.getDrops().removeIf(i->loan(i.getItem()));
    }
    @SubscribeEvent public void join(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide)return;
        if(e.getEntity() instanceof ItemEntity item && loan(item.getItem()))e.setCanceled(true);
        if(e.loadedFromDisk() && (dummy(e.getEntity()) || inside(e.getEntity()) && e.getEntity().getTags().contains("aurelia_range_mark")))e.setCanceled(true);
        if(inside(e.getEntity()) && e.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a
            && a.getOwner() instanceof ServerPlayer p && sessions.containsKey(p.getUUID()) && loan(p.getMainHandItem())){
            a.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        }
    }
    @SubscribeEvent public void explosion(net.minecraftforge.event.level.ExplosionEvent.Detonate e){
        if(e.getLevel().dimension().location().toString().equals(DIM))e.getAffectedBlocks().clear();
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)leave(p);}
    @SubscribeEvent public void dim(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)leave(p);}
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)reclaim(p,false);}
    @SubscribeEvent public void clone(PlayerEvent.Clone e){
        // The Forge/Curios clone handlers still own the capabilities here. Never restore a
        // real accessory onto the discarded entity or consume its persisted stash.
        if(!e.isWasDeath() && e.getOriginal() instanceof ServerPlayer old && e.getEntity() instanceof ServerPlayer copy){
            var s=sessions.remove(old.getUUID());
            if(s!=null){
                s.games.end(false);s.arena.end(false);s.clearTargets();s.armory.recall();s.sweep();
                cloneBridge.put(copy.getUUID(),s.bridge);
                for(var other:sessions.values())if(other.arena.invite==s)other.arena.invite=null;
            }
            if(s!=null||custody(old)){
                Bridge.prefs(copy).putBoolean(LOAN_SESSION,true);
                var original=Bridge.prefs(old);
                if(original.contains(Armory.STASH))Bridge.prefs(copy).put(Armory.STASH,original.getCompound(Armory.STASH).copy());
                if(original.getBoolean(Practice.SKILLS_DIRTY))Bridge.prefs(copy).putBoolean(Practice.SKILLS_DIRTY,true);
            }
            return;
        }
        if(e.getOriginal() instanceof ServerPlayer old && sessions.containsKey(old.getUUID())){
            leave(old);
            if(e.getEntity() instanceof ServerPlayer copy){
                var original=Bridge.prefs(old);
                if(original.contains(Armory.STASH))Bridge.prefs(copy).put(Armory.STASH,original.getCompound(Armory.STASH).copy());
                else Bridge.prefs(copy).remove(Armory.STASH);
                if(original.getBoolean(Practice.SKILLS_DIRTY))Bridge.prefs(copy).putBoolean(Practice.SKILLS_DIRTY,true);
                else Bridge.prefs(copy).remove(Practice.SKILLS_DIRTY);
            }
        }
        if(e.getEntity() instanceof ServerPlayer p)reclaim(p,false);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p && e.isEndConquered()){
            var bridge=cloneBridge.remove(p.getUUID());
            if(custody(p)&&reclaim(p,false)&&bridge!=null)bridge.restore(p);
        }
    }
    @SubscribeEvent public void onClassSkillCast(pvp.classskills.ClassSkillCastEvent e){
        var p=e.getPlayer();
        if(p==null||!inside(p))return;
        var s=sessions.get(p.getUUID());
        if(s==null||!allowed(p))return;
        if((s.games.active() && s.games.mode!=3 && s.games.mode!=5) || s.arena.protectedNow()){e.setCanceled(true);return;}
        e.setCooldownTicks(s.scaledCooldown(e.getCooldownTicks()));
    }
    @SubscribeEvent public void stopping(net.minecraftforge.event.server.ServerStoppingEvent e){
        for(var s:List.copyOf(sessions.values()))leave(s.player);
    }
    @SubscribeEvent public void stopped(ServerStoppedEvent e){sessions.clear();cloneBridge.clear();Games.clearCache();}
}
