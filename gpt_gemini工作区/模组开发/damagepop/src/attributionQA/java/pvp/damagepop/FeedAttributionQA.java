package pvp.damagepop;

import java.io.File;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.pvpbattle.CombatReadability;

/** Manual opt-in, disposable integrated-world fixture. Called after other probes, never on normal startup. */
@Mod.EventBusSubscriber(modid="damagepop",value=Dist.CLIENT)
public final class FeedAttributionQA {
    private static final String SWORD="验收·铁剑", BOW="验收·试射弓", SKILL="验收·迟发";
    private static volatile int targetId=-1;
    private static volatile boolean active=false, serverFinished=false, failed=false;
    private static int ticks, shown;
    public static volatile boolean passed=false;
    private static void check(boolean ok,String failure){if(!ok)throw new AssertionError(failure);}
    private static void say(String s){System.out.println("[FEED_ATTRIBUTION] "+s);}
    private static ItemStack named(Item it,String name){ItemStack s=it.getDefaultInstance();s.setHoverName(Component.literal(name));return s;}
    public static void run(MinecraftServer server){
        if(!server.isSameThread()||!server.getWorldData().getLevelName().equals("HotfixTrial"))throw new IllegalStateException("QA requires isolated HotfixTrial on server thread");
        if(active||serverFinished)throw new IllegalStateException("already run");
        active=true;
        ServerPlayer p=server.getPlayerList().getPlayers().get(0);var world=p.serverLevel();
        ItemStack main=p.getMainHandItem(),off=p.getOffhandItem();Husk target=EntityType.HUSK.create(world);AbstractArrow fired=null;
        try{
            check(PvpBattleBridge.active(),"exact settlement not active");check(target!=null,"no husk");
            target.setNoAi(true);target.setSilent(true);target.setCustomName(Component.literal("验收靶"));
            target.moveTo(p.getX()+0.7,p.getY(),p.getZ(),0,0);
            check(world.addFreshEntity(target),"failed to spawn controlled target");targetId=target.getId();
            p.setItemInHand(InteractionHand.MAIN_HAND,named(Items.IRON_SWORD,SWORD));
            float hp=target.getHealth();p.attack(target);check(target.getHealth()<hp,"real melee did not settle");
            // Fire a real native bow, retain its original projectile and then change equipped weapon.
            ItemStack bow=named(Items.BOW,BOW);
            p.setItemInHand(InteractionHand.MAIN_HAND,bow);
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,2));
            p.startUsingItem(InteractionHand.MAIN_HAND);
            Items.BOW.releaseUsing(bow,world,p,72000-25);
            p.stopUsingItem();
            for(var a:world.getEntitiesOfClass(AbstractArrow.class,p.getBoundingBox().inflate(5),a->a.getOwner()==p))
                if(BOW.equals(a.getPersistentData().getString("damagepop:launch_name"))){fired=a;break;}
            check(fired!=null,"vanilla projectile did not preserve launching named bow");
            p.setItemInHand(InteractionHand.MAIN_HAND,named(Items.DIAMOND_AXE,"换手后·不应显示"));
            target.invulnerableTime=0;target.setAbsorptionAmount(8);float before=target.getHealth();
            target.hurt(world.damageSources().arrow(fired,p),3);
            check(target.getHealth()==before&&target.getAbsorptionAmount()<8,"absorption-only arrow was not settled");target.setAbsorptionAmount(0);
            var id=new ResourceLocation("damagepop","qa_feed_delayed");
            CombatReadability.register(new CombatReadability.Skill(id,SKILL,0xb792ff));
            target.invulnerableTime=0;
            try(var scoped=CombatReadability.hit(p,target,id)){target.hurt(world.damageSources().playerAttack(p),1);}
            target.invulnerableTime=0;target.hurt(world.damageSources().playerAttack(p),1); // no attack action: unknown physical.
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            target.invulnerableTime=0;p.attack(target); // actual unarmed punch, in contrast.
            say("server produced native melee, projectile after swap (actual absorption-only), scoped delayed skill, unknown physical and unarmed");
        }catch(Throwable e){failed=true;System.err.println("[FEED_ATTRIBUTION_QA_FAIL] server: "+e);e.printStackTrace();throw e;}
        finally{
            if(fired!=null)fired.discard();
            p.stopUsingItem();p.setItemInHand(InteractionHand.MAIN_HAND,main);p.setItemInHand(InteractionHand.OFF_HAND,off);
            if(target!=null)target.discard();serverFinished=true;
        }
    }
    private static final Set<String> observed=new HashSet<>();
    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!active)return;
        var mc=Minecraft.getInstance();
        try{
            if(failed){finish(mc);return;}
            Field entries=DamageFeedOverlay.class.getDeclaredField("ENTRIES");entries.setAccessible(true);
            for(Object entry:(List<?>)entries.get(null)){
                Class<?> type=entry.getClass();
                Field id=type.getDeclaredField("targetEntityId");id.setAccessible(true);
                if(id.getInt(entry)!=targetId)continue;
                Field name=type.getDeclaredField("sourceDisplay"),kind=type.getDeclaredField("kind");name.setAccessible(true);kind.setAccessible(true);
                String label=(String)name.get(entry);
                check(!"换手后·不应显示".equals(label),"impact held stack leaked");
                String value=label+"|"+kind.get(entry);if(observed.add(value))say("client feed "+value);
            }
            String phys=Component.translatable("damagepop.source.physical").getString(),hand=Component.translatable("damagepop.source.unarmed").getString();
            if(!serverFinished)return;
            boolean all=observed.containsAll(Set.of(SWORD+"|PHYSICAL",BOW+"|ABSORPTION",SKILL+"|PHYSICAL",phys+"|PHYSICAL",hand+"|PHYSICAL"));
            if(all&&++shown>=6){
                String path=System.getProperty("taotie.vfx.capture","");
                if(!path.isBlank())try(var shot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){shot.writeToFile(new File(path,"damage-feed-attribution.png"));}
                passed=true;System.out.println("[FEED_ATTRIBUTION_QA_PASS] native melee + launch/swap/absorption + delayed skill + unarmed/unknown via server settlement, codec and client feed (5 cases)");finish(mc);
            }else if(++ticks>140)throw new AssertionError("timed out: actual rows="+observed+" required "+phys+" and "+hand);
        }catch(Throwable e){failed=true;System.err.println("[FEED_ATTRIBUTION_QA_FAIL] client: "+e);e.printStackTrace();finish(mc);}
    }
    private static void finish(Minecraft mc){active=false;if(Boolean.getBoolean("aurelia.hotfix.finish"))mc.stop();}
}
