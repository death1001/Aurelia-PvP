package pvp.captainamerica.ability;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pvp.classskills.ClassSkillsClient;
import pvp.captainamerica.CaptainAmericaMod;
import pvp.captainamerica.client.ShieldKeys;
import pvp.captainamerica.entity.CaptainShieldProjectile;

@Mod.EventBusSubscriber(modid="captainamerica",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class VanguardWitness {
 static final String out=System.getProperty("taotie.vfx.capture");
 static final StringBuilder report=new StringBuilder();
 static volatile boolean ready=false,finished=false; static volatile int key;static volatile String shot;
 static int tick,warm,pass,fail;static ServerPlayer p; static int y;static Cow a,b,c,d,friend,hidden;
 static double maxFlight; static boolean sawFlight; static int shields(){return (int)p.getInventory().items.stream().filter(s->s.is(CaptainAmericaMod.SHIELD.get())).count();}
 static long cd(String a){return SkillCooldowns.remaining(p,a,p.level().getGameTime());}
 static void check(String name,boolean ok,Object data){String line=(ok?"PASS ":"FAIL ")+name+" : "+data;report.append(line).append("\n");System.out.println("VANGUARD "+line);if(ok)pass++;else fail++;}
 static boolean near(float a,float b){return Math.abs(a-b)<.02;}
 static Cow cow(int x,int z){var l=p.serverLevel();var m=EntityType.COW.create(l);m.moveTo(x+.5,y,z+.5,180,0);m.setNoAi(true);m.setPersistenceRequired();m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);m.setHealth(100);l.addFreshEntity(m);return m;}
 static void remove(Cow... mobs){for(var m:mobs)if(m!=null)m.discard();}
 static void reset(){p.teleportTo(p.serverLevel(),.5,y,.5,0,0);p.setDeltaMovement(0,0,0);p.hurtMarked=true;}
 static void wall(int x,int z, boolean solid){for(int h=0;h<4;h++)p.level().setBlockAndUpdate(new BlockPos(x,y+h,z),solid?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());}
 static void hurt(Cow m){p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(m),8);}
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) throws Exception {
  if(out==null||!ready||finished||e.phase!=TickEvent.Phase.END||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
  p=e.getServer().getPlayerList().getPlayers().get(0);var l=p.serverLevel();int t=++tick;
  if(t==1){p.setGameMode(GameType.SURVIVAL);l.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,l.getServer());l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());l.setDayTime(6000);y=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,0,0)+4;for(int z=-5;z<22;z++)for(int x=-10;x<=10;x++)l.setBlockAndUpdate(new BlockPos(x,y-1,z),Blocks.SMOOTH_STONE.defaultBlockState());reset();p.getInventory().selected=0;p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CaptainAmericaMod.MORPHER.get()));}
  if(t==11)key=10;
  if(t==26){check("right click transformed",CaptainAmericaAbilities.isTransformed(p),p.getInventory().selected);check("exactly one bound shield",shields()==1,shields());a=cow(0,3);key=1;}
  if(t==36){check("V actual client key",cd("rush")>0,cd("rush"));check("V 6 block displacement",Math.abs(p.getZ()-6.5)<.1,p.position());check("V damage",near(a.getHealth(),86),a.getHealth());check("V stagger",a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),a.getActiveEffects());remove(a);reset();a=cow(0,2);b=cow(0,-2);key=2;}
  if(t==41){check("B actual key",cd("parry")>0,cd("parry"));hurt(b);check("rear does not parry",!Resonance.ready(p)&&near(b.getHealth(),100),b.getHealth());p.setHealth(p.getMaxHealth());hurt(a);check("front parry primes",Resonance.ready(p),p.getHealth());check("counter damage",a.getHealth()<100&&a.getHealth()>=84,a.getHealth());float f=a.getHealth();hurt(a);check("one counter per B",near(a.getHealth(),f),a.getHealth());p.setHealth(p.getMaxHealth());remove(a,b);reset();a=cow(0,10);b=cow(0,13);key=11;}
  if(t==52){check("real shield selected",p.getMainHandItem().is(CaptainAmericaMod.SHIELD.get()),p.getMainHandItem());key=4;}
  if(t>=53&&t<=82){for(var f:l.getEntitiesOfClass(CaptainShieldProjectile.class,p.getBoundingBox().inflate(38))){sawFlight=true;maxFlight=Math.max(maxFlight,f.getZ()-.5);}}
  if(t==62)shot="charged-throw";
  if(t==90){check("Z physical flight >9",sawFlight&&maxFlight>9,maxFlight);check("Z consumes prime",!Resonance.ready(p),cd("throw"));check("Z charged first =24",near(a.getHealth(),76),a.getHealth());check("Z second =16",near(b.getHealth(),84),b.getHealth());check("returned once",shields()==1&&p.getMainHandItem().is(CaptainAmericaMod.SHIELD.get()),shields());remove(a,b);a=cow(0,3);b=cow(2,6);c=cow(-1,9);d=cow(1,13);friend=cow(0,5);var board=l.getScoreboard();var team=board.addPlayerTeam("vanguardqa");board.addPlayerToTeam(p.getScoreboardName(),team);board.addPlayerToTeam(friend.getScoreboardName(),team);key=6;}
  if(t==134){check("C 4 unique enemies",near(a.getHealth(),85)&&near(b.getHealth(),85)&&near(c.getHealth(),85)&&near(d.getHealth(),85),List.of(a.getHealth(),b.getHealth(),c.getHealth(),d.getHealth()));check("C no friendly fire",near(friend.getHealth(),100),friend.getHealth());check("C return",shields()==1,shields());remove(a,b,c,d);a=cow(0,9);key=5;}
  if(t==141){check("X real key",CaptainAmericaAbilities.isWallActive(p),cd("wall"));var arrow=new Arrow(l,a);p.invulnerableTime=0;float f=p.getHealth();p.hurt(p.damageSources().arrow(arrow,a),8);check("X blocks enemy arrow",near(p.getHealth(),f),p.getHealth());check("X intercept primes",Resonance.ready(p),p.getHealth());Resonance.spend(p);p.invulnerableTime=0;p.hurt(p.damageSources().arrow(arrow,a),8);check("one prime per X",!Resonance.ready(p),p.getHealth());shot="shield-wall";}
  if(t==153){key=3;}
  if(t==163){check("R actionable",cd("rally")>0&&Resonance.ready(p),cd("rally"));check("R caster + ally",p.hasEffect(MobEffects.DAMAGE_BOOST)&&friend.hasEffect(MobEffects.DAMAGE_BOOST),friend.getActiveEffects());check("R no enemy buff",!a.hasEffect(MobEffects.DAMAGE_BOOST),a.getActiveEffects());remove(a,friend);reset();wall(0,1,true);p.getPersistentData().remove("captainamerica_cd_rush");key=1;}
  if(t==173){check("V cannot cross wall",p.getZ()<.9,p.position());check("blocked V no cooldown",cd("rush")==0,cd("rush"));hidden=cow(0,4);p.getPersistentData().remove("captainamerica_cd_throw");key=4;}
  if(t==201){check("Z cannot hit through wall",near(hidden.getHealth(),100),hidden.getHealth());check("Z wall return",shields()==1,shields());wall(0,1,false);remove(hidden);key=12;}
  if(t==211)key=10;
  if(t==225){check("morph off clears all",!CaptainAmericaAbilities.isTransformed(p)&&!Resonance.ready(p)&&!CaptainAmericaAbilities.isWallActive(p)&&shields()==0,shields());report.append("SUMMARY ").append(pass).append(" pass ").append(fail).append(" fail\n");Files.writeString(Path.of(out,"vanguard-qa.txt"),report.toString());finished=true;}
 }
 @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
  if(out==null||e.phase!=TickEvent.Phase.START)return;var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;if(mc.player==null||mc.level==null||mc.screen!=null)return;mc.setWindowActive(true);
  if(!ready&&++warm>35){mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);ready=true;}if(finished){mc.stop();return;}
  var pl=mc.player;int k=key;key=0;
  if(k>=1&&k<=3){var keybind=k==1?ClassSkillsClient.KEY_SLOT_1:k==2?ClassSkillsClient.KEY_SLOT_2:ClassSkillsClient.KEY_SLOT_3;KeyMapping.click(keybind.getKey());}
  if(k>=4&&k<=6)KeyMapping.click(ShieldKeys.KEYS[k-4].getKey());
  if(k==10)mc.gameMode.useItem(pl,InteractionHand.MAIN_HAND);
  if(k==11)for(int i=0;i<9;i++)if(pl.getInventory().getItem(i).is(CaptainAmericaMod.SHIELD.get())){pl.getInventory().selected=i;break;}
  if(k==12)pl.getInventory().selected=0;
 }
 @SubscribeEvent public static void render(TickEvent.RenderTickEvent e)throws Exception{
  if(out==null||e.phase!=TickEvent.Phase.END)return;var name=shot;if(name==null)return;shot=null;try(var frame=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){frame.writeToFile(Path.of(out,name+".png"));}
 }
}
