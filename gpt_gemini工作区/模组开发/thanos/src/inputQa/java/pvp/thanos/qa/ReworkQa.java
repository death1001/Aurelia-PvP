package pvp.thanos.qa;

import java.io.File;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import pvp.thanos.*;
import pvp.thanos.ability.*;
import pvp.thanos.item.ThanosMorphStorage;
import pvp.thanos.network.*;
import pvp.classskills.ClassSkillsMod;

@Mod.EventBusSubscriber(modid=ThanosMod.MODID,value=Dist.CLIENT)
public final class ReworkQa {
 static int t,r,checks,fails; static boolean ended; static Cow foe,ally,hidden; static double x,y,z; static float hp;
 static final Item MORPH(){return ThanosMod.MORPHER.get();}
 static ItemStack named(Item i,String s){var d=new ItemStack(i);d.setHoverName(Component.literal(s));return d;}
 static int count(ServerPlayer p,Item i){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++)if(p.getInventory().getItem(j).is(i))n+=p.getInventory().getItem(j).getCount();return n;}
 static void chk(boolean b,String s){checks++;if(!b)fails++;System.out.println("THANOS_GAME_"+(b?"OK":"FAIL")+" mode="+r+" tick="+t+" "+s);}
 static void serv(Minecraft m,Consumer<ServerPlayer> f){var id=m.player.getUUID();var sv=m.getSingleplayerServer();sv.submit(()->f.accept(sv.getPlayerList().getPlayer(id))).join();}
 static Cow cow(ServerPlayer p,double dx,double dz){var sl=p.serverLevel();var c=EntityType.COW.create(sl);c.moveTo(x+dx,y,z+dz,180,0);c.setNoAi(true);c.setPersistenceRequired();c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);c.setHealth(200);c.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);sl.addFreshEntity(c);return c;}
 static void heal(){for(var c:List.of(foe,ally,hidden)){c.setHealth(200);c.invulnerableTime=0;}}
 static void orig(ServerPlayer p){p.teleportTo(p.serverLevel(),x,y,z,0,0);}
 static void pic(Minecraft m,String s){Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),(r==0?"1p-":"3p-")+s+".png",m.getMainRenderTarget(),msg->System.out.println("GEM_CAPTURE "+msg.getString()));}
 static void primary(int k){ClassSkillsMod.NET.sendToServer(new ClassSkillsMod.C2SCastSlotPacket(k,null));}
 static void extra(int k){ModPackets.CHANNEL.sendToServer(new ThanosCastExtraPacket(k));}
 static void use(Minecraft m)throws Exception{var f=Arrays.stream(Minecraft.class.getDeclaredMethods()).filter(v->(v.getName().equals("startUseItem")||v.getName().equals("m_91277_"))&&v.getParameterCount()==0).findFirst().orElseThrow();f.setAccessible(true);f.invoke(m);}
 static void mode(Minecraft m)throws Exception{var c=Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");var patch=Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch",Entity.class,Class.class).invoke(null,m.player,c);c.getMethod(r==1?"toEpicFightMode":"toVanillaMode",boolean.class).invoke(patch,true);chk((boolean)c.getMethod("isEpicFightMode").invoke(patch)==(r==1),"Epic state");}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent ev){if(ev.phase!=TickEvent.Phase.END||ended||!Boolean.getBoolean("thanos.rework.qa"))return;
 var m=Minecraft.getInstance();if(m.player==null||m.level==null||m.getSingleplayerServer()==null||(m.screen!=null&&!(m.screen instanceof net.minecraft.client.gui.screens.DeathScreen)))return;
 try{++t;
 if(t==12){m.options.pauseOnLostFocus=false;m.options.setCameraType(r==0?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_BACK);serv(m,p->{var sl=p.serverLevel();p.setGameMode(GameType.SURVIVAL);if(r==0){x=p.blockPosition().getX()+.5;z=p.blockPosition().getZ()+.5;y=p.blockPosition().getY();}orig(p);
 for(int dz=-3;dz<=14;dz++)for(int dx=-4;dx<=4;dx++)for(int dy=-1;dy<=3;dy++){var b=BlockPos.containing(x+dx,y+dy,z+dz);sl.setBlockAndUpdate(b,(dy==-1||dz==8?Blocks.STONE:Blocks.AIR).defaultBlockState());}
 p.getInventory().clearContent();p.getInventory().selected=0;p.setItemSlot(EquipmentSlot.MAINHAND,r==0?named(MORPH(),"test-device"):new ItemStack(Items.DIAMOND_SWORD));p.setItemSlot(EquipmentSlot.OFFHAND,r==0?new ItemStack(Items.SHIELD):named(MORPH(),"test-device"));p.getInventory().setItem(1,new ItemStack(Items.IRON_SWORD));p.setItemSlot(EquipmentSlot.HEAD,named(Items.GOLDEN_HELMET,"saved-helm"));p.inventoryMenu.broadcastChanges();
 foe=cow(p,0,4);ally=cow(p,1,3);hidden=cow(p,0,10);var sc=sl.getScoreboard();var team=sc.getPlayerTeam("thanosqa");if(team==null)team=sc.addPlayerTeam("thanosqa");sc.addPlayerToTeam(p.getScoreboardName(),team);sc.addPlayerToTeam(ally.getScoreboardName(),team);
 });mode(m);}
 if(t==24&&r==1){m.options.keyShift.setDown(true);m.player.setShiftKeyDown(true);}
 if(t==39||t==346)m.options.keyShift.setDown(false);
 if(t==330&&r==1){m.options.keyShift.setDown(true);m.player.setShiftKeyDown(true);}
 if(t==30){serv(m,p->{p.getFoodData().setFoodLevel(12);p.setHealth(p.getMaxHealth()*0.5F);});m.options.keyUse.setDown(true);use(m);}if(t==34)m.options.keyUse.setDown(false);
 if(t==53){serv(m,p->{chk(ThanosAbilities.isTransformed(p),"right-click morph");chk(count(p,MORPH())==1&&ThanosMorphStorage.isSessionMorpher(r==0?p.getMainHandItem():p.getOffhandItem()),"one session-bound real morpher");chk(Math.abs(p.getHealth()/p.getMaxHealth()-.5F)<.001,"wounded morph preserves HP fraction");
 if(r==0){p.drop(false);chk(count(p,MORPH())==1&&ThanosMorphStorage.isSessionMorpher(p.getMainHandItem()),"Q retains bound device and creates no extra inventory copy");}
 chk(Math.abs(p.getBbHeight()-1.8)<.02&&Math.abs(p.getBbWidth()-.6)<.02&&Math.abs(p.getEyeHeight()-1.62)<.05,"normal player dimensions and eye height: "+p.getBbHeight()+"/"+p.getEyeHeight());ThanosAbilities.resetCooldowns(p);});m.player.getInventory().selected=1;}
 if(t==62){serv(m,p->{var test=net.minecraftforge.common.util.FakePlayerFactory.get(p.serverLevel(),new com.mojang.authlib.GameProfile(UUID.fromString("a00173ce-7668-47ae-86c6-5a03d4fc4512"),"QA_Opponent"));test.setGameMode(GameType.SURVIVAL);p.addTag("al_t1");test.addTag("al_t1");chk(AllyCheck.isFriendly(p,test),"server player same team excluded");test.removeTag("al_t1");test.addTag("al_t2");chk(!AllyCheck.isFriendly(p,test),"server player opposing team targetable");p.removeTag("al_t1");test.removeTag("al_t2");chk(p.getMainHandItem().is(Items.IRON_SWORD),"switch weapon through hotbar");chk(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE)-6)<.01,"iron sword attack="+p.getAttributeValue(Attributes.ATTACK_DAMAGE));});primary(0);primary(0);}
 if(t==66)pic(m,"v-power");
 if(t==82){serv(m,p->{chk(foe.getHealth()==170,"V one 30 damage: "+foe.getHealth());chk(ally.getHealth()==200,"V excludes ally");});primary(1);}
 if(t==86)pic(m,"b-blink");
 if(t==98){serv(m,p->{chk(p.getZ()>z+1&&p.getZ()<z+8,"B stops before wall "+(p.getZ()-z));orig(p);p.setHealth(p.getMaxHealth());hp=p.getHealth();});primary(2);}
 if(t==102)pic(m,"r-ward");
 if(t==112)serv(m,p->{p.invulnerableTime=0;p.hurt(p.damageSources().magic(),4);chk(p.getHealth()==hp,"R intercepts");p.invulnerableTime=0;p.hurt(p.damageSources().magic(),4);chk(p.getHealth()<hp,"R one hit only");heal();});
 if(t==124)extra(0);if(t==131)pic(m,"z-clones");
 if(t==228){serv(m,p->{float dealt=200-foe.getHealth();chk(dealt>0&&dealt<=24,"Z capped actual damage "+dealt);chk(ally.getHealth()==200&&hidden.getHealth()==200,"Z allies and wall");heal();});extra(1);extra(1);}
 if(t==243)pic(m,"x-beam");
 if(t==294){serv(m,p->{chk(foe.getHealth()==160,"X five hits "+(200-foe.getHealth()));chk(ally.getHealth()==200&&hidden.getHealth()==200,"X wall and ally protected");heal();});extra(2);extra(2);}
 if(t==312)pic(m,"c-snap");
 if(t==218){serv(m,p->{var id=new ResourceLocation("starbolt","starbolt_crossbow");var i=ForgeRegistries.ITEMS.getValue(id);chk(i!=null&&i!=Items.AIR,"actual custom weapon present");p.getInventory().setItem(2,new ItemStack(i));p.inventoryMenu.broadcastChanges();});m.player.getInventory().selected=2;}
 if(t==222)extra(1);
 if(t==226){serv(m,p->{chk(WeaponSkillRoute.owns(p),"custom weapon owns keys");chk(p.getPersistentData().getLong(SkillCooldowns.NBT_BEAM_CD)<=p.serverLevel().getGameTime(),"custom weapon denies Thanos beam packet");});m.player.getInventory().selected=1;}
 if(t==322){serv(m,p->{chk(foe.getHealth()==168,"C one 32 hit "+(200-foe.getHealth()));chk(hidden.getHealth()==200&&ally.getHealth()==200,"C allies and cover");});m.player.getInventory().selected=0;}
 if(t==335){serv(m,p->{p.getFoodData().setFoodLevel(12);p.setHealth(p.getMaxHealth()*.25F);});m.options.keyUse.setDown(true);use(m);}if(t==340)m.options.keyUse.setDown(false);
 if(t==370){serv(m,p->{chk(!ThanosAbilities.isTransformed(p),"right-click exit");chk(Math.abs(p.getHealth()/p.getMaxHealth()-.25F)<.001,"wounded exit preserves HP fraction");chk(count(p,MORPH())==1&&count(p,Items.GOLDEN_HELMET)==1&&count(p,Items.IRON_SWORD)==1,"device, stash and weapon preserved");chk(p.getItemBySlot(EquipmentSlot.HEAD).getHoverName().getString().equals("saved-helm"),"original named helmet restored");for(var c:List.of(foe,ally,hidden))c.discard();});
 serv(m,p->{
 var old=new ThanosMorphStorage.StashedGear(0,named(MORPH(),"escrow"),new ItemStack(Items.SHIELD),new ItemStack[]{named(Items.GOLDEN_HELMET,"old"),ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY});
 p.getInventory().clearContent();var temp=new ItemStack(MORPH());temp.getOrCreateTag().putBoolean(ThanosMorphStorage.BOUND,true);temp.getOrCreateTag().putUUID(ThanosMorphStorage.TOKEN,UUID.randomUUID());p.setItemSlot(EquipmentSlot.MAINHAND,temp);p.getPersistentData().put("thanos_stashed_gear",old.toTag());
 ThanosMorphStorage.onLogin(new PlayerEvent.PlayerLoggedInEvent(p));ThanosMorphStorage.onLogin(new PlayerEvent.PlayerLoggedInEvent(p));chk(count(p,MORPH())==1&&count(p,Items.SHIELD)==1&&count(p,Items.GOLDEN_HELMET)==1&&p.getMainHandItem().getHoverName().getString().equals("escrow"),"legacy NBT recovered idempotently");
 ThanosMorphStorage.enterMorph(p,true);var event=new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic());ThanosMorphStorage.onDeath(event);ThanosMorphStorage.onDeath(event);chk(count(p,MORPH())==1&&count(p,Items.GOLDEN_HELMET)==1&&!ThanosAbilities.isTransformed(p),"death handler returns one original before vanilla drop stage");
 });}
 if(t==384){serv(m,p->{var level=p.serverLevel();level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(r==1,p.getServer());ThanosMorphStorage.enterMorph(p,true);p.hurt(p.damageSources().genericKill(),Float.MAX_VALUE);chk(!p.isAlive(),"vanilla fatal damage/death");});}
 if(t==390){serv(m,p->{int drops=p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(6)).stream().filter(e->e.getItem().is(MORPH())).mapToInt(e->e.getItem().getCount()).sum();chk(count(p,MORPH())==(r==1?1:0)&&drops==(r==1?0:1),"real keepInventory="+(r==1)+" device drops="+drops+" held="+count(p,MORPH()));if(r==0)p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(6)).forEach(e->e.discard());});m.player.respawn();m.setScreen(null);}
 if(t==426){serv(m,p->{chk(p.isAlive()&&!ThanosAbilities.isTransformed(p),"respawn clean");if(r==1)chk(count(p,MORPH())==1&&count(p,Items.GOLDEN_HELMET)==1,"kept escrow intact after respawn");});if(++r>=2){ended=true;System.out.println("THANOS_REWORK_QA_END checks="+checks+" failures="+fails);if(!Boolean.getBoolean("thanos.overview.qa"))m.stop();}else t=0;}
 }catch(Throwable e){ended=true;e.printStackTrace();System.out.println("THANOS_REWORK_QA_ABORT "+e);m.stop();}
 }
}