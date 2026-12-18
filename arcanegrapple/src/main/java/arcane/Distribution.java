package arcane;

import net.minecraft.commands.Commands;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;

public final class Distribution {
    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.BooleanValue AUTO=B.define("autoGive",true);
    private static final ForgeConfigSpec.BooleanValue KEEP=B.define("keepOnDeath",true);
    static final ForgeConfigSpec CONFIG=B.build();
    private static final String JOIN="arcanegrapple.joined",SAVED="arcanegrapple.saved",WAIT="arcanegrapple.wait";
    private static CompoundTag data(ServerPlayer p){
        var root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG))root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
    private static boolean has(ServerPlayer p){
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(Arcane.GUN.get()))return true;
        return p.containerMenu.getCarried().is(Arcane.GUN.get());
    }
    private static boolean insert(ServerPlayer p,ItemStack stack){
        int slot=p.getInventory().getFreeSlot();
        if(slot<0)return false;
        p.getInventory().setItem(slot,stack);
        p.inventoryMenu.broadcastChanges();
        return true;
    }
    private static void restore(ServerPlayer p,boolean issue){
        var tag=data(p);
        var list=tag.getList(SAVED,Tag.TAG_COMPOUND);
        while(!list.isEmpty()){
            var item=ItemStack.of(list.getCompound(0));
            if(!item.isEmpty()&&!insert(p,item))return;
            list.remove(0);
        }
        tag.remove(SAVED);
        if(issue||tag.getBoolean(WAIT)){
            if(has(p)||insert(p,new ItemStack(Arcane.GUN.get())))tag.remove(WAIT);
            else tag.putBoolean(WAIT,true);
        }
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("grapple").requires(s->s.hasPermission(2))
            .then(Commands.literal("giveall").executes(c->{
                int n=0,waiting=0;
                for(var p:c.getSource().getServer().getPlayerList().getPlayers()){
                    Grapples.reset(p);
                    restore(p,true);
                    if(has(p))n++;else waiting++;
                }
                String result="勾爪已就绪 "+n+" 人，等待背包空位 "+waiting+" 人";
                c.getSource().sendSuccess(()->Component.literal(result),true);
                return n;
            })));
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var tag=data(p);
            restore(p,AUTO.get()&&!tag.getBoolean(JOIN));
            tag.putBoolean(JOIN,true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void death(LivingDeathEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        Grapples.reset(p);
        if(!KEEP.get()||p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)||p.isSpectator())return;
        var inv=p.getInventory();
        var tag=data(p);
        var list=tag.getList(SAVED,Tag.TAG_COMPOUND);
        for(int i=0;i<inv.getContainerSize();i++){
            if(inv.getItem(i).is(Arcane.GUN.get()))list.add(inv.removeItemNoUpdate(i).save(new CompoundTag()));
        }
        if(p.containerMenu.getCarried().is(Arcane.GUN.get())){
            list.add(p.containerMenu.getCarried().save(new CompoundTag()));
            p.containerMenu.setCarried(ItemStack.EMPTY);
        }
        if(!list.isEmpty())tag.put(SAVED,list);
    }
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p)restore(p,AUTO.get()&&!e.isEndConquered());
    }
    @SubscribeEvent public void retry(TickEvent.PlayerTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p&&p.isAlive()&&p.tickCount%10==0){
            var tag=data(p);
            if(tag.contains(SAVED)||tag.getBoolean(WAIT))restore(p,false);
        }
    }
}