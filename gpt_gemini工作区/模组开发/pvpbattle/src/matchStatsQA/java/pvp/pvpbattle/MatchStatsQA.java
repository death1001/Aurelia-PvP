package pvp.pvpbattle;
import java.util.*;
import java.lang.reflect.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLPaths;

/** Disposable flat-world integration: real local client, actual Forge hurt/death and async disk. */
@Mod.EventBusSubscriber(modid="pvpbattle",value=Dist.CLIENT)
public final class MatchStatsQA {
    static final String OUT=System.getProperty("taotie.vfx.capture","");
    static int tick,stage,checks; static boolean done,veto;static UUID id;static ServerPlayer attacker;
    static Map index;
    static Field f(Class<?> c,String n)throws Exception{var f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static Map roster()throws Exception{return (Map)f(BattleManager.class,"SCROLL_ROSTER").get(null);}
    static Object session()throws Exception{return f(MatchStats.class,"session").get(null);}
    static void ck(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("[STATS_PASS] "+(++checks)+" "+label);}
    static void stop(Throwable error){if(done)return;done=true;if(error==null)System.out.println("[STATS_COMPLETE] "+checks);else{System.out.println("[STATS_FAIL] "+error);error.printStackTrace();}Minecraft.getInstance().execute(()->Minecraft.getInstance().stop());}
    static void setup(ServerPlayer p)throws Exception{
        var s=p.server;var w=s.overworld();p.setGameMode(GameType.SURVIVAL);p.addTag("al_t1");p.teleportTo(w,14334.5,68,-1515.5,0,0);p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(0);p.invulnerableTime=0;
        f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_GRACE);f(BattleManager.class,"multiTeamMatch").setBoolean(null,false);f(BattleManager.class,"phase").setInt(null,0);f(BattleManager.class,"ticksRemaining").setInt(null,10000);
        roster().clear();roster().put(p.getUUID(),"t1");attacker=FakePlayerFactory.getMinecraft(w);attacker.moveTo(14335.5,68,-1515.5,0,0);attacker.addTag("al_t2");attacker.setHealth(20);roster().put(attacker.getUUID(),"t2");
        for(Field field:net.minecraft.server.players.PlayerList.class.getDeclaredFields())if(Map.class.isAssignableFrom(field.getType())){field.setAccessible(true);var map=(Map)field.get(s.getPlayerList());if(map.get(p.getUUID())==p){index=map;break;}}
        ck(index!=null,"actual registered local player index");index.put(attacker.getUUID(),attacker);
        ck(BattleManager.statsActor(p)&&BattleManager.statsActor(attacker),"verified participants inside formal bounds, isolated flat world");
        MatchStats.start(s,roster().keySet());id=((MatchMetrics.Session)session()).matchId();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void cancel(LivingDeathEvent e){if(veto&&e.getEntity() instanceof ServerPlayer p){e.setCanceled(true);p.setHealth(9);}}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent e){
        if(done||OUT.isBlank()||e.phase!=TickEvent.Phase.END||e.getServer().getPlayerCount()==0)return;
        var s=e.getServer();var p=s.getPlayerList().getPlayers().get(0);try{tick++;
            if(tick==5){ck(FMLPaths.GAMEDIR.get().toString().contains(".work"),"disposable central runtime");s.overworld().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);s.overworld().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,s);s.overworld().getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(false,s);}
            if(stage==0&&tick>=80&&f(ServerPlayer.class,"f_8921_").getInt(p)<=0){
                MatchBossStatsQA.run(p);setup(p);
                ck(MatchStats.collecting(p),"collection only in active real roster");
                long t=System.nanoTime();int n=0;for(int i=0;i<100000;i++)if(MatchStats.collecting(s))n++;long enabled=System.nanoTime()-t;
                PvpBattleConfig.STATS_ENABLED.set(false);try{
                    ck(!MatchStats.collecting(p),"configuration disabled short-circuits actual actor");
                    t=System.nanoTime();int off=0;for(int i=0;i<100000;i++)if(MatchStats.collecting(s))off++;long disabled=System.nanoTime()-t;
                    ck(n==100000&&off==0,"100k gate calls enabled/disabled");System.out.println("[STATS_GATE_COST] enabled_ns="+enabled+" disabled_ns="+disabled);
                }finally{PvpBattleConfig.STATS_ENABLED.set(true);}
                var training=s.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("aurelia","training_ground")));
                if(training!=null){p.teleportTo(training,.5,80,.5,0,0);try{MatchSourceStatsQA.runOutside(p);}finally{p.teleportTo(s.overworld(),14334.5,68,-1515.5,0,0);}}
                else System.out.println("[STATS_SOURCE_SKIP] actual training dimension unavailable in isolated flat world (not a formal save copy).");
                MatchSourceStatsQA.run(p);
                var skill=new net.minecraft.resources.ResourceLocation("qa","future_skill");var weapon=new net.minecraft.resources.ResourceLocation("qa","future_weapon");
                ck(CombatReadability.register(new CombatReadability.Skill(skill,"Future fixture",0xffffff))&&MatchSources.registerSkill(skill,weapon),"future independent skill registry");
                p.setHealth(p.getMaxHealth());p.invulnerableTime=0;
                var future=p.damageSources().indirectMagic(attacker,attacker);
                try(var scope=CombatReadability.hit(attacker,p,skill)){ck(p.hurt(future,1),"actual new registry skill hit");}
                ck(MatchSources.weapon(future,p,attacker)==null,"future skill scope closes");
                p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD)); // mere holding; never count
                attacker.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND_SWORD));
                p.setAbsorptionAmount(0);p.setHealth(1);p.invulnerableTime=0;veto=true;
                try{p.hurt(p.damageSources().genericKill(),Float.MAX_VALUE);}finally{veto=false;}
                ck(p.isAlive()&&p.getHealth()==9,"real canceled death restores player, no kill");
                p.setAbsorptionAmount(0);p.setHealth(1);p.invulnerableTime=0;
                try(var scope=CombatReadability.hit(attacker,p,skill)){p.hurt(p.damageSources().indirectMagic(attacker,attacker),200);}
                ck(p.isDeadOrDying(),"actual lethal registered weapon damage killed real local client");
                MatchStats.transformation(attacker,"qa:confirmed_transform"); // explicit future server integration API
                MatchStats.victory(s,MatchMetrics.Outcome.NORMAL,Set.of(attacker.getUUID()));
                stage=1;
            }
            if(stage==1){var file=FMLPaths.GAMEDIR.get().resolve("aurelia-match-stats").resolve("match-"+id.toString().replace("-","")+".json");if(Files.exists(file)){
                String text=Files.readString(file);var json=com.google.gson.JsonParser.parseString(text).getAsJsonObject();
                ck(!text.contains(p.getUUID().toString())&&!text.contains(attacker.getUUID().toString())&&!text.contains(p.getGameProfile().getName()),"no participant identity persisted");
                var cols=new HashMap<String,Integer>();int c=0;for(var col:json.getAsJsonArray("count_columns"))cols.put(col.getAsString(),c++);
                var rows=json.getAsJsonArray("rows");boolean got=false,holding=false,killed=false,normal=false;
                for(var row:rows){var obj=row.getAsJsonObject();String key=obj.get("id").getAsString();String cat=obj.get("category").getAsString();var counts=obj.getAsJsonArray("counts");
                    if(cat.equals("overview")){normal=key.equals("NORMAL");killed=counts.get(cols.get("deaths")).getAsLong()==1;}
                    if(cat.equals("weapon")&&key.equals("qa:future_weapon"))got=counts.get(cols.get("kills")).getAsLong()==1&&counts.get(cols.get("unique_users")).getAsLong()==1;
                    if(cat.equals("weapon")&&key.equals("minecraft:iron_sword"))holding=true;
                }
                ck(killed,"only accepted death counted");
                ck(got&&!holding,"real registered weapon kill attributed; passive held sword excluded");
                ck(normal,"validated normal outcome");
                Path aggregate=file.resolveSibling("summary.csv");if(!Files.exists(aggregate)||!Files.readString(aggregate).contains("qa:future_weapon"))return;
                ck(Files.size(file)<65536&&Files.size(aggregate)<262144,"small single-round file and aggregate");
                System.out.println("[STATS_SIZE] json="+Files.size(file)+" csv="+Files.size(aggregate));
                Files.copy(file,Path.of(OUT).resolve("anonymous-match-example.json"),StandardCopyOption.REPLACE_EXISTING);Files.copy(aggregate,Path.of(OUT).resolve("summary-example.csv"),StandardCopyOption.REPLACE_EXISTING);
                index.remove(attacker.getUUID());f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_IDLE);roster().clear();
                ck(session()==null,"finished session discarded; no duplicate settlement");
                stop(null);
            }}
            if(tick>500)throw new AssertionError("statistics QA deadline stage="+stage);
        }catch(Throwable ex){if(index!=null&&attacker!=null)index.remove(attacker.getUUID());try{f(BattleManager.class,"mode").setInt(null,BattleManager.MODE_IDLE);}catch(Exception ignored){}stop(ex);}
    }
}
