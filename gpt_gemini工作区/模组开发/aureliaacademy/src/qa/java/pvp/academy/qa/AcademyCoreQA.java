package pvp.academy.qa;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.academy.Academy;

/** Opt-in integration probe; never part of release. Commands run as the real local player.
 * Movement proof injection below tests gating/dispatch, not physical keyboard input.
 * Runtime guards require a new launcher-owned singleplayer world and fake user. */
@Mod.EventBusSubscriber(modid="aureliaacademy",value=Dist.CLIENT)
public final class AcademyCoreQA {
    private static final String FLAG="aurelia.academy.coreqa", KEY="AureliaAcademyEscrow_v1", HISTORY="AureliaAcademyHistory_v1";
    private static final ResourceKey<Level> DIM=ResourceKey.create(Registries.DIMENSION,new ResourceLocation("aurelia","training_ground"));
    private static volatile boolean armed,finished,passed;
    private static int tick,checks,grace;
    private static int gunPhase,gunAt;
    private static boolean classDone;
    private static String classFailure;
    private static ListTag saved;
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static void check(String name,boolean ok){
        if(!ok)throw new IllegalStateException("ACADEMY_CORE_QA rejected: "+name);
        checks++;LOG.info("ACADEMY_CORE_QA_CHECK {} {}",checks,name);
    }
    private static int as(ServerPlayer p,String command){return p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),command);}
    private static void system(MinecraftServer s,String cmd){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),cmd);}
    private static boolean active(ServerPlayer p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(KEY);}
    private static ListTag items(ServerPlayer p){return p.getInventory().save(new ListTag());}
    private static void pad(ServerLevel w,int x,int y,int z,int r,int head){
        for(int i=-r;i<=r;i++)for(int k=-r;k<=r;k++){
            w.setBlockAndUpdate(new BlockPos(x+i,y-1,z+k),Blocks.SMOOTH_STONE.defaultBlockState());
            for(int h=0;h<head;h++)w.setBlockAndUpdate(new BlockPos(x+i,y+h,z+k),Blocks.AIR.defaultBlockState());
        }
    }
    private static int targets(ServerPlayer p){return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(315,228,-57,501,240,18),e->e.getTags().contains("academy.owner."+p.getUUID())).size();}
    private static void action(ServerPlayer p,net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action a){
        p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(a,BlockPos.ZERO,net.minecraft.core.Direction.DOWN));
    }
    private static void trees(ServerPlayer p)throws Exception{
        Class<?> cl=Class.forName("net.puffish.skillsmod.SkillsMod");Object inst=cl.getMethod("getInstance").invoke(null);
        check("Pufferfish SkillsMod loaded with both transformed guards",inst!=null&&java.util.Arrays.stream(cl.getDeclaredMethods()).filter(m->m.getName().contains("whitecourtPreview")).count()==2);
        for(String m:new String[]{"onSkillClickPacket","onBuyPointPacket"}){
            var handler=java.util.Arrays.stream(cl.getDeclaredMethods()).filter(x->m.equals(x.getName())).findFirst().orElseThrow();
            handler.setAccessible(true);handler.invoke(inst,p,null); // guard must return before any packet read
            check("scoped Pufferfish guard short-circuits "+m,active(p));
        }
    }
    private static long nonce(ServerPlayer p)throws Exception{
        var get=Academy.class.getDeclaredMethod("motion",ServerPlayer.class);get.setAccessible(true);
        Object motion=get.invoke(null,p);var f=motion.getClass().getDeclaredField("nonce");f.setAccessible(true);return f.getLong(motion);
    }
    private static void runGuns(ServerPlayer p,int n)throws Exception{
        var op=com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(p);
        if(gunPhase==0){
            check("supply course starts again",as(p,"academy lesson loot")==1);
            check("synthetic scoped inventory-screen receipt only advances UI step",Academy.ui(p,"loot_inventory",nonce(p))&&Academy.step(p)==1);
            gunAt=n;gunPhase=1;
        }else if(gunPhase==1&&n-gunAt>=5){
            action(p,net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND);gunAt=n;gunPhase=2;
        }else if(gunPhase==2&&n-gunAt>=5){
            check("handled vanilla swap packet advances server-owned sample",Academy.step(p)==2&&p.getOffhandItem().is(Items.ECHO_SHARD));
            action(p,net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND);
            action(p,net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.DROP_ITEM);
            check("handled vanilla drop packet consumes only owner's token",Academy.step(p)==3&&p.getInventory().items.stream().noneMatch(a->a.is(Items.ECHO_SHARD)));
            var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(p.getMainHandItem());
            check("native TaCZ demo equipped with no ammo stacks and bounded dummy reserve",gun!=null&&gun.getDummyAmmoAmount(p.getMainHandItem())==4&&gun.getCurrentAmmoCount(p.getMainHandItem())==0);
            op.draw(()->p.getMainHandItem());gunPhase=3;gunAt=n;
        }else if(gunPhase==3&&n-gunAt>=30){
            op.reload();gunPhase=4;gunAt=n;
        }else if(gunPhase==4){
            if(n-gunAt>165)throw new IllegalStateException("expected TaCZ native reload and positive clip delta, actual step "+Academy.step(p));
            if(Academy.step(p)!=4||n-gunAt<70||op.getSynReloadState().getStateType().isReloading())return;
            check("TaCZ native reload plus observed positive ammo delta advances",true);
            var a=p.getMainHandItem();var g=com.tacz.guns.api.item.IGun.getIGunOrNull(a);
            var optic=com.tacz.guns.api.item.attachment.AttachmentType.SCOPE;
            Class<?> vr=Class.forName("net.aurelia.virtualrefit.VirtualRefit");
            Class<?> req=Class.forName("net.aurelia.virtualrefit.VirtualRefit$Request");
            var choose=vr.getMethod("choice",ItemStack.class,com.tacz.guns.api.item.IGun.class,optic.getClass(),ResourceLocation.class);
            ResourceLocation id=null;
            for(var e:com.tacz.guns.api.TimelessAPI.getAllCommonAttachmentIndex()){
                if(e.getValue().getType()!=optic)continue;
                if(!((ItemStack)choose.invoke(null,a,g,optic,e.getKey())).isEmpty()){id=e.getKey();break;}
            }
            check("actual refit catalog has compatible optic",id!=null);
            Object r=req.getConstructor(int.class,java.util.UUID.class,optic.getClass(),ResourceLocation.class)
                .newInstance(p.getInventory().selected,vr.getMethod("token",ItemStack.class).invoke(null,a),optic,id);
            check("actual VirtualRefit.apply service accepts scoped attachment request",(boolean)vr.getMethod("apply",ServerPlayer.class,req).invoke(null,p,r));
            gunPhase=5;gunAt=n;
        }else if(gunPhase==5&&n-gunAt>=10){
            check("server sees newly marked optic independently of screen",Academy.step(p)==5);
            op.fireSelect();gunPhase=6;gunAt=n;
        }else if(gunPhase==6&&n-gunAt>=10){
            check("native TaCZ fireSelect changes mode and completes course",Academy.hall(p).isEmpty()&&
                (p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(HISTORY).getInt("completed")&16)!=0);
            check("supply completion + exit returns exact property",as(p,"academy leave")==1&&saved.equals(items(p)));
            if(classFailure!=null)throw new IllegalStateException("other groups completed, profession check failed: "+classFailure);
            passed=true;LOG.info("ACADEMY_CORE_QA_PASS checks={} scope=synthetic-fixture/native-server-APIs/no-human-input/no-full-map",checks);finished=true;
        }
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean(FLAG))return;
        var mc=Minecraft.getInstance();if(finished){
            if(++grace==5 && passed)try(var frame=net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                frame.writeToFile(new java.io.File(System.getProperty("taotie.vfx.capture"),"academy-core-final.png"));
            }catch(Exception ex){LOG.error("ACADEMY_CORE_QA_FAIL required launcher evidence capture",ex);}
            if(grace>=12)mc.stop();return;
        }
        if(armed||mc.player==null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName()))return;
        String dir=mc.gameDirectory.getAbsolutePath().replace('\\','/').toLowerCase(java.util.Locale.ROOT);
        String out=System.getProperty("taotie.vfx.capture","");
        if(!dir.contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")||out.isBlank())return;
        if(mc.getSingleplayerServer().getPlayerList().getPlayerCount()==1)armed=true;
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(!armed||finished||e.phase!=TickEvent.Phase.END)return;
        MinecraftServer s=e.getServer();if(!s.isSingleplayer()||s.getPlayerList().getPlayerCount()!=1)return;
        var p=s.getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
        try{
            int n=++tick;
            if(n==5){
                ServerLevel w=s.getLevel(DIM);check("synthetic QA dimension registered",w!=null);
                system(s,"gamemode adventure @a");system(s,"gamerule doMobSpawning false");
                pad(s.overworld(),13680,75,-2336,2,8);pad(w,408,231,73,2,3);
                pad(w,484,231,-39,9,3);pad(w,333,231,41,2,3);pad(w,333,231,1,9,3);pad(w,484,231,1,2,3);
                p.teleportTo(s.overworld(),13680.5,75,-2335.5,0,0);
                p.getInventory().clearContent();var a=new ItemStack(Items.MAP,3);
                a.setHoverName(Component.literal("QA owner-property sentinel"));a.getOrCreateTag().putString("Fixture","owned");p.getInventory().setItem(2,a);
                p.getInventory().setItem(40,new ItemStack(Items.AMETHYST_SHARD,7));p.getInventory().selected=2;
                p.experienceLevel=7;p.experienceProgress=.625f;p.totalExperience=99;saved=items(p).copy();
                system(s,"scoreboard objectives add alba dummy");system(s,"scoreboard objectives add ac_build dummy");
                system(s,"scoreboard players set #state alba 0");system(s,"scoreboard players set #complete ac_build 0");
            }
            if(n==15){
                check("unfinished-building gate preserves inventory",as(p,"academy enter")==0&&!active(p)&&items(p).equals(saved));
                system(s,"scoreboard players set #complete ac_build 1");p.addTag("al_ready");
                check("ready-player gate preserves inventory",as(p,"academy enter")==0&&!active(p)&&items(p).equals(saved));
                p.removeTag("al_ready");
                check("voluntary entrance calls real command",as(p,"academy enter")==1&&active(p)&&p.level().dimension().equals(DIM));
                trees(p);
                check("owned hotbar and offhand both in escrow",!p.getInventory().getItem(2).is(Items.MAP)&&!p.getOffhandItem().is(Items.AMETHYST_SHARD));
            }
            if(n==27){
                check("next enters movement via real command",as(p,"academy next")==1&&"movement".equals(Academy.hall(p)));
                check("wrong proof cannot advance",!Academy.proof(p,"team_secure")&&Academy.step(p)==0);
                check("UI packet cannot satisfy movement proof",!Academy.ui(p,"walk",Long.MIN_VALUE)&&Academy.step(p)==0);
                check("synthetic matching server proof advances exactly once",Academy.proof(p,"walk")&&Academy.step(p)==1&&!Academy.proof(p,"walk"));
                check("skip leaves hall",as(p,"academy skip")==1&&Academy.hall(p).isEmpty());
                var h=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(HISTORY);
                check("skip recorded separately from pass",(h.getInt("skipped")&1)!=0&&(h.getInt("completed")&1)==0);
                as(p,"train"); // Forge returns 1 for a canceled command; check effects, not its integer.
                check("old panel stays closed and its loan is absent in academy",p.containerMenu==p.inventoryMenu&&p.getInventory().items.stream().noneMatch(a->a.hasTag()&&a.getTag().hasUUID("AureliaTrainingLoan")));
                check("open combat lesson",as(p,"academy lesson combat")==1);
                var combatTasks=pvp.academy.Coursebook.HALLS.get(1).tasks();
                check("guard tutorial removed from combat hall",combatTasks.size()==5&&combatTasks.stream().noneMatch(t->"guard".equals(t.id())));
                check("combat hall no longer loans shield",p.getOffhandItem().isEmpty()&&p.getInventory().items.stream().noneMatch(a->a.is(Items.SHIELD)));
            }
            if(n==34){
                // Legacy 0.3.1 step 2 (guard, no taskId, no v032Migrated) + loaned shield -> step 2 (dodge1), shield stripped
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                sess.putInt("step",2);sess.remove("taskId");sess.remove("v032Migrated");
                var shield=new ItemStack(Items.SHIELD);shield.getOrCreateTag().putUUID("AureliaAcademyLoan",p.getUUID());shield.getOrCreateTag().putBoolean("WhitecourtFieldKit",true);
                p.getInventory().setItem(40,shield);
            }
            if(n==36){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("legacy 0.3.1 step 2 (guard, no taskId) migrates 2->2 (dodge1), marks migrated, strips shield",
                    Academy.step(p)==2&&"dodge1".equals(sess.getString("taskId"))&&sess.getBoolean("v032Migrated")&&Academy.wants(p,"dodge1")&&p.getOffhandItem().isEmpty());
                // Legacy 0.3.1 step 3 (dodge1, no taskId) -> step 2 (dodge1), must NOT skip dodge1
                sess.putInt("step",3);sess.remove("taskId");sess.remove("v032Migrated");
            }
            if(n==38){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("legacy 0.3.1 step 3 (dodge1, no taskId) migrates 3->2 (dodge1) without skipping dodge1",
                    Academy.step(p)==2&&"dodge1".equals(sess.getString("taskId"))&&sess.getBoolean("v032Migrated")&&Academy.wants(p,"dodge1"));
                // Legacy 0.3.1 step 4 (dodge2, no taskId) -> step 3 (dodge2), must NOT skip dodge2
                sess.putInt("step",4);sess.remove("taskId");sess.remove("v032Migrated");
            }
            if(n==40){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("legacy 0.3.1 step 4 (dodge2, no taskId) migrates 4->3 (dodge2) without skipping dodge2",
                    Academy.step(p)==3&&"dodge2".equals(sess.getString("taskId"))&&sess.getBoolean("v032Migrated")&&Academy.wants(p,"dodge2"));
                // Verify migrated session at step 3 (dodge2) is NOT double-migrated back to step 2 on subsequent ticks!
                sess.putInt("step",5);sess.remove("taskId");sess.remove("v032Migrated");
            }
            if(n==42){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("legacy 0.3.1 step 5 (target_lock, no taskId) migrates 5->4 (target_lock)",
                    Academy.step(p)==4&&"target_lock".equals(sess.getString("taskId"))&&sess.getBoolean("v032Migrated")&&Academy.wants(p,"target_lock"));
                // Also test explicit taskId=guard migration
                sess.putInt("step",2);sess.putString("taskId","guard");
            }
            if(n==44){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("explicit taskId=guard migrates to dodge1",
                    Academy.step(p)==2&&"dodge1".equals(sess.getString("taskId"))&&Academy.wants(p,"dodge1"));
                // Advance a fresh 0.3.2 session through dodge1 -> dodge2 (step 3) and confirm NO double-migration!
                check("new session advances dodge1 -> dodge2 (step 3)",Academy.proof(p,"dodge1")&&Academy.step(p)==3&&"dodge2".equals(sess.getString("taskId")));
            }
            if(n==47){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("new 0.3.2 session at step 3 (dodge2) is NOT double-migrated back to 2",
                    Academy.step(p)==3&&"dodge2".equals(sess.getString("taskId"))&&sess.getBoolean("v032Migrated")&&Academy.wants(p,"dodge2"));
                check("new session advances dodge2 -> target_lock (step 4)",Academy.proof(p,"dodge2")&&Academy.step(p)==4&&"target_lock".equals(sess.getString("taskId")));
            }
            if(n==50){
                var sess=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY);
                check("new 0.3.2 session at step 4 (target_lock) is NOT double-migrated back to 3",
                    Academy.step(p)==4&&"target_lock".equals(sess.getString("taskId"))&&sess.getBoolean("v032Migrated")&&Academy.wants(p,"target_lock"));
                check("migrated target_lock UI receipt completes combat hall smoothly",Academy.ui(p,"target_lock",nonce(p))&&Academy.hall(p).isEmpty());
                check("re-open combat lesson cleanly after migration check",as(p,"academy lesson combat")==1&&Academy.step(p)==0);
            }
            if(n==63){
                check("real forge level contains one owned sparring target",targets(p)==1);
                check("professional trial opens",as(p,"academy lesson professions")==1);
                check("real ClassSkillsAPI exposes academy-only three-slot override",pvp.classskills.ClassSkillsAPI.hasOverride(p,"aurelia_academy_practice"));
                check("switch to supply lesson",as(p,"academy lesson loot")==1&&"loot".equals(Academy.hall(p)));
                check("owned sparring targets cleaned up",targets(p)==0);
                check("class override removed when leaving trial",!pvp.classskills.ClassSkillsAPI.hasOverride(p,"aurelia_academy_practice"));
                check("supply lesson issued exactly one tagged sample",p.getInventory().items.stream().filter(a->a.is(Items.ECHO_SHARD)&&a.hasTag()&&a.getTag().hasUUID("AureliaAcademyLoan")).mapToInt(ItemStack::getCount).sum()==1);
                as(p,"academy practice");as(p,"academy practice");
                check("repeated practice does not duplicate sample",p.getInventory().items.stream().filter(a->a.is(Items.ECHO_SHARD)).mapToInt(ItemStack::getCount).sum()==1);
                check("explicit exit returns to lobby and ends journal",as(p,"academy leave")==1&&!active(p)&&p.serverLevel()==s.overworld()&&p.distanceToSqr(13680.5,75,-2335.5)<1);
                check("all serialized item slots, tags, counts and slot selection restored",saved.equals(items(p))&&p.getInventory().selected==2);
                check("XP levels, total and progress restored",p.experienceLevel==7&&p.totalExperience==99&&p.experienceProgress==.625f);
                check("a second leave cannot replay escrow",as(p,"academy leave")==0&&items(p).equals(saved));
                boolean old=s.getCommands().getDispatcher().getRoot().getChild("train")!=null;
                check("old train command remains registered",old);
                check("old lobby gate still declines train outside arena",as(p,"train")==0&&p.containerMenu==p.inventoryMenu);
            }
            if(n==75){
                check("second visit enters normally",as(p,"academy enter")==1&&active(p));
                system(s,"scoreboard players set #state alba 1");
            }
            if(n==81){
                check("match-start ejects player to lobby automatically",!active(p)&&p.serverLevel()==s.overworld()&&p.distanceToSqr(13680.5,75,-2335.5)<4);
                check("ejection restores exact owner inventory once",items(p).equals(saved));
                check("live match denies re-entry",as(p,"academy enter")==0&&!active(p)&&items(p).equals(saved));
                system(s,"scoreboard players set #state alba 0");
                p.teleportTo(s.getLevel(DIM),408.5,231,73.5,0,0);
            }
            if(n==95)check("original /train accepts a non-academy visitor in the training dimension",as(p,"train")==1&&!active(p));
            if(n==112){
                check("original training panel opens for normal visitor",p.containerMenu.getClass().getName().equals("pvp.training.Panel"));
                p.closeContainer();p.teleportTo(s.overworld(),13680.5,75,-2335.5,0,0);
            }
            if(n==122){
                check("old training exit did not retain its loan or change original items",items(p).equals(saved));
                check("begin synthetic login-recovery fixture",as(p,"academy enter")==1);
                p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY).putBoolean("recover",true);
            }
            if(n==128){
                check("persisted recover flag restores on next player tick (no physical reconnect)",!active(p)&&saved.equals(items(p))&&p.serverLevel()==s.overworld());
                check("begin unexpected dimension-exit fixture",as(p,"academy enter")==1);
                p.teleportTo(s.overworld(),13685.5,77,-2336.5,0,0);
            }
            if(n==135){
                check("real dimension-change event and tick restore owner property",!active(p)&&saved.equals(items(p))&&p.distanceToSqr(13680.5,75,-2335.5)<4);
                check("begin protected death fixture",as(p,"academy enter")==1);
                p.die(p.damageSources().genericKill());
            }
            if(n==141){
                check("Forge death guard plus next-tick recovery preserve player/property",p.isAlive()&&!active(p)&&saved.equals(items(p))&&p.serverLevel()==s.overworld());
                check("begin native supply workflow",as(p,"academy enter")==1);
            }
            // All mandatory escrow, skip, rollback, ejection and legacy arena checks above finish first.
            if(n==148)check("enter profession for the optional native cooldown probe",as(p,"academy lesson professions")==1);
            if(n>=149 && n<=249 && !classDone){
                var matches=p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(467,228,-56,501,241,-23),
                    x->x.isAlive()&&x.getTags().contains("academy.owner."+p.getUUID()));
                if(matches.size()==1){
                    classDone=true;
                    try{
                        var ally=matches.get(0);
                var bf=pvp.classskills.ClassSkillsMod.class.getDeclaredField("OVERRIDES");bf.setAccessible(true);
                var timed=((java.util.Map<?,?>)bf.get(null)).get(p.getUUID());
                var accessor=timed.getClass().getDeclaredMethod("loadout");accessor.setAccessible(true);
                var override=(pvp.classskills.ClassSkillsAPI.OverrideLoadout)accessor.invoke(timed);
                float h0=ally.getHealth();override.handler().cast(p,2);float h1=ally.getHealth();override.handler().cast(p,2);
                check("native class handler charges cooldown; repeated R cannot heal twice",h1>h0&&ally.getHealth()==h1);

                    }catch(Exception failure){classFailure="native profession cooldown assertion: "+failure;LOG.error("ACADEMY_CORE_QA_AUX_FAIL {}",classFailure,failure);}
                }else if(n==249){
                    classDone=true;
                    classFailure="profession dummy unavailable after 100 server ticks: owned="+matches.size()+", hall="+Academy.hall(p)+
                        ", feet="+p.blockPosition()+", centerChunkPresent="+p.serverLevel().hasChunkAt(new BlockPos(484,231,-39));
                    LOG.error("ACADEMY_CORE_QA_AUX_FAIL {}",classFailure);
                }
            }
            if(n>=250){
                runGuns(p,n);
            }
        }catch(Throwable ex){LOG.error("ACADEMY_CORE_QA_FAIL tick={} checks={}",tick,checks,ex);finished=true;}
    }
}