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
public final class ArmoryQA {
    static volatile int step;
    static volatile boolean done,enabled;
    static int last;
    static Practice original;
    static Object liveState;
    static Map<?,?> states(String name){
        try {
            var f=Class.forName("pvp.aureliacurios.CurioCombatHandler").getDeclaredField(name);
            f.setAccessible(true);
            return (Map<?,?>)f.get(null);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    static void catalog(){
        var keys=new HashSet<>(List.of(Panel.KIT));
        Collections.addAll(keys,Armory.DEVICES);
        Collections.addAll(keys,Armory.FOOD);
        Collections.addAll(keys,Armory.FUN);
        Collections.addAll(keys,Armory.GLOVE,Armory.MINI,"zulan_titan:zulan_reactor_core","captainamerica:shield","qinggong:eagle_chestplate");
        keys.remove("-");
        for(int i=0;i<20;i++)keys.add(Armory.gem(i));
        for(int i=0;i<6;i++)keys.add(Armory.stone(i));
        var missing=keys.stream().filter(k->Armory.icon(k,Items.AIR)==Items.AIR).toList();
        check(missing.isEmpty(),"registered items "+keys.size()+" missing "+missing);
    }
    static ItemStack originalRing;
    static ItemStack ring(ServerPlayer p){return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().get("ring").getStacks().getStackInSlot(0);}
    static final List<Practice> guests=new ArrayList<>();
    static long[] times=new long[100];
    static void check(boolean ok,String name){
        System.out.println("ARMORY "+(ok?"OK ":"FAIL ")+name);
        if(!ok)throw new AssertionError(name);
    }
    static int count(ServerPlayer p,String id){return p.getInventory().countItem(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id)));}
    @SubscribeEvent public static void frame(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END||mc.player==null||mc.getSingleplayerServer()==null)return;
        if(!mc.gameDirectory.toPath().toAbsolutePath().normalize().toString().replace((char)92,(char)47).matches(".*/tools/vfx/[.]work/armory[0-9]+/client") || !"VfxTester".equals(mc.player.getScoreboardName()))return;
        enabled=true;
        int t=step;
        if(t>65&&t<390&&mc.screen!=null)org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),120,90);
        if(done){mc.stop();return;}
        for(int n:new int[]{91,120,157,190,222,259,289,323,350,384}){
            if(t>=n && last<n){Screenshot.grab(mc.gameDirectory,"armory"+n+".png",mc.getMainRenderTarget(),c->{});last=n;}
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

        if(t==45){
            cmd.performPrefixedCommand(src,"gamemode adventure @s");
            cmd.performPrefixedCommand(src,"clear @s");
            cmd.performPrefixedCommand(src,"give @s iron_ingot 7");
            catalog();
            liveState=states("STATES").get(p.getUUID());
            cmd.performPrefixedCommand(src,"function alba:act7");
        }
        if(t<65)return;
        if(t==65){check(g!=null,"hall seven");Training.request(p,2);}
        var a=g==null?null:g.armory;
        if(t==95){
            var menu=(Panel)p.containerMenu;
            for(int i=0;i<8;i++){
                var stack=menu.getSlot(10+i%4*2+i/4*18).getItem();
                check(!stack.isEmpty(),"category "+i+" "+stack);
            }
            menu.clicked(14,0,ClickType.PICKUP,p);
        }
        if(t==103){
            check(((Panel)p.containerMenu).page==14,"jewel page");
            check(states("PRACTICE").containsKey(p.getUUID())&&liveState!=null&&states("STATES").get(p.getUUID())==liveState,"curio state isolated");
            originalRing=ring(p).copy();
            for(int i=0;i<20;i++){a.equip(i,true);check(a.worn(i),"wear "+i);}
            a.apply(Armory.SETS[0]);
            ((Panel)p.containerMenu).paint();
            ((Panel)p.containerMenu).buttons[43].run();
            Armory.clearJewels(p);
            check(ItemStack.matches(originalRing,ring(p)),"original ring restored");
            ((Panel)p.containerMenu).buttons[44].run();
            check(a.worn(0)&&a.worn(16)&&!a.worn(1),"saved preset");
        }
        if(t>=129&&t<369&&(t-129)%34==0)Training.request(p,new int[]{15,16,17,18,19,12,13,2}[(t-129)/34]);
        if(t==392){p.closeContainer();b.armor.set(0,new ItemStack(Items.IRON_BOOTS));g.select("warrior");Armory.clearJewels(p);}
        if(t>=400&&t<670){
            int k=(t-400)/30;
            if(t%30==10)a.transform(k);
            if(t%30==0){
                System.out.println("ARMORY FORM "+k+" "+b.armor+" "+p.getMainHandItem()+" "+ClassSkillsAPI.hasOverride(p,Armory.overrideId(k)));
                check(ClassSkillsAPI.hasOverride(p,Armory.overrideId(k)),"native skills "+k);
                a.stop();
                check(b.armor.get(0).is(Items.IRON_BOOTS),"original boots "+k);
                check(ClassSkillsAPI.hasOverride(p,Practice.ID),"resume "+k);
            }
        }
        if(t==671){
            for(int i=0;i<6;i++)a.borrow(Armory.stone(i),1);
            a.borrow(Armory.GLOVE,1);
            select(p,Armory.GLOVE);
            p.getMainHandItem().use(p.serverLevel(),p,net.minecraft.world.InteractionHand.MAIN_HAND);
            check(a.snapAt>g.time(),"private snap");
        }
        if(t==690){
            a.borrow(Armory.MINI,1);select(p,Armory.MINI);
            p.getMainHandItem().use(p.serverLevel(),p,net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        if(t==701){
            check(a.mini!=null&&a.mini.isAlive(),"mini summoned");
            var mini=a.mini;
            Training.reclaim(p,true);
            check(mini.isRemoved()&&a.mini==null&&g.shots.isEmpty(),"return recalls mini and shots");
            check(!states("PRACTICE").containsKey(p.getUUID()),"return releases practice cooldowns");
            a.apply(Armory.SETS[2]);a.transform(5);
            original=g;
        }
        if(t==733){
            if(!p.getTags().contains("al_ready"))cmd.performPrefixedCommand(src,"function alba:act4");
            cmd.performPrefixedCommand(src,"pvpbattle lobby start");
            check(Bridge.score(srv,"#state")==1,"real lobby countdown");
        }
        if(t==753){
            check(!Training.inside(p),"staged in hall");
            check(original.armory.form<0&&!original.armory.worn(2)&&!Training.sessions.containsKey(p.getUUID()),"round cleanup");
            check(b.items.stream().noneMatch(Training::loan)&&b.armor.get(0).is(Items.IRON_BOOTS)&&ItemStack.matches(originalRing,ring(p))&&b.countItem(Items.IRON_INGOT)==7,"inventory retained");
            check(!states("PRACTICE").containsKey(p.getUUID())&&states("STATES").get(p.getUUID())==liveState,"match cooldowns retained");
            System.out.println("ARMORY COMPLETE");done=true;
        }
    }
    static void select(ServerPlayer p,String name){
        var b=p.getInventory();
        for(int i=0;i<36;i++)if(b.getItem(i).is(Armory.item(name))){
            if(i<9)b.selected=i;else b.pickSlot(i);return;
        }
        throw new AssertionError(name);
    }
}
