package pvp.training;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import pvp.classskills.ClassSkillsAPI;
import java.util.*;

@Mod.EventBusSubscriber(modid="aureliatraining",value=Dist.CLIENT)
public final class TrainingQA {
    static Practice guest;
    static int serverStep=575;
    @SubscribeEvent public static void advance(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||tick<576||failed||serverStep>=1280)return;
        try{test(e.getServer().getPlayerList().getPlayers().get(0),++serverStep);}
        catch(Throwable t){t.printStackTrace();failed=true;}
    }
    static void footing(ServerPlayer p){
        check(!p.serverLevel().isEmptyBlock(p.blockPosition().below()) && p.serverLevel().noCollision(p),"landing "+p.blockPosition());
    }
    static int tick;static boolean failed;
    static String[] original;static int iron;
    static void check(boolean ok,String label){
        System.out.println("ACADEMY "+(ok?"OK ":"FAIL ")+label);
        if(!ok)throw new AssertionError(label);
    }
    static void click(ServerPlayer p,int slot){p.containerMenu.clicked(slot,0,ClickType.PICKUP,p);}
    static void test(ServerPlayer p,int t){
        var server=p.server;
        var s=Training.sessions.get(p.getUUID());
        switch(t){
            case 55->{
                for(String cmd:new String[]{"scoreboard objectives add alba dummy","scoreboard players set #state alba 0","gamemode adventure @a","clear @a","give @a iron_ingot 7","scoreboard players enable @a training","execute as @a run trigger training"})
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),cmd);
                original=ClassSkillsAPI.getEquippedSlots(p);
                iron=p.getInventory().countItem(Items.IRON_INGOT);
            }
            case 148->{
                check(s!=null && Training.allowed(p) && iron==7,"entered");
                check(p.getInventory().countItem(Items.NETHER_STAR)==1,"star");
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"train");
            }
            case 194->{
                check(p.containerMenu instanceof Panel,"panel");
                p.containerMenu.clicked(11,0,ClickType.QUICK_MOVE,p);
                check(p.getInventory().countItem(Items.ENCHANTED_BOOK)==0,"locked menu");

            }
            case 208->{
                for(int j=3;j>=0;j--){
                    click(p,10+2*j);
                    check(s.role.equals(Panel.ROLES[j]) && s.skills.size()==3 && ClassSkillsAPI.hasOverride(p,Practice.ID),s.role);
                }
                click(p,31);check(s.skills.get(0).skillId().equals("warrior_active_4"),"replace");
                click(p,10);
            }
            case 245->Training.request(p,12);
            case 282->{
                click(p,9);check(s.issued.size()==1,"weapon");
                click(p,9);check(s.issued.size()==1,"unique");
                for(int j=0;j<9;j++){
                    var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.parse(Panel.KIT[j]));
                    check(item!=null && p.containerMenu.getSlot(9+j).getItem().is(item),Panel.KIT[j]);
                    click(p,9+j);
                    check(s.issued.contains(item),"loan "+j);
                }
                Training.request(p,3);
            }
            case 323->click(p,29);
            case 353->{
                check(s.targets.size()==1,"spawn");
                var m=s.targets.get(0).mob();
                float hp=m.getHealth();
                m.hurt(p.damageSources().playerAttack(p),10);
                // Installed combat modifiers may scale base damage. Compare against actual health loss.
                double loss=hp-m.getHealth();
                check(loss>0 && s.meter.hits==1 && Math.abs(s.meter.total-loss)<.001,"damage "+s.meter.total+" hp loss "+loss);
            }
            case 375->{
                s.cast(p,1);
                check(s.meter.hits>=2 && !s.cooldown.isEmpty(),"warrior attack "+s.meter.report());
            }
            case 407->Training.request(p,5);
            case 451->{
                p.closeContainer();
                for(int j=1;j<7;j++){
                    s.deploy(j,0);
                    check(s.targets.size()==(j==5?3:1),"mode "+j);
                }
                s.deploy(1,1);
                var m=s.targets.get(0).mob();
                m.hurt(p.damageSources().playerAttack(p),10);
                check(s.meter.total>0 && s.meter.total<10,"armored "+s.meter.total);
                s.deploy(3,2);
            }
            case 484->{
                check(s.targets.get(0).mob().distanceToSqr(s.targets.get(0).home())>.01,"moving");
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"trigger training");
            }
            case 535->{
                check(!Training.inside(p) && s==null,"exit");
                check(p.getInventory().countItem(Items.IRON_INGOT)==7 && p.getInventory().countItem(Items.NETHER_STAR)==0,"returned");
                check(Arrays.equals(original,ClassSkillsAPI.getEquippedSlots(p))&&!ClassSkillsAPI.hasOverride(p,Practice.ID),"original slots");
                var m=new Meter();m.hit(0,10);m.hit(40,5);check(m.hits==2 && Math.abs(m.dps()-300.0/41)<.001,"meter");
                m.hit(140,1);check(m.hits==1 && m.peak==1,"timeout");
                for(String cmd:new String[]{"scoreboard players enable @a training","execute as @a run trigger training"})
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),cmd);
            }
            case 575->Training.request(p,6);
            case 613->{
                p.closeContainer();
                for(int d:new int[]{2,3,4,6,25,50,75,100}){
                    s.deploy(0,d<10?0:1,d);
                    check(Math.abs(s.targets.get(0).mob().distanceTo(p)-d)<.01,"range "+d);
                    footing(p);
                }
                check(!s.rangeChunks.isEmpty(),"long range loaded");
            }
            case 617->{
                check(s.targets.get(0).marker()!=null,"100m bullseye");
                var arrow=new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(),p);
                arrow.setNoGravity(true);
                arrow.setPos(p.getX(),p.getY()+1,p.getZ());
                arrow.shoot(0,0,-1,4,0);
                p.serverLevel().addFreshEntity(arrow);
            }
            case 650->{
                check(s.meter.hits==1,"100m projectile "+s.meter.hits);
                check(s.targets.size()==1 && s.targets.get(0).mob().isAlive(),"100m persistent");
                s.deploy(8,2,75);
                check(s.targets.size()==5 && s.unlimited,"battery");
                footing(p);
                p.setHealth(10);
            }
            case 699->{
                check(s.targets.size()==5,"persistent five targets "+s.targets.size());
                check(p.getHealth()>10 && p.getInventory().countItem(Items.ARROW)>0,"supply hp="+p.getHealth()+" arrows="+p.getInventory().countItem(Items.ARROW)+" targets="+s.targets.size()+" pos="+p.position());
                s.observe();footing(p);s.returnLine();footing(p);
                s.deploy(7,2,25);
                check(s.targets.get(0).mob() instanceof net.minecraft.world.entity.animal.IronGolem,"golem");
                s.targets.get(0).mob().hurt(p.damageSources().playerAttack(p),20);
                check(s.meter.hits==1,"golem meter");
            }
            case 740->{
                s.clearTargets();
                var fp=net.minecraftforge.common.util.FakePlayerFactory.get(p.serverLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"SparTester"));
                guest=Training.enter(fp);
                Training.request(p,7);
            }
            case 779->{
                click(p,27);
                check(guest.arena.invite==s,"invite");
                guest.arena.answer(false);
                check(!s.arena.active() && guest.arena.invite==null,"decline");
                guest.arena.ask(s);
                s.arena.answer(true);
                check(s.arena.opponent==guest && guest.arena.opponent==s,"accepted");
                footing(p);
                var fp=guest.player;
                fp.setPos(112.5,221,104.5);
                check(!Arena.versus(s,guest),"spawn shield");
                s.arena.safeUntil=guest.arena.safeUntil=0;
                check(Arena.versus(s,guest),"duel");
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,40,4,false,false));
                check(!p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),"alba protection filter");
                p.invulnerableTime=0;
                p.hurt(p.damageSources().playerAttack(fp),5);
                check(p.getHealth()<p.getMaxHealth(),"pvp hit "+p.getHealth());
                p.invulnerableTime=0;
                p.hurt(p.damageSources().playerAttack(fp),200);
                check(p.isAlive() && p.getHealth()==p.getMaxHealth() && s.arena.falls==1 && guest.arena.kills==1,"knockout");
                check(s.arena.protectedNow(),"respawn shield");
            }
            case 803->{
                guest.arena.end(true);
                check(!s.arena.active(),"paired exit");
                s.arena.start(1,null,0);footing(p);
                s.arena.safeUntil=0;
                check(!Arena.versus(s,guest),"bystander");
                s.arena.end(true);
                s.arena.start(1,null,1);footing(p);
                s.arena.end(true);
                Training.leave(guest.player);
                s.arena.start(2,null,0);footing(p);
            }
            case 857->{
                s.arena.safeUntil=0;p.setPos(.5,214,188.5);s.arena.tick();
                check(s.arena.falls==1 && s.arena.bounds(),"void rescue");
                footing(p);s.arena.end(true);
            }
            case 875->Training.request(p,8);
            case 905->{
                var g=s.games;
                click(p,11);
                check(g.mode==0,"games menu");
                for(int k=0;k<4;k++){
                    if(k!=0)g.begin(k);
                    check(g.mode==k,"course "+k);footing(p);
                    for(int j=1;j<=Course.count(k);j++){
                        var a=Course.point(k,j);
                        p.setPos(a.getX()+.5,a.getY(),a.getZ()+.5);p.setOnGround(true);
                        g.race(s.time()+j*20);
                        if(j==1){
                            check(g.step==1,"checkpoint "+k);
                            p.setPos(p.getX(),210,p.getZ());g.race(s.time()+21);
                            check(p.blockPosition().equals(a),"rescue "+k);
                        }
                    }
                    check(!g.active()&&Records.get(s).best(s,k)!=null,"race result "+k);
                }
                g.begin(2);
            }
            case 945->{s.games.end(true);s.games.begin(4);footing(p);}
            case 985->{
                var g=s.games;
                var inv=p.getInventory();
                for(int n=0;n<9;n++)if(inv.getItem(n).getItem().toString().equals("magic_broom"))inv.selected=n;
                var a=p.getMainHandItem();
                check(a.getItem().toString().equals("magic_broom"),"broom loan "+a);
                p.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                var after=a.finishUsingItem(p.serverLevel(),p);inv.setItem(inv.selected,after);p.stopUsingItem();
                check(Course.broom(s),"broom mounted");
                for(int j=1;j<=4;j++){
                    var gate=Course.point(4,j);
                    var pos=net.minecraft.world.phys.Vec3.atCenterOf(gate);
                    check(!Course.crossed(pos.add(-2,10,0),pos.add(2,10,0),gate),"ring miss "+j);
                    g.prev=pos.add(-2,0,0);p.setPos(pos.add(2,0,0));g.race(s.time()+j*40);
                }
                check(!g.active()&&Records.get(s).best(s,4)!=null,"four rings");
                g.begin(5);
            }
            case 1005->{
                var g=s.games;
                var dummy=s.targets.get(0).mob();
                float before=dummy.getHealth();
                dummy.hurt(p.damageSources().playerAttack(p),12);
                double dealt=before-dummy.getHealth();
                check(g.running&&dealt>0&&Math.abs(g.total-dealt)<.001,"damage start "+g.total+" hp loss "+dealt);
                long expected=Math.round(g.total*100);
                g.deadline=s.time();g.tick();
                check(Records.get(s).best(s,5).value()==expected,"damage result");
                g.begin(6);footing(p);
            }
            case 1040->{
                var g=s.games;
                p.setPos(Games.center(6)+.5+((g.tile&1)==1?3:-3),235,190.5+(g.tile>1?3:-3));
                g.signal=s.time();g.tick();check(g.score==1,"safe tile");
                p.setPos(-111.5,235,190.5);
                for(int i=0;i<3;i++){g.signal=s.time();g.tick();}
                check(!g.active()&&Records.get(s).best(s,6).value()==1,"dodge lives");
                g.begin(7);
            }
            case 1070->{
                var g=s.games;var mob=s.targets.get(0).mob();
                check(mob.getY()>226,"airborne");
                var a=new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(),p);
                mob.hurt(p.damageSources().arrow(a,p),3);
                check(g.score==1,"air shot");
                g.deadline=s.time();g.tick();
                check(Records.get(s).best(s,7)!=null,"air result");
                Training.reclaim(p,true);
                guest=Training.enter(guest.player);g.begin(8);guest.games.begin(8);
                g.signal=guest.games.signal=s.time();g.tick();
                check(g.running&&guest.games.running,"king start");
            }
            case 1100->{
                var g=s.games;var h=guest.games;
                g.start=h.start=s.time()-1;
                guest.player.setPos(p.getX()+2,p.getY(),p.getZ());
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                p.hurt(p.damageSources().playerAttack(guest.player),3);
                check(p.getDeltaMovement().x<-.5 && p.getHealth()==p.getMaxHealth(),"king push");
                guest.player.setPos(-166,226,190);h.tick();g.tick();
                check(!g.active()&&Records.get(s).best(s,8)!=null,"king winner");
                g.begin(9);h.begin(9);g.signal=h.signal=s.time();g.tick();
                check(g.running&&h.running,"brawl start");
            }
            case 1130->{
                var g=s.games;var h=guest.games;
                g.start=h.start=s.time()-1;
                String old=g.weapon;g.swap=s.time();g.tick();
                check(!old.equals(g.weapon)&&Games.special(p.getMainHandItem()),"weapon rotate");
                h.down(g);
                check(g.score==1,"brawl point");
                g.deadline=s.time();g.tick();
                check(!g.active()&&!h.active()&&Records.get(s).best(s,9)!=null,"brawl final");
                check(!Games.special(p.getMainHandItem())&&!Games.special(guest.player.getMainHandItem()),"round weapons cleared");
                Training.leave(guest.player);
                var board=Records.get(s);
                long best=board.best(s,0).value();board.submit(s,0,best+100,"slower");
                check(board.best(s,0).value()==best,"personal best");
                var copy=Records.load(board.save(new net.minecraft.nbt.CompoundTag()));
                check(copy.data.size()==10 && copy.best(s,8).value()==1,"records reload "+copy.data.size());
                Training.request(p,9);
            }
            case 1170->{p.closeContainer();s.flight();footing(p);check(s.pad==9,"flight practice");}
            case 1220->{
                check(s.targets.get(0).home().distanceToSqr(s.targets.get(0).mob().position())>4,"flight movement");
                s.returnLine();footing(p);s.clearTargets();
                s.games.begin(0);
            }
            case 1260->{
                s.games.end(true);
                check(s!=null,"reentry");
                Training.lend(s,Items.DIAMOND_SWORD,1);
                s.select("mage");
                s.games.begin(7);
                check(s.games.active() && !s.targets.isEmpty(),"active before match");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"scoreboard players set #state alba 2");
            }
            case 1280->{
                check(s==null&&!Training.allowed(p)&&!ClassSkillsAPI.hasOverride(p,Practice.ID),"match lockout");
                check(p.getInventory().countItem(Items.DIAMOND_SWORD)==0 && p.getInventory().countItem(Items.IRON_INGOT)==7,"match cleanup");
                check(p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,p.getBoundingBox().inflate(16),Training::dummy).isEmpty(),"despawn");
                System.out.println("ACADEMY SUCCESS");
            }
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END||mc.player==null||mc.getSingleplayerServer()==null)return;
        if(!mc.gameDirectory.toPath().toAbsolutePath().normalize().toString().replace((char)92,(char)47).matches(".*/tools/vfx/[.]work/practiceQA[0-9]*/client") || !"VfxTester".equals(mc.player.getScoreboardName()))return;
        int i=++tick;
        if(serverStep>=1280 && i>597||failed){mc.stop();return;}
        int step=serverStep;
        if(i==181||i==233||i==271||i==309||i==397||i==433||step==597||step==643||step==687||step==725||step==766||step==844||step==897||step==937||step==977||step==1035||step==1094||step==1158||step==1208||step==1250)
            Screenshot.grab(mc.gameDirectory,"qa"+(i>575?step:i)+".png",mc.getMainRenderTarget(),c->{});
        if(i==196)mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,11,0,ClickType.PICKUP,mc.player);
        var server=mc.getSingleplayerServer();
        if(i>1 && i<=575)server.execute(()->{
            try{test(server.getPlayerList().getPlayers().get(0),i);}
            catch(Throwable t){t.printStackTrace();failed=true;}
        });
    }
}
