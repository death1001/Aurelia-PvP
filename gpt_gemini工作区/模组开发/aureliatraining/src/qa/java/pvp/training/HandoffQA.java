package pvp.training;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.ClickType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import pvp.classskills.ClassSkillsAPI;

@Mod.EventBusSubscriber(modid="aureliatraining",value=Dist.CLIENT)
public final class HandoffQA {
    static volatile int step;
    static volatile boolean done,enabled;
    static int last;
    static Practice original;
    static final List<Practice> guests=new ArrayList<>();
    static long[] times=new long[100];
    static void check(boolean ok,String name){
        System.out.println("HANDOFF "+(ok?"OK ":"FAIL ")+name);
        if(!ok)throw new AssertionError(name);
    }
    static int count(ServerPlayer p,String id){return p.getInventory().countItem(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id)));}
    @SubscribeEvent public static void frame(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END||mc.player==null||mc.getSingleplayerServer()==null)return;
        if(!mc.gameDirectory.toPath().toAbsolutePath().normalize().toString().replace((char)92,(char)47).matches(".*/tools/vfx/[.]work/handoff[0-9]+/client") || !"VfxTester".equals(mc.player.getScoreboardName()))return;
        enabled=true;
        int t=step;
        if(done){mc.stop();return;}
        for(int n:new int[]{125,310,425,529,605}){
            if(t>=n && last<n){Screenshot.grab(mc.gameDirectory,"handoff"+n+".png",mc.getMainRenderTarget(),c->{});last=n;}
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!enabled||done)return;
        try{test(e.getServer().getPlayerList().getPlayers().get(0),++step);}
        catch(Throwable t){t.printStackTrace();done=true;}
    }
    static void test(ServerPlayer p,int t){
        var srv=p.server;var g=Training.sessions.get(p.getUUID());var b=p.getInventory();
        var cmd=srv.getCommands();var src=p.createCommandSourceStack().withPermission(4);
        if(t>=168&&t<268){
            long n=System.nanoTime();
            for(var a:guests)a.tick();
            times[t-168]=System.nanoTime()-n;
        }
        switch(t){
            case 50->{
                check(Bridge.score(srv,"#state")==0,"alba loaded");
                cmd.performPrefixedCommand(src,"gamemode adventure @s");
                cmd.performPrefixedCommand(src,"clear @s");
                cmd.performPrefixedCommand(src,"give @s iron_ingot 7");
                p.addEffect(new MobEffectInstance(MobEffects.LUCK,1600,1));
                cmd.performPrefixedCommand(src,"trigger training");
            }
            case 70->cmd.performPrefixedCommand(src,"trigger al_pick set 1");
            case 80->{
                check(p.getTags().contains("al_t1"),"team join");
                cmd.performPrefixedCommand(src,"trigger al_pick set 5");
            }
            case 95->{
                check(!p.getTags().contains("al_t1"),"team leave");
                check(g!=null && Training.allowed(p),"real welcome to training");
                var h=top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().get("odm_gear");
                check(h!=null && h.getStacks().getSlots()==1,"training movement slot");
                var sl=h.getStacks();var initial=sl.getStackInSlot(0).copy();int bag=count(p,"arcanegrapple:grapple");
                try{
                    sl.setStackInSlot(0,ItemStack.EMPTY);
                    check(g.armory.equipMovement()&&g.armory.equipMovement(),"repeat trial equip succeeds");
                    var trial=sl.getStackInSlot(0);
                    check(trial.getCount()==1&&Training.loan(trial)&&p.getUUID().equals(trial.getTag().getUUID(Training.LOAN)),"one owner tagged trial");
                    check(count(p,"arcanegrapple:grapple")==bag,"trial occupies no inventory slot");
                    Armory.clearJewels(p,false);
                    check(Training.loan(sl.getStackInSlot(0)),"normal jewel presets preserve ODM");
                    Training.reclaim(p,true);
                    check(sl.getStackInSlot(0).isEmpty(),"trial reclaimed from dedicated slot");
                    var real=new ItemStack(Armory.item("arcanegrapple:grapple"));
                    real.getOrCreateTag().putString("odmQaSentinel","retain exact original");
                    sl.setStackInSlot(0,real);
                    check(g.armory.equipMovement(),"may use already equipped original");
                    Training.reclaim(p,true);
                    check(ItemStack.matches(real,sl.getStackInSlot(0))&&!Training.loan(sl.getStackInSlot(0)),"real equipment and NBT preserved");
                    int oldMode=g.games.mode;try{g.games.mode=0;check(!Training.odmAllowed(p),"no skipping ordinary parkour");g.games.mode=2;check(Training.odmAllowed(p),"double hook course enabled");}finally{g.games.mode=oldMode;}
                }finally{sl.setStackInSlot(0,initial);}
                Training.request(p,11);
            }
            case 135->{
                check(p.containerMenu instanceof Panel,"panel");
                p.containerMenu.clicked(13,0,ClickType.PICKUP,p);
                check(p.getTags().contains("al_ready"),"ready");
                Bridge.action(p,1);check(!p.getTags().contains("al_ready"),"unready");
                var w=p.serverLevel();
                var pos=p.blockPosition().below();
                check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.level.BlockEvent.BreakEvent(w,pos,w.getBlockState(pos),p)),"block break");
                check(Guard.blocked(new ItemStack(Items.LAVA_BUCKET)),"lava");
                p.addEffect(new MobEffectInstance(MobEffects.POISON,200));check(!p.hasEffect(MobEffects.POISON),"no poison");
                var shot=new Arrow(w,p);
                shot.setNoGravity(true);w.addFreshEntity(shot);
                check(g.shots.contains(shot),"projectile track");
                g.sweep();check(shot.isRemoved(),"sweep");
                int accepted=0;
                for(int i=0;i<35;i++)if(w.addFreshEntity(new Arrow(w,p)))accepted++;
                check(accepted>0 && accepted<=24,"burst "+accepted);
                g.sweep();
                for(int i=0;i<16;i++){
                    var fp=net.minecraftforge.common.util.FakePlayerFactory.get(w,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"TrainBot"+i));
                    var bot=Training.enter(fp);guests.add(bot);
                    if(i<8)bot.deploy(i%2==0?5:3,i/4);
                }
                check(Training.sessions.size()==17,"17 sessions");
                check(guests.stream().mapToInt(a->a.targets.size()).sum()==16,"16 dummies");
                check(guests.stream().filter(a->a.pad>=0).map(a->a.pad).distinct().count()==8,"8 reserved pads");
                var target=guests.get(0).targets.get(0).mob();
                target.hurt(p.damageSources().playerAttack(p),4);
                check(guests.get(0).meter.hits==0,"foreign dummy isolated");
            }
            case 270->{
                Arrays.sort(times);
                System.out.println("HANDOFF PERF 16 bots, 100 server ticks, Practice.tick median_us="+times[50]/1000+" p95_us="+times[94]/1000+" max_us="+times[99]/1000);
                guests.get(15).arena.invite=guests.get(0);
                for(var a:guests)Training.leave(a.player);
                check(guests.stream().allMatch(a->a.issued.isEmpty()&&a.shots.isEmpty()&&a.arena.invite==null&&a.player.getInventory().items.stream().noneMatch(Training::loan)),"16 player loan and invite cleanup");
                check(Training.sessions.size()==1 && guests.stream().allMatch(a->a.targets.isEmpty()&&a.rangeChunks.isEmpty()),"bot cleanup");
                guests.clear();
                p.removeEffect(MobEffects.LUCK);
                p.getAbilities().mayfly=true;p.getAbilities().flying=true;
                original=g;g.select("warrior");g.games.begin(7);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,900,1));
                Bridge.action(p,1);
                check(!p.getTags().contains("al_ready"),"no lobby action in game");
                cmd.performPrefixedCommand(src,"function alba:act4");
                cmd.performPrefixedCommand(src,"pvpbattle lobby start");
                check(Bridge.score(srv,"#state")==1,"countdown");
            }
            case 290->{
                check(!Training.inside(p)&&g==null && original.targets.isEmpty() && !original.games.active(),"staged in hall");
                check(!p.getAbilities().mayfly&&!p.getAbilities().flying,"flight restored");
                var luck=p.getEffect(MobEffects.LUCK);
                check(luck!=null&&luck.getAmplifier()==1&&luck.getDuration()<1450&&luck.getDuration()>1200,"removed effect restored after elapsed time");
                check(!ClassSkillsAPI.hasOverride(p,Practice.ID)&&!p.hasEffect(MobEffects.DAMAGE_BOOST),"skills and buffs cleared");
                check(b.countItem(Items.IRON_INGOT)==7&&b.countItem(Items.NETHER_STAR)==0&&b.countItem(Items.BOW)==0,"selective cleanup");
            }
            case 320->cmd.performPrefixedCommand(src,"function alba:act4");
            case 350->{
                check(Bridge.score(srv,"#state")==0 && g!=null && Training.inside(p),"cancel return");
                Bridge.action(p,1);Bridge.action(p,2);
                check(Bridge.score(srv,"#state")==1,"host start");
            }
            case 490->{
                check(Bridge.score(srv,"#state")==2 && !Training.inside(p)&&g==null,"real launch");
                var handler=top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().get("odm_gear");
                check(handler!=null && handler.getStacks().getSlots()==1,"dedicated ODM slot exists");
                var gear=handler.getStacks().getStackInSlot(0);
                check(gear.is(Armory.item("arcanegrapple:grapple")) && !Training.loan(gear) && gear.getCount()==1,"official dual hook equipped");
                check(count(p,"arcanegrapple:grapple")==0,"zero starter hotbar / inventory hooks");
                check(count(p,"pvploot:treasure_compass")==1 && count(p,"pvploot:player_compass")==0,"single recon compass; no legacy player compass");
                check(b.countItem(Items.NETHER_STAR)==0&&b.countItem(Items.IRON_INGOT)==0,"battle inventory reset");
            }
            case 545->cmd.performPrefixedCommand(src,"pvpbattle end force");
            case 590->{
                check(Bridge.score(srv,"#state")==0&&Training.inside(p)&&g!=null,"post match return");
                check(b.countItem(Items.NETHER_STAR)==1&&!p.getTags().contains("al_ready"),"clean next round");
                Training.request(p,11);
            }
            case 625->{System.out.println("HANDOFF SUCCESS");done=true;}
        }
    }
}
