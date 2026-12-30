package pvp.pvpbattle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import java.lang.reflect.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=PvpBattleMod.MOD_ID,value=Dist.CLIENT)
public final class BossAnnounceQA {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static int ticks,passes,shots,shotAt;
    static volatile boolean done;
    static volatile String capture;
    static ServerPlayer sourceBlue,sourceGreen,watcher,outside;
    static List<ServerPlayer> actual;
    static Map<UUID,ServerPlayer> byUuid;
    static final List<Component> watcherTitles=new ArrayList<>(),playerTitles=new ArrayList<>(),watcherSubtitles=new ArrayList<>(),playerSubtitles=new ArrayList<>();
    static final List<Long> observedTimes=new ArrayList<>();
    static LivingEntity titan,knight,duke,cancelled;
    static DamageSource titanSource;
    static void ck(boolean ok,String message){if(!ok)throw new AssertionError(message);System.out.println("[BOSS_PASS] "+(++passes)+" "+message);}
    static Field field(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static void attachments(MinecraftServer s,ServerPlayer real)throws Exception{
        for(Field f:net.minecraft.server.players.PlayerList.class.getDeclaredFields()){
            f.setAccessible(true);Object o=f.get(s.getPlayerList());
            if(o instanceof List l&&l.contains(real)){try{int n=l.size();l.add(real);l.remove(n);actual=l;}catch(UnsupportedOperationException ignored){}}
            if(o instanceof Map m&&m.get(real.getUUID())==real){try{m.put(real.getUUID(),real);byUuid=m;}catch(UnsupportedOperationException ignored){}}
        }if(actual==null||byUuid==null)throw new AssertionError("player list fixture unavailable");
    }
    static ServerPlayer fake(ServerLevel l,String name,int team,List<Component> titles,List<Component> subtitles)throws Exception{
        var f=net.minecraftforge.common.util.FakePlayerFactory.get(l,new com.mojang.authlib.GameProfile(UUID.randomUUID(),name));
        f.gameMode.changeGameModeForPlayer(team==0?GameType.SPECTATOR:GameType.SURVIVAL);f.setPos(14304.5,84,-2352.5);
        if(team!=0){f.addTag("al_t"+team);((Map<UUID,String>)field(BattleManager.class,"SCROLL_ROSTER").get(null)).put(f.getUUID(),"t"+team);}
        if(titles!=null){
            f.connection=new ServerGamePacketListenerImpl(l.getServer(),f.connection.connection,f){
                @Override public void send(Packet<?> pkt){
                    if(pkt instanceof ClientboundSetTitleTextPacket title)titles.add(title.getText());
                    if(pkt instanceof ClientboundSetSubtitleTextPacket sub)subtitles.add(sub.getText());
                }
            };
        }
        return f;
    }
    static void include(ServerPlayer p){if(!actual.contains(p))actual.add(p);byUuid.put(p.getUUID(),p);}
    static void exclude(ServerPlayer p){if(actual!=null&&p!=null){actual.remove(p);byUuid.remove(p.getUUID());}}
    static LivingEntity boss(ServerLevel l,String id,double x,double y,double z) {
        Entity e=Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id))).create(l);
        if(!(e instanceof LivingEntity living))throw new AssertionError("actual boss not registered: "+id);
        living.moveTo(x,y,z,0,0);return living;
    }
    static DamageSource lethal(ServerLevel l,Entity direct,Entity causing){
        var type=l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL);
        return new DamageSource(type,direct,causing);
    }
    static void spawn(ServerLevel level,LivingEntity e){level.getChunkAt(e.blockPosition());ck(level.addFreshEntity(e),"registered entity spawned: "+ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));}
    static void kill(LivingEntity e,DamageSource src){e.hurt(src,e.getMaxHealth()+1000);ck(e.isDeadOrDying(),"real entity fatal hurt: "+ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));}
    static void finish(Throwable ex){if(done)return;done=true;exclude(sourceBlue);exclude(watcher);if(ex!=null){System.out.println("[BOSS_FAIL] "+ex);ex.printStackTrace();}else System.out.println("[BOSS_COMPLETE] "+passes);Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void canceledDeath(LivingDeathEvent e){if(e.getEntity().getTags().contains("qa_cancel_boss")){e.setCanceled(true);e.getEntity().setHealth(3);}}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void server(TickEvent.ServerTickEvent ev){
        if(done||OUT.isBlank()||ev.phase!=TickEvent.Phase.END||ev.getServer().getPlayerCount()==0)return;
        var s=ev.getServer();var p=s.getPlayerList().getPlayers().get(0);var l=s.overworld();
        try{
            ticks++;
            if(ticks==10){
                ck(FMLPaths.CONFIGDIR.get().toString().contains(".work"),"QA sandbox only");PvpBattleConfig.AUTO_START_PVPLOOT.set(false);PvpBattleConfig.TEAM_SPAWN_TOGETHER.set(false);
                p.setGameMode(GameType.SURVIVAL);p.addTag("al_t1");l.setBlockAndUpdate(new BlockPos(14304,83,-2352),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());p.teleportTo(l,14304.5,84,-2352.5,0,0);
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle start");ck(BattleManager.bossKillActive(),"real round started");
                attachments(s,p);sourceBlue=fake(l,"QA_Blue",2,playerTitles,playerSubtitles);sourceGreen=fake(l,"QA_Green",3,null,null);watcher=fake(l,"QA_Watcher",0,watcherTitles,watcherSubtitles);
                outside=fake(s.getLevel(Level.NETHER),"QA_Training",0,null,null);
                ck(BattleManager.bossAudience(p)&&BattleManager.bossAudience(sourceBlue)&&BattleManager.bossAudience(watcher)&&!BattleManager.bossAudience(outside),"audience participants and spectator; other dimension excluded");
            }
            if(ticks==25){
                titan=boss(l,"zulan_titan:zulan_titan",14334.5,68,-1515.5);
                knight=boss(l,"white_night:vesper_cantor",14861.5,177,-3147.5);
                duke=boss(l,"malga:ashen_grand_duke",13824.5,-7,-2847.5);
                spawn(l,titan);spawn(l,knight);spawn(l,duke);
                ck(BossAnnounce.identify(titan)!=null&&BossAnnounce.identify(knight)!=null&&BossAnnounce.identify(duke)!=null,"three formal arena identifiers");
                var mini=boss(l,"zulan_titan:zulan_titan",14336.5,68,-1515.5);
                CompoundTag tag=mini.saveWithoutId(new CompoundTag());tag.putBoolean("MiniAlly",true);mini.load(tag);
                ck(BossAnnounce.identify(mini)==null,"mini allied titan excluded");
                var stray=boss(l,"white_night:vesper_cantor",14304.5,84,-2352.5);ck(BossAnnounce.identify(stray)==null,"boss copy outside official arena excluded");
                var arrow=new Arrow(l,sourceBlue);var wolf=EntityType.WOLF.create(l);wolf.setOwnerUUID(sourceGreen.getUUID());
                titanSource=lethal(l,p,p);var knightSource=lethal(l,arrow,arrow);var dukeSource=lethal(l,wolf,wolf);
                ck(p.getUUID().equals(BossAnnounce.ownerOf(titanSource))&&sourceBlue.getUUID().equals(BossAnnounce.ownerOf(knightSource))&&sourceGreen.getUUID().equals(BossAnnounce.ownerOf(dukeSource)),"direct player, native projectile and tame pet attribution");
                ck(BossAnnounce.ownerOf(l.damageSources().genericKill())==null,"unowned damage not falsely attributed");
                ck(BattleManager.bossCredit(s,UUID.randomUUID())==null,"unknown UUID not team credited");
                var roster=(Map<UUID,String>)field(BattleManager.class,"SCROLL_ROSTER").get(null);
                roster.put(p.getUUID(),"solo:"+p.getUUID());ck(BattleManager.bossCredit(s,p.getUUID()).label().contains(p.getName().getString()),"free player credited by real name not invented team");roster.put(p.getUUID(),"t1");
                include(sourceBlue);include(watcher);
                // This is a real server title, must retain its full window before the first boss.
                BattleManager.sendTitle(p,"系统优先 · QA","禁止覆盖");
                var earlier=new LivingDeathEvent(titan,titanSource);BossAnnounce.onDeath(earlier);earlier.setCanceled(true);
                kill(titan,titanSource);kill(knight,knightSource);kill(duke,dukeSource);
                BossAnnounce.onDeath(new LivingDeathEvent(titan,titanSource));
                cancelled=boss(l,"malga:ashen_grand_duke",13826.5,-7,-2847.5);cancelled.addTag("qa_cancel_boss");spawn(l,cancelled);
                cancelled.hurt(lethal(l,p,p),cancelled.getMaxHealth()+1000);ck(cancelled.isAlive(),"Forge canceled actual boss death restored health");
                var unowned=boss(l,"white_night:vesper_cantor",14863.5,177,-3147.5);spawn(l,unowned);kill(unowned,l.damageSources().genericKill());
            }
            if(ticks==30){
                ck((int)((Map)field(BossAnnounce.class,"pending").get(null)).size()==0,"confirmed candidates drained");
                ck((int)((Set)field(BossAnnounce.class,"announced").get(null)).size()==3,"duplicate, canceled and unowned deaths excluded");
                ck(watcherTitles.isEmpty()&&playerTitles.isEmpty(),"system title protected from three same-tick boss notices");
            }
            if(watcherTitles.size()>shots){shots=watcherTitles.size();observedTimes.add(l.getGameTime());
                ck(playerTitles.size()==shots&&watcherSubtitles.size()==shots&&playerSubtitles.size()==shots,"all online participants and viewer receive vanilla title+subtitle "+shots);
                var title=watcherTitles.get(shots-1);var subtitle=watcherSubtitles.get(shots-1);
                int[] rgb={0x64B8FF,0xE5D6FF,0xFF9A4D};String[] names={"祖蓝泰坦","白夜","玛尔迦"};String[] teams={"赤焰小队","苍蓝小队","翠影小队"};
                ck(title.getString().contains(names[shots-1])&&title.getStyle().getColor().getValue()==rgb[shots-1]&&subtitle.getString().contains(teams[shots-1]),"exact boss color and real team "+names[shots-1]);
                if(shots>1)ck(observedTimes.get(shots-1)-observedTimes.get(shots-2)>=71,"same-tick queue titles serialized");
                shotAt=ticks+16;
            }
            if(shotAt>0&&ticks==shotAt){capture="boss-"+shots+".png";if(shots==3)BossAnnounce.onDeath(new LivingDeathEvent(titan,titanSource));}
            if(shots==3&&ticks>=shotAt+20){
                ck(watcherTitles.size()==3&&((Deque)field(BossAnnounce.class,"queued").get(null)).isEmpty(),"exactly three notices, no replays");
                exclude(sourceBlue);exclude(watcher);s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"pvpbattle stop");
                ck(!BattleManager.bossKillActive(),"round stop disables new boss notices");finish(null);
            }
            if(ticks>440)throw new AssertionError("title queue timed out "+shots);
        }catch(Throwable ex){finish(ex);}
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent ev){if(done||ev.phase!=TickEvent.Phase.END)return;String shot=capture;if(shot!=null){capture=null;Screenshot.grab(new java.io.File(OUT),shot,Minecraft.getInstance().getMainRenderTarget(),m->{});}}
}