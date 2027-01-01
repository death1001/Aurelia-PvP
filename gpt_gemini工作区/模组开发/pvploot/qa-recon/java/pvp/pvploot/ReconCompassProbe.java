package pvp.pvploot;

import java.nio.file.*;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pvploot",value=Dist.CLIENT)
public final class ReconCompassProbe {
    static final List<String> checks=Collections.synchronizedList(new ArrayList<>());
    static volatile boolean done,proceed=false; static int t,stage; static long end,ch;
    static ServerPlayer hostile,ally;static BlockPos chest,opened; static Entity mob;
    static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);checks.add("OK "+msg);}
    static boolean sandbox(){return Boolean.getBoolean("pvploot.recon.qa")&&Path.of("").toAbsolutePath().normalize().toString().replace('\\','/').contains("/tools/vfx/.work/vfx_client_v2/runs/qa-");}
    static void finish(Throwable ex){if(done)return;done=true;if(ex!=null){checks.add("FAIL "+ex);ex.printStackTrace();}else checks.add("PASS");try{Files.write(Path.of(System.getProperty("taotie.vfx.capture")).resolve("recon-results.txt"),checks);}catch(Throwable f){f.printStackTrace();}if(Boolean.getBoolean("pvploot.recon.qa.stop"))Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    static void reset(ServerPlayer a){var d=a.getPersistentData();for(var key:List.of(PlayerCompass.TARGET,PlayerCompass.CD,PlayerCompass.UNTIL,ReconAction.CHEST_CD))d.remove(key);}
    static int count(ServerPlayer a,Item it){int n=0;var inv=a.getInventory();for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(it))n+=inv.getItem(i).getCount();return n;}
    static void grant(ServerPlayer a)throws Exception{
        if(net.minecraftforge.fml.ModList.get().isLoaded("pvpbattle")){
            var m=Class.forName("pvp.pvpbattle.BattleManager").getDeclaredMethod("ensureCompasses",ServerPlayer.class);m.setAccessible(true);m.invoke(null,a);
        }else PvpLootMod.kit(a);
    }
    static ServerPlayer mock(ServerPlayer p,String name,String team,double z){
        var b=FakePlayerFactory.get(p.serverLevel(),new GameProfile(UUID.randomUUID(),name));b.gameMode.changeGameModeForPlayer(GameType.ADVENTURE);b.addTag(team);b.setPos(p.getX(),p.getY(),p.getZ()+z);p.serverLevel().players().add(b);return b;
    }
    static void mode(Minecraft m,boolean fight)throws Exception{
        var klass=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
        Object patch=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch",Entity.class,Class.class).invoke(null,m.player,klass);
        klass.getMethod(fight?"toEpicFightMode":"toVanillaMode",boolean.class).invoke(patch,false);
        ck(fight==(Boolean)klass.getMethod("isEpicFightMode").invoke(patch),"client Epic Fight mode = "+fight);
    }
    static void press(ServerPlayer a,int click,int target,boolean fight){
        proceed=false;Minecraft.getInstance().execute(()->{try{var m=Minecraft.getInstance();m.setScreen(null);m.setWindowActive(true);
            ck(ReconAction.held(m.player),"client holds stable unified item");ck(!m.player.getAbilities().mayBuild && m.gameMode.getPlayerMode()==GameType.ADVENTURE,"physical input in client Adventure-mode; no build permission");mode(m,fight);
            m.hitResult=switch(target){
                case 0 -> BlockHitResult.miss(m.player.position(),net.minecraft.core.Direction.SOUTH,m.player.blockPosition());
                case 1 -> new BlockHitResult(Vec3.atCenterOf(chest),net.minecraft.core.Direction.UP,chest,false);
                default -> new EntityHitResult(Objects.requireNonNull(m.level.getEntity(mob.getId())));
            };
            var map=click==0?m.options.keyAttack:m.options.keyUse;int button=map.getKey().getValue();
            ck(MinecraftForge.EVENT_BUS.post(new InputEvent.MouseButton.Pre(button,1,0)),"physical mapping intercepted click="+click+" target="+target+" fight="+fight);
            proceed=true;
        }catch(Throwable e){finish(e);}});
    }
    static void prepare(ServerPlayer a)throws Exception{
        a.setGameMode(GameType.ADVENTURE);ck(!a.getAbilities().mayBuild,"real Adventure-mode server mayBuild=false");var inv=a.getInventory();inv.clearContent();a.addTag("al_t1");
        var scoreboard=a.getScoreboard();var obj=scoreboard.getObjective("alba");if(obj!=null)scoreboard.getOrCreatePlayerScore("#state",obj).setScore(2);
        var old=PvpLootMod.PLAYER_COMPASS.get();var item=PvpLootMod.TREASURE_COMPASS.get();
        for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.COBBLESTONE,64));inv.setItem(4,new ItemStack(old));
        grant(a);ck(inv.getItem(4).is(item)&&count(a,old)==0&&count(a,item)==1,"full inventory legacy upgrades in place");
        inv.setItem(5,new ItemStack(old));grant(a);grant(a);ck(count(a,item)==1&&inv.getItem(5).isEmpty(),"mixed kit and repeat calls no duplicate or legacy");
        inv.setItem(4,new ItemStack(Items.STONE));inv.setItem(5,new ItemStack(Items.STONE));grant(a);
        ck(a.getPersistentData().getBoolean("pvploot_pending")&&count(a,item)==0,"full pack remains pending");
        inv.setItem(0,ItemStack.EMPTY);grant(a);ck(count(a,item)==1&&!a.getPersistentData().getBoolean("pvploot_pending"),"pending grant satisfies once");inv.selected=0;
        ck(!ReconAction.perform(a,new ReconAction(0,5))&&!ReconAction.perform(a,new ReconAction(7,0)),"reject stale slot and unknown button");
        var comp=inv.getItem(0);inv.setItem(0,new ItemStack(Items.STICK));ck(!ReconAction.perform(a,new ReconAction(0,0)),"wrong item rejected");inv.setItem(0,comp);
        a.setGameMode(GameType.SPECTATOR);ck(!ReconAction.perform(a,new ReconAction(1,0)),"observer rejected");a.setGameMode(GameType.ADVENTURE);
        if(obj!=null){scoreboard.getOrCreatePlayerScore("#state",obj).setScore(1);reset(a);ReconAction.perform(a,new ReconAction(1,0));ck(!a.getPersistentData().hasUUID(PlayerCompass.TARGET),"no target outside active phase");scoreboard.getOrCreatePlayerScore("#state",obj).setScore(2);}
        a.setYRot(0);a.setXRot(0);a.connection.teleport(a.getX(),a.getY(),a.getZ(),0,0);chest=a.blockPosition().offset(0,0,5);opened=chest.offset(1,0,0);
        var w=a.serverLevel();w.setBlockAndUpdate(chest,PvpLootMod.RARE_CHEST.get().defaultBlockState());w.setBlockAndUpdate(opened,PvpLootMod.COMMON_CHEST.get().defaultBlockState());
        var loot=LootChestSavedData.get(w);loot.registerManualChest(chest,LootTier.RARE);loot.registerManualChest(opened,LootTier.COMMON);loot.markOpened(opened,LootTier.COMMON);
        hostile=mock(a,"ReconEnemy","al_t2",7);ally=mock(a,"ReconAlly","al_t1",2);
        var entity=EntityType.ARMOR_STAND.create(w);entity.moveTo(a.getX()+1,a.getY(),a.getZ()+3);w.addFreshEntity(entity);mob=entity;
        ck(MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.AttackEntityEvent(a,mob)),"server suppresses default attack");reset(a);a.inventoryMenu.broadcastChanges();
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(done||!sandbox()||event.phase!=TickEvent.Phase.END)return;
        var list=event.getServer().getPlayerList().getPlayers();if(list.isEmpty())return;var a=list.get(0);
        try{
            ++t;if(t==40)prepare(a);if(t<57)return;if(t>400)throw new AssertionError("client/server input timeout stage="+stage);
            if(t==57){press(a,0,0,false);return;}
            if(!proceed)return;var d=a.getPersistentData();long now=a.level().getGameTime();
            if(stage==0&&d.getLong(ReconAction.CHEST_CD)>now){
                ck(!d.hasUUID(PlayerCompass.TARGET)&&d.getLong(PlayerCompass.CD)==0,"left air never locates enemies");
                ch=d.getLong(ReconAction.CHEST_CD);stage++;press(a,1,1,false);return;
            }
            if(stage==1&&d.hasUUID(PlayerCompass.TARGET)){
                ck(d.getUUID(PlayerCompass.TARGET).equals(hostile.getUUID()),"right over block finds enemy, not closer ally");ck(d.getLong(ReconAction.CHEST_CD)==ch,"right preserves chest CD");
                end=d.getLong(PlayerCompass.CD);ck(end-d.getLong(PlayerCompass.UNTIL)==1000,"10s mark, 60s recharge");
                stage++;press(a,0,2,true);return;
            }
            if(stage==2){ck(end==d.getLong(PlayerCompass.CD),"left during lock keeps target CD");stage++;return;}
            if(stage==3&&now>=ch+3){stage++;press(a,0,1,true);return;}
            if(stage==4&&d.getLong(ReconAction.CHEST_CD)>ch){
                ck(d.getLong(PlayerCompass.CD)==end,"fresh chest scan allowed while enemy recharge active");
                stage++;press(a,1,2,true);return;
            }
            if(stage==5){ck(d.getLong(PlayerCompass.CD)==end,"enemy cooldown not restarted by second use");
                stage++;press(a,1,0,true);return;
            }
            if(stage==6){proceed=false;stage++;Minecraft.getInstance().execute(()->{try{
                var m=Minecraft.getInstance();var hf=PvpLootClient.class.getDeclaredField("HIGHLIGHTS");hf.setAccessible(true);var refs=(Map<?,?>)hf.get(null);
                ck(refs.containsKey(chest)&&!refs.containsKey(opened),"render data includes unopened but not opened chest");
                var mf=PvpLootClient.class.getDeclaredField("marks");mf.setAccessible(true);var marks=(List<PlayerCompass.Mark>)mf.get(null);
                ck(marks.stream().anyMatch(v->v.friend()&&v.id()==ally.getId())&&marks.stream().anyMatch(v->!v.friend()&&v.id()==hostile.getId()),"client radar includes authorized hostile and passive ally");
                try(var img=net.minecraft.client.Screenshot.takeScreenshot(m.getMainRenderTarget())){img.writeToFile(Path.of(System.getProperty("taotie.vfx.capture")).resolve("recon-active.png"));}
                proceed=true;
            }catch(Throwable ex){finish(ex);}});return;}
            if(stage==7){a.serverLevel().players().remove(hostile);a.serverLevel().players().remove(ally);finish(null);}
        }catch(Throwable e){finish(e);}
    }
}