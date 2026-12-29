package test;

import java.io.File;
import java.util.*;
import java.lang.reflect.Method;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class ReplicaWitness {
    static final boolean ON=Boolean.getBoolean("king.replica.verify");
    static final String STAT="eclipseking:malga_crown_settled";
    static volatile boolean done;
    static volatile int request;
    static int tick, checks, first, second;
    static Item trueItem, fakeItem;
    static boolean held;
    static Method mouse;
    static void must(boolean b,String label){if(!b)throw new AssertionError(label);checks++;System.out.println("REPLICA OK "+label);}
    static void error(Throwable failure){System.err.println("REPLICA FAILED "+failure);failure.printStackTrace();done=true;}
    static ResourceLocation id(String name){return ResourceLocation.parse(name);}
    static boolean crowned(ServerPlayer p){return p.getPersistentData().contains("eclipseking:trial_v1");}
    static PlayerPatch<?> patch(net.minecraft.world.entity.player.Player p){return EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);}
    static List<ItemEntity> prizes(ServerPlayer p){return p.serverLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(18),i->i.getItem().is(trueItem)||i.getItem().is(fakeItem));}
    static void clearDrops(ServerPlayer p){for(var drop:prizes(p))drop.discard();}
    static LivingEntity spawn(ServerPlayer p){var type=ForgeRegistries.ENTITY_TYPES.getValue(id("malga:ashen_grand_duke"));if(type==null)throw new AssertionError("missing formal Malga");var mob=(Mob)type.create(p.serverLevel());if(mob==null)throw new AssertionError("Duke create");mob.setNoAi(true);mob.setPos(p.getX()+2,p.getY(),p.getZ());p.serverLevel().addFreshEntity(mob);return mob;}
    static void dropTests(ServerPlayer p)throws Exception{
        Class<?> clazz=Class.forName("pvp.eclipseking.MalgaCrownReward");
        Method choose=clazz.getDeclaredMethod("genuine",RandomSource.class);choose.setAccessible(true);var rng=RandomSource.create(20261229);
        int real=0;for(int n=0;n<20000;n++)if((boolean)choose.invoke(null,rng))real++;
        must(real>9700&&real<10300,"deterministic RNG 20000 true="+real+" fake="+(20000-real));
        var cause=p.damageSources().playerAttack(p);
        // Real mob death, direct and owner-attributed damage, actual world drops (not just mock event).
        for(int n=0;n<24;n++){
            var duke=spawn(p);duke.setHealth(1);boolean hurt=duke.hurt(cause,100);
            must(hurt&&duke.isDeadOrDying(),"genuine Duke death "+n);
            var out=prizes(p);must(out.size()==1&&out.get(0).getItem().getCount()==1,"one exclusive crown "+n);
            if(out.get(0).getItem().is(trueItem))first++;else second++;
            must(duke.getPersistentData().getBoolean(STAT),"persistent settlement "+n);
            var duplicate=new LivingDropsEvent(duke,cause,new ArrayList<>(),0,true);
            clazz.getMethod("reward",LivingDropsEvent.class).invoke(null,duplicate);
            must(duplicate.getDrops().isEmpty(),"repeat suppressed "+n);
            if(n==0){CompoundTag tag=duke.saveWithoutId(new CompoundTag());var restored=spawn(p);restored.load(tag);var replay=new LivingDropsEvent(restored,cause,new ArrayList<>(),0,true);clazz.getMethod("reward",LivingDropsEvent.class).invoke(null,replay);must(restored.getPersistentData().getBoolean(STAT)&&replay.getDrops().isEmpty(),"saved/reloaded death marker");restored.discard();}
            clearDrops(p);duke.discard();
        }
        must(first>0&&second>0,"actual drops true="+first+" fake="+second);
        var admin=spawn(p);admin.kill();must(prizes(p).isEmpty(),"administrative kill no drop");admin.discard();
        var reset=spawn(p);reset.setHealth(reset.getMaxHealth());reset.discard();must(prizes(p).isEmpty(),"discard/reset no drop");
        var other=EntityType.COW.create(p.serverLevel());other.setPos(p.position());p.serverLevel().addFreshEntity(other);other.hurt(cause,100);must(prizes(p).isEmpty(),"unrelated mob no crown");other.discard();
        var denied=spawn(p);denied.setHealth(1);p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false,p.server);denied.hurt(cause,100);must(prizes(p).isEmpty(),"doMobLoot false respected");denied.discard();p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(true,p.server);
        var projectile=spawn(p);projectile.setHealth(1);var arrow=new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(),p);projectile.hurt(p.damageSources().arrow(arrow,p),100);must(projectile.isDeadOrDying()&&prizes(p).size()==1,"projectile owner receives one crown");clearDrops(p);projectile.discard();
        p.setGameMode(GameType.CREATIVE);var creative=spawn(p);creative.setHealth(1);creative.hurt(cause,100);creative.discard();must(prizes(p).isEmpty(),"creative or administrative attack no crown");p.setGameMode(GameType.SURVIVAL);
        System.out.println("REPLICA DROP PASS");
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
        if(!ON||done||event.phase!=TickEvent.Phase.END||!event.getServer().isSingleplayer()||event.getServer().getPlayerCount()!=1)return;
        var p=event.getServer().getPlayerList().getPlayers().get(0);var s=event.getServer();
        try{
            if(++tick==30){trueItem=ForgeRegistries.ITEMS.getValue(id("eclipseking:authority"));fakeItem=ForgeRegistries.ITEMS.getValue(id("eclipseking:authority_replica"));must(trueItem!=null&&fakeItem!=null&&trueItem!=fakeItem,"registered independent IDs");must(!(fakeItem instanceof Equipable)&&trueItem instanceof Equipable,"replica cannot equip");must(fakeItem.getDefaultAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty()&&fakeItem.getDefaultAttributeModifiers(EquipmentSlot.HEAD).isEmpty(),"replica has no modifiers");p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.getInventory().selected=0;p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(fakeItem));p.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);request=1;}
            if(tick==48){must(!patch(p).isEpicFightMode(),"server vanilla mode");request=2;}
            if(tick==70){must(p.getMainHandItem().is(fakeItem)&&p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()&&!crowned(p)&&!patch(p).isEpicFightMode(),"vanilla right click inert");request=3;}
            if(tick==90){must(patch(p).isEpicFightMode(),"server epic mode");request=2;}
            if(tick==130)request=5;
            if(tick==180){must(p.getMainHandItem().is(fakeItem)&&p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()&&!crowned(p)&&patch(p).isEpicFightMode(),"battle right click inert after full ritual window");p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(fakeItem));}
            if(tick==270){must(!crowned(p)&&p.getItemBySlot(EquipmentSlot.HEAD).is(fakeItem),"forced head slot never coronates");p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(trueItem));request=1;}
            if(tick==284){request=2;}
            if(tick==380){must(crowned(p)&&p.getMainHandItem().is(ForgeRegistries.ITEMS.getValue(id("eclipseking:halberd"))),"genuine crown normal coronation");s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"eclipseking off "+p.getScoreboardName());}
            if(tick==396){must(!crowned(p),"true coronation revert");p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(fakeItem));p.getInventory().setItem(1,new ItemStack(trueItem));request=4;}
            if(tick==440){dropTests(p);System.out.println("REPLICA WITNESS PASS checks="+checks);done=true;}
        }catch(Throwable t){error(t);}
    }
    static void button(Minecraft mc,int action)throws Exception{
        if(mouse==null){for(var m:MouseHandler.class.getDeclaredMethods())if(Arrays.equals(m.getParameterTypes(),new Class<?>[]{long.class,int.class,int.class,int.class})){mouse=m;break;}if(mouse==null)throw new AssertionError("GLFW callback");mouse.setAccessible(true);}
        mouse.invoke(mc.mouseHandler,mc.getWindow().getWindow(),1,action,0);
    }
    static void capture(Minecraft mc,String name){Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),name,mc.getMainRenderTarget(),message->{});}
    static int captureTimer;
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(!ON||e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();if(done){mc.stop();return;}if(mc.player==null||mc.level==null)return;
        try{
            if(held){button(mc,0);held=false;}
            switch(request){
                case 1 -> {mc.setWindowActive(true);patch(mc.player).toVanillaMode(true);request=0;}
                case 2 -> {button(mc,1);held=true;request=0;}
                case 3 -> {patch(mc.player).toEpicFightMode(true);request=0;}
                case 5 -> { var c=Class.forName("pvp.hud.client.BattlePanel");var m=c.getDeclaredMethod("showing",Minecraft.class);m.setAccessible(true);must((boolean)m.invoke(null,mc),"replica preserves unified battle panel");capture(mc,"replica_battle.png");request=0;}
                case 4 -> {
                    var a=mc.getItemRenderer().getItemModelShaper().getItemModel(trueItem);var b=mc.getItemRenderer().getItemModelShaper().getItemModel(fakeItem);
                    var directions=new ArrayList<Direction>(Arrays.asList(Direction.values()));directions.add(null);
                    for(Direction d:directions){var x=a.getQuads(null,d,RandomSource.create(1));var y=b.getQuads(null,d,RandomSource.create(1));must(x.size()==y.size(),"same baked crown quad count "+d);for(int i=0;i<x.size();i++)if(!Arrays.equals(x.get(i).getVertices(),y.get(i).getVertices()))throw new AssertionError("different baked crown vertices");}
                    for(var context:ItemDisplayContext.values())must(a.getTransforms().getTransform(context).equals(b.getTransforms().getTransform(context)),"identical transform "+context);
                    must(a.getParticleIcon()==b.getParticleIcon(),"identical particle sprite");
                    var tooltip=new ItemStack(fakeItem).getTooltipLines(mc.player,TooltipFlag.Default.NORMAL);must(tooltip.size()>=4,"three lore lines");for(var line:tooltip)System.out.println("REPLICA TOOLTIP "+line.getString());
                    capture(mc,"replica_held.png");var inv=new InventoryScreen(mc.player);mc.setScreen(inv);captureTimer=8;request=0;
                }
            }
            if(captureTimer>0){
                if(captureTimer==5 && mc.screen instanceof InventoryScreen inv){var slot=mc.player.inventoryMenu.getSlot(36);double x=(inv.getGuiLeft()+slot.x+8)*mc.getWindow().getGuiScale(), y=(inv.getGuiTop()+slot.y+8)*mc.getWindow().getGuiScale();org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),x,y);}
                if(--captureTimer==0){capture(mc,"replica_inventory.png");mc.setScreen(null);}
            }
        }catch(Throwable t){error(t);}
    }
}
