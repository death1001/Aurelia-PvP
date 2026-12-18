package pvp.infinitygauntlet;

import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.*;

/**
 * Real Forge server/world/PlayerList/ServerPlayer/Item.use/LivingDeathEvent.
 * Synthetic local EmbeddedChannel sinks, not two interactive Minecraft clients.
 * No game rules or test classes are injected into the released JAR.
 */
@GameTestHolder("infinitygauntlet")
@PrefixGameTestTemplate(false)
public final class GameChecks {
    static final String TEMPLATE="empty";
    static final AtomicInteger counter=new AtomicInteger();
    static final List<ServerPlayer> actors=new ArrayList<>();
    static final Set<UUID> observed=new HashSet<>();
    static int beforeDrop,deaths,drops;
    private static final class Sink extends Connection {
        Sink(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> p){}
        @Override public void send(Packet<?> p,PacketSendListener listener){}
    }
    static ServerPlayer actor(GameTestHelper g,GameType gm,Vec3 at){
        var w=g.getLevel();var s=w.getServer();
        var p=new ServerPlayer(s,w,new GameProfile(UUID.randomUUID(),"StoneQA"+counter.incrementAndGet()));
        var c=new Sink();new EmbeddedChannel(c);
        s.getPlayerList().placeNewPlayer(c,p);
        p.setGameMode(gm);p.teleportTo(w,at.x,at.y,at.z,0,0);
        actors.add(p);return p;
    }
    static void cleanup(GameTestHelper g){
        var list=g.getLevel().getServer().getPlayerList();
        for(var p:actors)if(list.getPlayer(p.getUUID())==p)list.remove(p);
        actors.clear();observed.clear();
    }
    static void equip(ServerPlayer p,Item i){p.getInventory().selected=0;p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(i));}
    static Item gem(Stone s){return Gauntlet.STONES.get(s).get();}
    static void kit(ServerPlayer p){
        equip(p,Gauntlet.GLOVE.get());
        for(Stone s:Stone.values()){
            var a=new ItemStack(gem(s));a.getOrCreateTag().putBoolean("QaCost",true);p.getInventory().items.set(1+s.ordinal(),a);
        }
        p.getMainHandItem().getOrCreateTag().putBoolean("QaCost",true);
    }
    static boolean cost(ItemStack k){return k.getTag()!=null && k.getTag().getBoolean("QaCost");}
    static int costs(ServerPlayer p){int n=0;for(var st:p.getInventory().items)if(cost(st)&&!st.isEmpty())n+=st.getCount();return n;}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void beforeDeath(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&observed.contains(p.getUUID())){
            ++deaths;if(costs(p)==0)++beforeDrop;
        }
    }
    @SubscribeEvent public void drop(LivingDropsEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&observed.contains(p.getUUID())){
            for(var ent:e.getDrops())if(cost(ent.getItem()))drops++;
        }
    }
    static void press(ServerPlayer p){p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);}
    static void seedSelf(ServerPlayer caster){seedCaster(caster,true);}
    static void seedCaster(ServerPlayer caster,boolean chooseSelf){
        long scope=BattleBridge.scope(caster);
        var all=caster.serverLevel().players().stream().filter(p->Snap.candidatesMatch(caster,p,scope)).toList();
        for(long seed=0;seed<200000;seed++){
            var rng=RandomSource.create(seed);
            if(Rules.chooseHalf(all,rng::nextInt).contains(caster)==chooseSelf){caster.getRandom().setSeed(seed);return;}
        }
        throw new AssertionError("No test seed");
    }
    static void check(GameTestHelper g,boolean pass,String note){g.assertTrue(pass,note);LogUtils.getLogger().info("INFINITY QA PASS: {}",note);}
    static Vec3 floor(GameTestHelper g){
        BlockPos start=g.absolutePos(new BlockPos(2,2,2));
        for(int dx=-6;dx<=6;dx++)for(int dz=-5;dz<=15;dz++){
            var v=start.offset(dx,0,dz);g.getLevel().setBlockAndUpdate(v,Blocks.STONE.defaultBlockState());
            for(int y=1;y<=4;y++)g.getLevel().setBlockAndUpdate(v.above(y),Blocks.AIR.defaultBlockState());
        }
        return Vec3.atBottomCenterOf(start.above());
    }
    static void look(ServerPlayer p,Vec3 at){p.lookAt(EntityAnchorArgument.Anchor.EYES,at);}
    static void move(ServerPlayer p,Vec3 at){p.teleportTo(p.serverLevel(),at.x,at.y,at.z,p.getYRot(),p.getXRot());}
    @GameTest(template=TEMPLATE,timeoutTicks=600)
    public static void transactionsAndPowers(GameTestHelper g)throws Exception {
        var w=g.getLevel();var s=w.getServer();s.setPvpAllowed(true);Vec3 a=floor(g);
        var obs=new GameChecks();MinecraftForge.EVENT_BUS.register(obs);
        try{
            var glove = new ItemStack(Gauntlet.GLOVE.get());
            var melee = glove.getAttributeModifiers(EquipmentSlot.MAINHAND);
            check(g, melee.get(Attributes.ATTACK_DAMAGE).iterator().next().getAmount() == 7 &&
                melee.get(Attributes.ATTACK_SPEED).iterator().next().getAmount() == -2.4, "gauntlet melee attributes");
            check(g, glove.getAttributeModifiers(EquipmentSlot.OFFHAND).isEmpty() &&
                Arrays.stream(Stone.values()).allMatch(stone -> new ItemStack(gem(stone))
                    .getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty()), "no bonuses on stones or offhand");
            vanillaChests(g,a);
            for(int n=1;n<=4;n++){
                var p=actor(g,GameType.CREATIVE,a);
                for(int i=1;i<n;i++)actor(g,i%2==0?GameType.CREATIVE:GameType.SURVIVAL,a.add(2*i,0,0));
                var spec=actor(g,GameType.SPECTATOR,a.add(0,1,1));
                var other=actor(g,GameType.CREATIVE,a.add(0,0,2));
                var nether=s.getLevel(Level.NETHER);if(nether!=null)other.teleportTo(nether,0.5,90,0.5,0,0);
                kit(p);check(g,costs(p)==7,"test kit loaded");
                // Keeping one required stone in offhand must fail. Neither embedded NBT nor duplicate changes that.
                var alternate=p.getInventory().items.set(1,new ItemStack(gem(Stone.TIME)));
                p.setItemInHand(InteractionHand.OFF_HAND,alternate);press(p);
                check(g,costs(p)==6&&p.isAlive(),"offhand/duplicate refused, cost untouched n="+n);
                p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);p.getInventory().items.set(1,alternate);
                p.getInventory().items.set(8,new ItemStack(gem(Stone.POWER),3));observed.add(p.getUUID());int oldDeaths=deaths;
                if(n>1)seedSelf(p);
                press(p);
                long dead=actors.stream().filter(t->!t.isAlive()).count();
                check(g,dead==n/2 && spec.isAlive() && other.isAlive(),"floor(N/2), spectator and other dimension protected n="+n);
                if(n==1)check(g,costs(p)==7,"solo keeps all seven objects");
                else {
                    check(g,!p.isAlive()&&costs(p)==0&&deaths==oldDeaths+1&&beforeDrop==deaths&&drops==0,
                      "creative wearer can be selected; all seven removed before actual death/drops n="+n);
                    press(p);check(g,actors.stream().filter(t->!t.isAlive()).count()==dead,"repeated input after payment cannot kill again");
                    var old=p;var revived=s.getPlayerList().respawn(old,false);actors.remove(old);actors.add(revived);
                    check(g,revived.isAlive()&&!revived.isSpectator(),"ordinary world normal respawn n="+n);
                }
                cleanup(g);
            }
            {
                var wearer=actor(g,GameType.CREATIVE,a);
                for(int i=0;i<3;i++)actor(g,GameType.SURVIVAL,a.add(2*i+1,0,0));
                kit(wearer);seedCaster(wearer,false);press(wearer);
                check(g,wearer.isAlive()&&actors.stream().filter(t->!t.isAlive()).count()==2,"surviving snap wearer chosen fairly");
                kit(wearer);press(wearer);
                check(g,costs(wearer)==7&&actors.stream().filter(t->!t.isAlive()).count()==2,"same-tick second fresh set cannot be spent");
                cleanup(g);
            }
            if(ModList.get().isLoaded("pvpbattle")){
                var p=actor(g,GameType.SURVIVAL,a);var second=actor(g,GameType.SURVIVAL,a.add(2,0,0));
                actor(g,GameType.ADVENTURE,a.add(3,0,0));actor(g,GameType.SURVIVAL,a.add(4,0,0));
                var outside=actor(g,GameType.CREATIVE,a.add(-2,0,0));
                var outside2=actor(g,GameType.CREATIVE,a.add(-4,0,0));
                int command=s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle start");
                check(g,command>0&&BattleBridge.scope(p)>0&&BattleBridge.scope(outside)==0,"native round + optional IMC scope handshake");
                kit(outside);seedSelf(outside);press(outside);
                check(g,!outside.isAlive()&&p.isAlive()&&second.isAlive(),"free-world snap excludes active match roster");
                var ordinary=s.getPlayerList().respawn(outside,false);actors.remove(outside);actors.add(ordinary);
                check(g,ordinary.isAlive()&&!ordinary.isSpectator(),"nonparticipant snap gets ordinary respawn while match runs");
                kit(p);seedSelf(p);press(p);
                check(g,actors.stream().filter(t->!t.isAlive()).count()==2&&ordinary.isAlive()&&outside2.isAlive(),"formal snap picks exactly two out of four");
                var spectator=s.getPlayerList().respawn(p,false);actors.remove(p);actors.add(spectator);
                check(g,spectator.isSpectator()&&BattleBridge.scope(spectator)<0,"formal forced elimination routes natural-grace respawn to spectator");
                var third=actors.stream().filter(t->t.isAlive()&&BattleBridge.scope(t)>0).findFirst().orElseThrow();
                kit(third);press(third);check(g,costs(third)==7,"second formal snap in same round rejected without consumption");
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle stop");
                cleanup(g);
            }
            runPowers(g,a,obs);
        }catch(Throwable ex){cleanup(g);MinecraftForge.EVENT_BUS.unregister(obs);throw ex;}
    }
    static void vanillaChests(GameTestHelper g,Vec3 a){
        var w=g.getLevel();var tables=w.getServer().getLootData();
        var params=new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN,a).create(LootContextParamSets.CHEST);
        var dungeon=tables.getLootTable(new ResourceLocation("minecraft","chests/simple_dungeon"));
        var ship=tables.getLootTable(new ResourceLocation("minecraft","chests/shipwreck_supply"));
        double saved=Settings.LOOT_COMMON.get();
        try{
            Settings.LOOT_COMMON.set(1.0);Set<Item> seen=new HashSet<>();
            for(int i=1;i<=96;i++){
                var contents=dungeon.getRandomItems(params,i);
                var added=contents.stream().filter(it->it.getItem() instanceof RelicItem).toList();
                if(added.size()!=1)throw new AssertionError("Expected one additive dungeon relic, got "+added.size());
                seen.add(added.get(0).getItem());
            }
            check(g,seen.size()==7,"real vanilla dungeon loot table resolves all seven independent item rolls");
            check(g,ship.getRandomItems(params,13).stream().noneMatch(it->it.getItem() instanceof RelicItem),"unlisted vanilla chest unaffected");
            Settings.LOOT_COMMON.set(0.0);
            check(g,dungeon.getRandomItems(params,13).stream().noneMatch(it->it.getItem() instanceof RelicItem),"zero loot config disables standalone chest bonus");
        } finally {Settings.LOOT_COMMON.set(saved);}
    }
    static void runPowers(GameTestHelper g,Vec3 a,GameChecks obs){
        var w=g.getLevel();var p=actor(g,GameType.SURVIVAL,a);var ally=actor(g,GameType.SURVIVAL,a.add(2,0,0));
        p.addTag("al_t1");ally.addTag("al_t1");var z=EntityType.ZOMBIE.create(w);z.setNoAi(true);z.setSilent(true);
        z.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
        Vec3 b=a.add(0,0,7);
        equip(p,gem(Stone.SPACE));look(p,b.add(0,-.05,0));press(p);
        check(g,p.getCooldowns().isOnCooldown(gem(Stone.SPACE)),"valid right-click created gate and type cooldown");
        p.getInventory().items.set(0,new ItemStack(gem(Stone.SPACE)));press(p);
        check(g,p.getCooldowns().isOnCooldown(gem(Stone.SPACE)),"fresh copy cannot skip cooldown");
        g.runAfterDelay(2,()->{move(ally,a);});
        g.runAfterDelay(4,()->{
            check(g,ally.position().distanceToSqr(b)<2,"another eligible player walks through the first gate");
            move(ally,b.add(3,0,0));equip(p,gem(Stone.TIME));press(p);p.releaseUsingItem();
        });
        g.runAfterDelay(6,()->{
            Vec3 from=a.add(4,0,1);move(p,from);var pos=BlockPos.containing(a);
            w.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());equip(p,gem(Stone.TIME));press(p);p.releaseUsingItem();
            check(g,p.position().distanceToSqr(from)<.1&&!p.getCooldowns().isOnCooldown(gem(Stone.TIME)),"blocked return keeps player out of wall and keeps anchor available");
            w.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        });
        g.runAfterDelay(7,()->{
            float hp=13;p.setHealth(hp);move(p,a.add(4,0,1));int xp=p.totalExperience;
            equip(p,gem(Stone.TIME));press(p);p.releaseUsingItem();
            check(g,p.position().distanceToSqr(a)<.05&&p.getHealth()==hp&&p.totalExperience==xp
               &&p.getCooldowns().isOnCooldown(gem(Stone.TIME)),"time restores position only and charges type cooldown on return");
            move(p,a.add(-2,0,0));
        });
        g.runAfterDelay(9,()->{
            equip(p,gem(Stone.REALITY));look(p,b.add(0,-.05,0));var state=w.getBlockState(BlockPos.containing(b).below());press(p);
            var walls=w.getEntitiesOfClass(RealityWall.class,new AABB(b,b).inflate(4));check(g,walls.size()==1,"real cover entity exists");
            var wall=walls.get(0);Vec3 from=wall.position().add(wall.alongX()?0:-2,1.25,wall.alongX()?-2:0);
            var arrow=new Arrow(w,from.x,from.y,from.z);arrow.setNoGravity(true);
            arrow.setDeltaMovement(wall.alongX()?new Vec3(0,0,3):new Vec3(3,0,0));w.addFreshEntity(arrow);arrow.tick();
            check(g,arrow.isRemoved()&&!wall.canBeCollidedWith()&&w.getBlockState(BlockPos.containing(b).below())==state,
               "real arrow collision blocked; no terrain writes or player body collision");
        });
        g.runAfterDelay(12,()->{
            move(p,a);move(ally,a.add(0,0,3));look(p,ally.getEyePosition());equip(p,gem(Stone.SOUL));press(p);
            check(g,p.getCooldowns().isOnCooldown(gem(Stone.SOUL)),"ally-only ward cast");
            // Avoid spawn invulnerability timer/armor in the fixture; the Forge LivingDamageEvent is real.
            var ev=new net.minecraftforge.event.entity.living.LivingDamageEvent(ally,ally.damageSources().magic(),40);
            MinecraftForge.EVENT_BUS.post(ev);
            check(g,ev.getAmount()==ally.getHealth()-1,"ward clamps lethal damage to leave one HP");
            var ev2=new net.minecraftforge.event.entity.living.LivingDamageEvent(ally,ally.damageSources().magic(),40);
            MinecraftForge.EVENT_BUS.post(ev2);check(g,ev2.getAmount()==40,"ward consumed once");
        });
        g.runAfterDelay(15,()->{
            move(ally,a.add(4,0,0));z.moveTo(a.add(0,0,4));w.addFreshEntity(z);look(p,z.getEyePosition());equip(p,gem(Stone.MIND));press(p);
            check(g,p.getCooldowns().isOnCooldown(gem(Stone.MIND)),"visible hostile marked");
        });
        g.runAfterDelay(17,()->{
            equip(p,gem(Stone.POWER));look(p,z.getEyePosition());press(p);check(g,z.getHealth()==z.getMaxHealth(),"wave telegraphs before impact");
        });
        g.runAfterDelay(31,()->{
            check(g,z.getHealth()<z.getMaxHealth(),"actual hostile damaged after delay");z.discard();
        });
        g.runAfterDelay(85,()->{
            try{
                equip(ally,gem(Stone.SOUL));ally.setShiftKeyDown(true);press(ally);ally.setShiftKeyDown(false);
                ally.invulnerableTime=0;ally.hurt(ally.damageSources().magic(),100);
                check(g,ally.isAlive()&&ally.getHealth()==1,"real in-game lethal damage on a self-warded player leaves exactly one HP");
                ally.invulnerableTime=0;ally.hurt(ally.damageSources().magic(),100);
                check(g,!ally.isAlive(),"second lethal hit is ordinary death, not revival");g.succeed();
            } finally{cleanup(g);MinecraftForge.EVENT_BUS.unregister(obs);}
        });
    }
}
