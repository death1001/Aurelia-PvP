package pvp.pvpbattle;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;

@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class HolyBellQA {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static int tick,stage,checks,at,placedAt;static boolean done;static volatile int picture;static volatile boolean near,far,icon,hotbar;static int preFrames,nearFrames,farFrames;static boolean basics;
    static ServerPlayer owner,ally,outsider;static Mob boss;static ItemStack relic,duplicate;static BlockPos spot;static double x,y,z;
    static List actual;static Map index;
    static Field f(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static Map roster()throws Exception{return (Map)f(BattleManager.class,"SCROLL_ROSTER").get(null);}
    static HolyBellEntity bell()throws Exception{return (HolyBellEntity)f(HolyBell.class,"active").get(null);}
    static Map locked()throws Exception{return (Map)f(HolyBell.class,"captured").get(null);}
    static HolyBellRules.Ledger ledger()throws Exception{return (HolyBellRules.Ledger)f(HolyBell.class,"LEDGER").get(null);}
    static UUID token() {return relic.getTag().getUUID("aurelia_bell_token");}
    static int charges()throws Exception{return ledger().remaining(BattleManager.raidRoundId(),token());}
    static void ck(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("[BELL_PASS] "+(++checks)+" "+label);}
    static void stop(Throwable error){if(done)return;done=true;
        for(ServerPlayer player:new ServerPlayer[]{owner,ally,outsider})if(player!=null&&actual!=null&&index!=null){actual.remove(player);index.remove(player.getUUID());}
        try{f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_IDLE);}catch(Exception ignored){}
        if(error==null)System.out.println("[BELL_COMPLETE] "+checks);else{System.out.println("[BELL_FAIL] "+error);error.printStackTrace();}
        Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    static void attachPlayers(MinecraftServer s,ServerPlayer p)throws Exception{
        for(Field field:net.minecraft.server.players.PlayerList.class.getDeclaredFields()){
            field.setAccessible(true);Object o=field.get(s.getPlayerList());
            if(o instanceof List list&&list.contains(p))try{int n=list.size();list.add(p);list.remove(n);actual=list;}catch(UnsupportedOperationException ignored){}
            if(o instanceof Map m&&m.get(p.getUUID())==p)index=m;
        }
        ck(actual!=null&&index!=null,"actual registered player list fixture");
    }
    static ServerPlayer fake(ServerLevel w,String name,int team,double px,double py,double pz)throws Exception{
        var f=FakePlayerFactory.get(w,new GameProfile(UUID.randomUUID(),name));
        f.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);f.addTag("al_t"+team);f.setPos(px,py,pz);
        f.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(w.getServer(),f.connection.connection,f){
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet){}
        };
        actual.add(f);index.put(f.getUUID(),f);roster().put(f.getUUID(),"t"+team);return f;
    }
    static InteractionResult place(ItemStack item){
        owner.setItemInHand(InteractionHand.MAIN_HAND,item);
        var hit=new BlockHitResult(new Vec3(x,y,z),Direction.UP,spot.below(),false);
        return item.getItem().useOn(new UseOnContext(owner,InteractionHand.MAIN_HAND,hit));
    }
    static void move(ServerPlayer p,double px,double py,double pz,float yaw){p.teleportTo(p.serverLevel(),px,py,pz,yaw,0);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void veto(LivingDeathEvent e){if(e.getEntity().getTags().contains("qa_bell_cancel")){e.setCanceled(true);e.getEntity().setHealth(10);}}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent event){
        if(done||OUT.isBlank()||event.phase!=TickEvent.Phase.END||event.getServer().getPlayerCount()==0)return;
        var s=event.getServer();var p=s.getPlayerList().getPlayers().get(0);var w=s.overworld();
        try{tick++;
            if(tick==5){
                ck(FMLPaths.GAMEDIR.get().toString().contains(".work"),"central disposable QA world");
                w.setDayTime(1000);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);
                w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,s);
                p.setGameMode(GameType.SURVIVAL);p.addTag("al_t1");move(p,14864.5,177,-3147.5,90);
                f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_GRACE);f(BattleManager.class,"phase").setInt(null,0);f(BattleManager.class,"ticksRemaining").setInt(null,10000);
                f(BattleManager.class,"multiTeamMatch").setBoolean(null,false);roster().clear();roster().put(p.getUUID(),"t1");
                HolyBell.reset(s,BattleManager.raidRoundId());
                var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("white_night","vesper_cantor"));
                boss=(Mob)Objects.requireNonNull(type.create(w));boss.moveTo(14861.5,177,-3147.5,0,0);boss.setNoAi(true);
                ck(w.addFreshEntity(boss)&&BossAnnounce.identify(boss)!=null,"real formal White Night encounter");
                boss.hurt(p.damageSources().playerAttack(p),10);ck(!ledger().awarded(BattleManager.raidRoundId()),"nonlethal hit no reward");
                boss.addTag("qa_bell_cancel");boss.invulnerableTime=0;try{boss.hurt(p.damageSources().playerAttack(p),20000);}finally{boss.removeTag("qa_bell_cancel");}
                ck(boss.isAlive()&&!ledger().awarded(BattleManager.raidRoundId()),"native canceled boss death no award");
            }
            if(tick==12){boss.invulnerableTime=0;boss.hurt(p.damageSources().playerAttack(p),20000);ck(boss.isDeadOrDying(),"actual White Night died by legal owner");}
            if(stage==0&&tick>=13){
                var drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(14855,165,-3155,14868,183,-3140),e->e.getItem().is(HolyBell.ITEM.get()));
                if(drops.isEmpty())return;
                ck(drops.size()==1,"confirmed native death dropped exactly one bell");relic=drops.get(0).getItem().copy();duplicate=relic.copy();drops.get(0).discard();
                ck(charges()==3&&relic.getMaxStackSize()==1,"actual dropped token exactly three nonstackable charges");
                ck(!HolyBell.award(s,boss),"repeated reward rejected");
                x=14861.5;z=-3147.5;int gy=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,(int)Math.floor(x),(int)Math.floor(z));y=gy;spot=BlockPos.containing(x,y,z);
                move(p,x-5,y,z,-90);
                // Wait in the isolated flat world for real client chunk streaming and title clearance.
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundClearTitlesPacket(true));
                at=tick;stage=-1;return;
            }
            if(stage==-1&&tick-at>=100){
                p.getInventory().selected=0;p.getInventory().setItem(0,relic.copy());p.inventoryMenu.broadcastChanges();picture=3;stage=-2;at=tick;return;
            }
            if(stage==-2&&icon&&hotbar&&tick-at>=10){
                p.getInventory().setItem(0,ItemStack.EMPTY);p.inventoryMenu.broadcastChanges();picture=0;
                attachPlayers(s,p);
                owner=fake(w,"QA_BellOwner",2,x+3,y,z);ally=fake(w,"QA_BellAlly",2,x+5,y,z);outsider=fake(w,"QA_OutsideEnemy",1,x+30,y,z);
                ck(HolyBell.eligible(owner)&&HolyBell.eligible(p),"real roster roles, team 1 versus team 2");
                ItemStack plain=new ItemStack(HolyBell.ITEM.get());ck(place(plain)==InteractionResult.FAIL,"unminted creative/give item invalid");
                f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_IDLE);ck(place(relic)==InteractionResult.FAIL&&charges()==3,"no use in inactive lobby");
                f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_GRACE);
                owner.setPos(x+30,y,z);ck(place(relic)==InteractionResult.FAIL&&charges()==3,"failed distant placement no charge");owner.setPos(x+3,y,z);
                HolyBellSkillQA.prepare(p);
                ck(place(relic).consumesAction()&&bell()!=null&&charges()==2,"real Item.useOn activation and one charge");
                ck(bell().getHealth()==30&&bell().getFieldRadius()==25&&bell().getRemainingTicks()==160,"real entity HP / radius / 160 tick duration");
                ck(place(duplicate)==InteractionResult.FAIL&&charges()==2,"active overlap denied without spending");
                ck(HolyBell.blocksActiveSkill(p)&&HolyBell.blocksActiveSkill(owner)&&HolyBell.blocksActiveSkill(ally)&&!HolyBell.blocksActiveSkill(outsider),"enemy/ally both silenced only inside");
                ck(locked().containsKey(p.getUUID())&&!locked().containsKey(ally.getUUID())&&!locked().containsKey(outsider.getUUID()),"only already-inside enemy captured");
                long t=System.nanoTime();int a=0;for(int i=0;i<10000;i++)if(HolyBell.blocksActiveSkill(p))a++;long activeCost=System.nanoTime()-t;
                t=System.nanoTime();int b=0;for(int i=0;i<10000;i++)if(HolyBell.blocksActiveSkill(outsider))b++;long outsideCost=System.nanoTime()-t;
                ck(a==10000&&b==0,"10000 repeat real authority gate");
                System.out.println("[BELL_GATE_NS] inside="+activeCost+" outside="+outsideCost);
                HolyBellSkillQA.run(p);
                // Actual world teleport-like position change: not a command and not a permission exception.
                p.moveTo(x+30,y,z,-90,0);HolyBell.tick(s);
                ck(p.distanceToSqr(x,y,z)<=625.001,"captured local player horizontal escape corrected");
                p.moveTo(x,y+29,z,-90,0);HolyBell.tick(s);
                ck(p.distanceToSqr(x,y,z)<=625.001,"captured local player vertical escape corrected");
                ally.setPos(x+30,y,z);HolyBell.tick(s);
                ck(ally.getX()>x+25&&!HolyBell.blocksActiveSkill(ally),"ally freely leaves and regains skills");
                ck(outsider.getX()>x+25&&!locked().containsKey(outsider.getUUID()),"outside enemy not dragged inward");
                outsider.setPos(x+10,y,z);HolyBell.tick(s);
                ck(locked().containsKey(outsider.getUUID())&&HolyBell.blocksActiveSkill(outsider),"enemy entering later captured");
                // Real client remains in the domain for native guard/dodge tests and a close model picture.
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                HolyBellSkillQA.prepareBasics(p);
                move(p,x-5,y,z,-90);picture=1;at=tick;placedAt=tick;stage=1;
            }
            if(stage==1&&!basics&&tick-at>=5){HolyBellSkillQA.runBasics(p);basics=true;move(p,x-5,y,z,-90);}
            if(stage==1&&basics&&tick-at>=12&&near){
                // Authorized server rescue: untrap; actual position is outside and must not be pulled back.
                ck(MinecraftForge.EVENT_BUS.post(new EntityTeleportEvent.ChorusFruit(p,x-31,y+2,z)),"ordinary active teleport event denied for captive");
                ck(!MinecraftForge.EVENT_BUS.post(new EntityTeleportEvent.TeleportCommand(p,x-31,y+2,z)),"authorized command teleport event allowed");
                move(p,x-31,y+2,z,-90);HolyBell.tick(s);
                ck(!HolyBell.blocksActiveSkill(p)&&p.distanceToSqr(x,y,z)>625,"authorized rescue and outside source unaffected");
                picture=2;at=tick;stage=2;
            }
            if(stage==2&&tick-at>=12&&far){
                move(p,x-5,y,z,-90);HolyBell.tick(s);HolyBellEntity current=bell();float hp=current.getHealth();
                ck(current.hurt(p.damageSources().playerAttack(p),4)&&current.getHealth()<hp&&current.getHealth()>0,"actual ordinary melee damage breaks bell health");
                current.invulnerableTime=0;ck(current.hurt(p.damageSources().playerAttack(p),100)&&bell()==null,"actual second melee destroys field");
                ck(!HolyBell.blocksActiveSkill(p)&&locked().isEmpty(),"broken bell immediately clears captive and silence");
                ck(place(relic)==InteractionResult.FAIL&&charges()==2,"recovery prevents immediate replacement");at=tick;stage=3;picture=0;
            }
            if(stage==3&&tick-at>=41){
                ck(place(duplicate).consumesAction()&&charges()==1,"duplicate token shares authority and spends second charge only");
                placedAt=tick;stage=4;
            }
            if(stage==4&&tick-placedAt>=159&&bell()==null){
                ck(tick-placedAt>=159&&tick-placedAt<=163,"actual 160-tick natural expiration");
                ck(locked().isEmpty()&&!HolyBell.blocksActiveSkill(p),"natural expiration cleans field");at=tick;stage=5;
            }
            if(stage==5&&tick-at>=41){
                ck(place(relic).consumesAction()&&charges()==0&&relic.isEmpty(),"third and final actual use consumed item");
                HolyBell.playerLeft(owner);
                ck(bell()==null&&!HolyBell.blocksActiveSkill(p)&&locked().isEmpty(),"owner disconnect/exit clears field");
                ck(place(duplicate)==InteractionResult.FAIL&&charges()==0,"duplicated stale display cannot create fourth field");
                HolyBell.reset(s,BattleManager.raidRoundId()+1);ck(!ledger().awarded(BattleManager.raidRoundId()+1),"round reset invalidates token");
                stop(null);
            }
            if(tick>850)throw new AssertionError("deadline stage="+stage+" near="+near+" far="+far);
        }catch(Throwable ex){stop(ex);}
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e){
        if(done||picture==0||OUT.isBlank()||e.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        if(picture==3){
            if(!mc.player.getInventory().getItem(0).is(HolyBell.ITEM.get()))return;
            mc.getToasts().clear();
            if(!hotbar&&mc.screen==null&&++preFrames>=8){Screenshot.grab(new java.io.File(OUT),"01-holy-bell-before.png",mc.getMainRenderTarget(),msg->{});hotbar=true;preFrames=0;mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));return;}
            if(hotbar&&!icon&&mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen&&++preFrames>=8){Screenshot.grab(new java.io.File(OUT),"02-holy-bell-inventory.png",mc.getMainRenderTarget(),msg->{});icon=true;mc.setScreen(null);}
            return;
        }
        if(mc.screen!=null)return;
        var list=mc.level.getEntitiesOfClass(HolyBellEntity.class,mc.player.getBoundingBox().inflate(60));
        if(list.stream().noneMatch(b->b.getRemainingTicks()>0))return;
        if(picture==1&&!near&&Math.abs(mc.player.getX()-(x-5))<1.5&&Math.abs(mc.player.getY()-y)<2&&mc.level.hasChunkAt(BlockPos.containing(x,y,z))&&mc.level.hasChunkAt(mc.player.blockPosition())){
            if(++nearFrames<12)return;mc.getToasts().clear();
            Screenshot.grab(new java.io.File(OUT),"03-holy-bell-model.png",mc.getMainRenderTarget(),msg->{});near=true;
        }
        if(picture==2&&!far&&Math.abs(mc.player.getX()-(x-31))<2&&mc.level.hasChunkAt(mc.player.blockPosition())&&mc.level.hasChunkAt(BlockPos.containing(x,y,z))&&list.stream().anyMatch(b->b.distanceToSqr(mc.player)>625)){
            if(++farFrames<12)return;mc.getToasts().clear();
            Screenshot.grab(new java.io.File(OUT),"04-holy-bell-field.png",mc.getMainRenderTarget(),msg->{});far=true;
        }
    }
}

