package pvp.pvpbattle;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** Test-only. Real Adventure ServerPlayerGameMode#useItemOn, no direct item invocation. */
public final class MatchPlacementQA {
    private static int count;
    private static Vec3 origin; private static float initialYaw,initialPitch;
    private static long prepared,originalRound;
    private static final BlockPos LOOT=new BlockPos(14860,170,-3147);
    private static boolean forcedLoot;
    static void remote(MinecraftServer s)throws Exception {
        count=0;var p=s.getPlayerList().getPlayers().get(0);var w=s.overworld();
        origin=p.position();initialYaw=p.getYRot();initialPitch=p.getXRot();
        Vec3 c=DukeCourtRound.center(w);ck(c!=null&&p.position().distanceTo(c)>300,"start with real player far from configured court");
        var serial=field("scrollRound");
        originalRound=serial.getLong(null);prepared=Math.max(3000,originalRound+1);
        var br=BattleManager.class.getDeclaredMethod("bossRound",MinecraftServer.class,boolean.class);br.setAccessible(true);
        serial.setLong(null,prepared);
        var foot=BlockPos.containing(c);
        w.getChunkAt(foot);
        // Isolated flat seed is solid at the underground court elevation. Make a tiny chamber, not a formal-map copy.
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=-1;y<=7;y++)
            w.setBlockAndUpdate(foot.offset(x,y,z),y<0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
        br.invoke(null,s,true);br.invoke(null,s,false);serial.setLong(null,++prepared);br.invoke(null,s,true);
        // Bring a real player to the previously remote court before querying tracked entities.
        w.setBlockAndUpdate(foot.above(20),Blocks.STONE.defaultBlockState());w.setBlockAndUpdate(foot.above(21),Blocks.AIR.defaultBlockState());w.setBlockAndUpdate(foot.above(22),Blocks.AIR.defaultBlockState());
        p.teleportTo(w,c.x,c.y+21,c.z,0,0);
        forcedLoot=w.setChunkForced(LOOT.getX()>>4,LOOT.getZ()>>4,true);
    }
    static boolean ready(MinecraftServer s){
        var w=s.overworld();var c=DukeCourtRound.center(w);
        return c!=null&&w.isPositionEntityTicking(BlockPos.containing(c))&&w.isPositionEntityTicking(LOOT);
    }
    static void release(MinecraftServer s){
        if(forcedLoot)s.overworld().setChunkForced(LOOT.getX()>>4,LOOT.getZ()>>4,false);
        forcedLoot=false;
    }
    private static void ck(boolean ok,String s){if(!ok)throw new AssertionError(s);System.out.println("[PLACE_PASS] "+(++count)+" "+s);}
    private static Field field(String s)throws Exception{var f=BattleManager.class.getDeclaredField(s);f.setAccessible(true);return f;}
    private static EntityType<?> type(String id){return ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));}
    private static InteractionResult click(ServerPlayer p,ItemStack stack,BlockPos ground){
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(ground.above()),Direction.UP,ground,false);
        return p.gameMode.useItemOn(p,p.serverLevel(),stack,InteractionHand.MAIN_HAND,hit);
    }
    private static List<Mob> dukes(ServerLevel w,Vec3 center){return w.getEntitiesOfClass(Mob.class,new AABB(BlockPos.containing(center)).inflate(5),e->e.getPersistentData().getBoolean(DukeCourtRound.MANAGED));}
    @SuppressWarnings("unchecked")
    public static void run(MinecraftServer server)throws Exception{
        if(!Boolean.getBoolean("aurelia.combinedQA")||!FMLPaths.GAMEDIR.get().toString().contains(".work")||!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("HotfixTrial"))
            throw new IllegalStateException("Isolated HotfixTrial only");
        var w=server.overworld();var p=server.getPlayerList().getPlayers().get(0);
        var mode=field("mode");var serial=field("scrollRound");
        int oldMode=mode.getInt(null);long oldRound=originalRound;
        var roster=(Map<UUID,String>)field("SCROLL_ROSTER").get(null);
        String oldTeam=roster.get(p.getUUID());
        var position=origin;float yaw=initialYaw,pitch=initialPitch;var oldWorld=p.serverLevel();
        var oldGame=p.gameMode.getGameModeForPlayer();var original=p.getMainHandItem();
        var bossRound=BattleManager.class.getDeclaredMethod("bossRound",MinecraftServer.class,boolean.class);bossRound.setAccessible(true);
        var center=DukeCourtRound.center(w);ck(center!=null&&center.distanceToSqr(13824.5,-7,-2847.5)<.0001,"real per-save underground court config");
        var before=new HashSet<UUID>();
        try {
            long r=prepared;serial.setLong(null,r);
            w.getChunkAt(BlockPos.containing(center));bossRound.invoke(null,server,true);
            var ds=dukes(w,center);ck(ds.size()==1,"arriving after two remote rounds finds exactly one active court Duke (observed="+ds.size()+")");
            var d=ds.get(0);ck(d.getHealth()==1200&&d.getMaxHealth()==1200&&d.isPersistenceRequired(),"existing registered Duke: 1200 real HP and persistent");
            UUID id=d.getUUID();bossRound.invoke(null,server,true);ck(dukes(w,center).size()==1&&dukes(w,center).get(0).getUUID().equals(id),"duplicate start idempotent");
            d.hurt(d.damageSources().genericKill(),Float.MAX_VALUE);ck(d.isDeadOrDying(),"existing Duke executes its real death path");
            d.discard();bossRound.invoke(null,server,true);ck(dukes(w,center).isEmpty(),"dead Duke not replaced in same round");
            bossRound.invoke(null,server,false);serial.setLong(null,r+1);bossRound.invoke(null,server,true);
            ck(dukes(w,center).size()==1&&!dukes(w,center).get(0).getUUID().equals(id),"next round creates new Duke");
            var stale=type("malga:ashen_grand_duke").create(w);stale.moveTo(center);stale.getPersistentData().putBoolean(DukeCourtRound.MANAGED,true);
            ck(!w.addFreshEntity(stale),"late stale managed entity rejected");
            var manual=type("malga:ashen_grand_duke").create(w);manual.moveTo(center);
            ck(w.addFreshEntity(manual),"unrelated manual/test Duke unaffected");manual.discard();
            bossRound.invoke(null,server,false);ck(dukes(w,center).isEmpty(),"stop discards active boss, no loot");
            mode.setInt(null,BattleManager.MODE_GRACE);HolyBell.reset(server,r+1);
            var team=BattleManager.class.getDeclaredMethod("teamKeyOf",ServerPlayer.class);team.setAccessible(true);
            roster.put(p.getUUID(),(String)team.invoke(null,p));
            p.setGameMode(GameType.ADVENTURE);
            BlockPos ground=new BlockPos(14860,170,-3147);
            w.getChunkAt(ground);
            for (int xx=-4;xx<=4;xx++)for(int zz=-3;zz<=3;zz++){
                w.setBlockAndUpdate(ground.offset(xx,0,zz),Blocks.STONE.defaultBlockState());
                for(int yy=1;yy<5;yy++)w.setBlockAndUpdate(ground.offset(xx,yy,zz),Blocks.AIR.defaultBlockState());
            }
            p.teleportTo(w,ground.getX()+2.5,ground.getY()+1,ground.getZ()+1.5,90,15);
            ck(!p.getAbilities().mayBuild&&HolyBell.eligible(p),"real adventure player in active roster; mayBuild false");
            ItemStack ordinary=new ItemStack(Items.ZOMBIE_SPAWN_EGG);
            ck(!click(p,ordinary,ground).consumesAction()&&ordinary.getCount()==1,"unlisted vanilla egg remains blocked");
            ItemStack hero=new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("joker","spawn_egg")),2);
            ck(MatchItemPlacement.lootEgg(hero),"actual map loot egg loaded");
            var box=new AABB(ground).inflate(5);
            for(Mob q:w.getEntitiesOfClass(Mob.class,box))before.add(q.getUUID());
            ck(click(p,hero,ground).consumesAction()&&hero.getCount()==1,"unmodified adventure hero egg consumes exactly one");
            var added=w.getEntitiesOfClass(Mob.class,box,e->!before.contains(e.getUUID())&&e.getType()==type("joker:joker"));
            ck(added.size()==1,"exactly one actual hero spawned");added.forEach(Entity::discard);
            var wrong=hero.copy();wrong.getOrCreateTagElement("EntityTag").putString("id","minecraft:wither");
            ck(!click(p,wrong,ground).consumesAction()&&wrong.getCount()==1,"entity substitution rejected");
            w.setBlockAndUpdate(ground,Blocks.SPAWNER.defaultBlockState());
            ck(!click(p,hero,ground).consumesAction()&&hero.getCount()==1,"spawner not repurposed / no consumption");
            w.setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
            var blank=new ItemStack(HolyBell.ITEM.get());ck(click(p,blank,ground)==InteractionResult.FAIL,"unminted bell still rejected");
            var defeated=(LivingEntity)type("white_night:vesper_cantor").create(w);defeated.moveTo(14861.5,177,-3147.5,0,0);defeated.setHealth(0);
            ck(HolyBell.award(server,defeated),"eligible defeated knight reward minted by existing ledger");
            var drop=w.getEntitiesOfClass(ItemEntity.class,defeated.getBoundingBox().inflate(3),item->item.getItem().is(HolyBell.ITEM.get())).get(0);
            var relic=drop.getItem().copy();drop.discard();
            ck(relic.getTag().getInt("aurelia_bell_charges")==3&&click(p,relic,ground).consumesAction()&&relic.getTag().getInt("aurelia_bell_charges")==2,"authentic Bell placed via normal game-mode path: 3 to 2");
            ck(w.getEntitiesOfClass(HolyBellEntity.class,box).size()==1&&HolyBell.blocksActiveSkill(p),"single real active seal");
            var crown=Class.forName("pvp.eclipseking.Crowning").getDeclaredMethod("eligible",ServerPlayer.class);crown.setAccessible(true);
            ck("白夜圣钟 · 禁术领域".equals(crown.invoke(null,p)),"actual 1.0.8 King crown/action blocked under seal");
            ck(!click(p,relic,ground).consumesAction()&&relic.getTag().getInt("aurelia_bell_charges")==2,"repeat click cannot double-spend");
            System.out.println("[PLACE_COMPLETE] "+count);
        } finally {
            HolyBell.stop(server);
            mode.setInt(null,oldMode);serial.setLong(null,oldRound);
            if(oldTeam==null)roster.remove(p.getUUID());else roster.put(p.getUUID(),oldTeam);
            p.setItemInHand(InteractionHand.MAIN_HAND,original);p.setGameMode(oldGame);
            p.teleportTo(oldWorld,position.x,position.y,position.z,yaw,pitch);
        }
    }
}
