package pvp.training;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.tacz.guns.api.item.IGun;

@Mod.EventBusSubscriber(modid="aureliatraining",value=Dist.CLIENT)
public final class ShelfQa {
    static final org.slf4j.Logger L=com.mojang.logging.LogUtils.getLogger();
    static volatile boolean armed; static volatile boolean end; static volatile int client,ack;
    static int n,step,delay,guard,checks,grace; static ItemStack personal;
    static void check(String msg,boolean ok){if(!ok)throw new IllegalStateException(msg);L.info("SHELF_CHECK {} {}",++checks,msg);}
    static int count(ServerPlayer p){return (int)p.getInventory().items.stream().filter(a->TrialShelf.owned(p,a)).count();}
    static ItemStack loan(ServerPlayer p){return p.getInventory().items.stream().filter(a->TrialShelf.owned(p,a)).findFirst().orElse(ItemStack.EMPTY);}
    static void click(ServerPlayer p,int slot){p.containerMenu.clicked(slot,0,ClickType.PICKUP,p);}
    static boolean page(ServerPlayer p,int index){return p.containerMenu instanceof Panel pane && pane.page==index;}
    @SubscribeEvent public static void c(TickEvent.ClientTickEvent e){
       if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("aurelia.training.shelfqa"))return;
       var mc=Minecraft.getInstance();
       if(end){if(++grace==10)mc.stop();return;}
       if(mc.player==null||mc.gameMode==null||mc.getSingleplayerServer()==null||!"VfxTester".equals(mc.player.getScoreboardName()))return;
       String dir=mc.gameDirectory.getAbsolutePath().replace((char)92,'/').toLowerCase(java.util.Locale.ROOT);
       if(!dir.contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")||System.getProperty("taotie.vfx.capture","").isBlank())return;
       armed=true;try{if(RangeQa.client(mc))return;}catch(Exception|LinkageError ex){L.error("SHELF_FAIL refit",ex);end=true;return;}if(client==ack || mc.screen==null || !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen))return;
       var title=mc.screen.getTitle().getString();try{
           if(client==1&&title.contains("训练控制台")){mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,13,0,ClickType.PICKUP,mc.player);ack=1;}
           if(client==2&&title.contains("皇家武库")){mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,39,0,ClickType.PICKUP,mc.player);ack=2;}
           if(client==3&&title.contains("靶场装备")){
               if(++delay<12)return;
               try(var frame=net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())){frame.writeToFile(new java.io.File(System.getProperty("taotie.vfx.capture"),"training-shelf.png"));}
               mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,10,0,ClickType.PICKUP,mc.player);ack=3;
           }
       }catch(Exception ex){L.error("SHELF_FAIL client",ex);end=true;}
    }
    @SubscribeEvent public static void s(TickEvent.ServerTickEvent e){
       if(!armed||end||e.phase!=TickEvent.Phase.END)return;
       var serv=e.getServer();if(!serv.isSingleplayer()||serv.getPlayerList().getPlayerCount()!=1)return;
       var p=serv.getPlayerList().getPlayers().get(0);if(!"VfxTester".equals(p.getScoreboardName()))return;
       try{
       if(++n>1500)throw new IllegalStateException("timeout stage "+step+" client="+ack+" menu="+p.containerMenu);
       if(n<12||n%3!=0)return;
       if(step>=40){RangeQa.server(p);return;}switch(step){
       case 0 -> {
            var lv=serv.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(Training.DIM)));
            check("QA synthetic dimension loaded",lv!=null);
            var source=serv.createCommandSourceStack().withSuppressedOutput();
            serv.getCommands().performPrefixedCommand(source,"scoreboard objectives add alba dummy");
            serv.getCommands().performPrefixedCommand(source,"scoreboard players set #state alba 0");
            serv.getCommands().performPrefixedCommand(source,"gamerule keepInventory true");
            for(int x=0;x<3;x++)for(int z=0;z<3;z++)lv.setBlockAndUpdate(new BlockPos(x,81,z),Blocks.SMOOTH_STONE.defaultBlockState());
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.teleportTo(lv,1.5,82,1.5,180,0);step++;
       }
       case 1 -> {
            var own=TrialShelf.Guns.make(9);check("sample personal M700 exists",!own.isEmpty());own.getOrCreateTag().putString("UserEngraving","past");personal=own.copy();p.getInventory().setItem(8,own);
            check("ordinary /train command",serv.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"train")==1);
            client=1;step++;
       }
       case 2 -> {if(!page(p,2)||ack!=1)return;check("physical client home->armory",true);client=2;step++;}
       case 3 -> {if(!page(p,20)||ack!=2)return;var panel=(Panel)p.containerMenu;
            for(int i=0;i<TrialShelf.IDS.length;i++){int slot=10+i/7*9+i%7;var a=panel.getSlot(slot).getItem();var g=IGun.getIGunOrNull(a);
            check("installed gun runtime "+TrialShelf.IDS[i],g!=null&&g.getGunId(a).toString().equals("tacz:"+TrialShelf.IDS[i])&&g.useDummyAmmo(a)&&g.getDummyAmmoAmount(a)>0&&g.hasAttachmentLock(a));}
            client=3;step++;}
       case 4 -> {if(ack!=3||count(p)!=1)return;
           var a=loan(p);var g=IGun.getIGunOrNull(a);check("physical client issued selected variant",g.getGunId(a).getPath().equals("glock_17"));
           g.dropAllAmmo(p,a);
           check("unload did not materialize a physical ammo stack",p.getInventory().items.stream().noneMatch(z->net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(z.getItem()).toString().equals("tacz:ammo")));
           click(p,10);check("reborrow exactly once",count(p)==1);click(p,21);
           a=loan(p);g=IGun.getIGunOrNull(a);check("switch by actual variant id",count(p)==1&&g.getGunId(a).getPath().equals("m700"));
           check("personal matching gun preserved",ItemStack.matches(p.getInventory().getItem(8),personal));
           RangeQa.begin(p,a);}
       case 5 -> {if(!page(p,2))return;click(p,12);step++;}
       case 6 -> {if(!page(p,13))return;click(p,28);check("trial iron helmet acquired",p.getInventory().items.stream().anyMatch(a->a.is(Items.IRON_HELMET)&&Training.loan(a)));click(p,49);step++;}
       case 7 -> {if(!page(p,2))return;click(p,34);step++;}
       case 8 -> {if(!page(p,19))return;var panel=(Panel)p.containerMenu;for(int slot:TrialShelf.SNACK_SLOTS)check("edible formal pack food "+slot,panel.getSlot(slot).getItem().isEdible());
            click(p,36);check("food borrowed two",p.getInventory().items.stream().anyMatch(a->Training.loan(a)&&a.getCount()==2&&a.is(Armory.item("farmersdelight:apple_pie_slice"))));click(p,49);step++;}
       case 9 -> {if(!page(p,2))return;click(p,41);step++;}
       case 10 -> {if(!page(p,21))return;var panel=(Panel)p.containerMenu;for(int i=0;i<5;i++)check("battle scroll "+i+" read only",panel.buttons[11+i]==null&&!panel.getSlot(11+i).getItem().isEmpty());click(p,47);
            check("reclaim retains original inventory, removes trials",count(p)==0&&p.getInventory().items.stream().noneMatch(a->Training.loan(a)&&!a.is(Items.NETHER_STAR))&&ItemStack.matches(p.getInventory().getItem(8),personal));
            var s=Training.sessions.get(p.getUUID());s.select("mage");check("mage usable",s.role.equals("mage"));check("issue before class switch",TrialShelf.Guns.issue(s,0));s.select("archer");check("switch clears range loan",s.role.equals("archer")&&count(p)==0);check("reissue",TrialShelf.Guns.issue(s,3));
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,who)->net.minecraft.world.inventory.ChestMenu.threeRows(id,inv,new net.minecraft.world.SimpleContainer(27)),net.minecraft.network.chat.Component.literal("QA")));
            check("external inventory event removes loan",count(p)==0&&ItemStack.matches(p.getInventory().getItem(8),personal));p.closeContainer();
            check("issue before logout event",TrialShelf.Guns.issue(s,4));MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));check("logout listener removes loans",count(p)==0&&!Training.sessions.containsKey(p.getUUID()));
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));check("login kept same private original",ItemStack.matches(p.getInventory().getItem(8),personal));step++;}
       case 11 -> {var s=Training.sessions.get(p.getUUID());if(s==null)return;
           check("loan for death drop",TrialShelf.Guns.issue(s,0));var drop=new net.minecraft.world.entity.item.ItemEntity(p.level(),1,82,1,loan(p).copy());
           check("loaned item cannot spawn as drop",!p.serverLevel().addFreshEntity(drop));
           var ev=new net.minecraftforge.event.entity.living.LivingDeathEvent(p,p.damageSources().generic());MinecraftForge.EVENT_BUS.post(ev);check("expected arena protection cancels death",ev.isCanceled()&&count(p)==1);
           p.closeContainer();var menu=p.inventoryMenu;
           var stash=loan(p).copy();int source=p.getInventory().items.indexOf(loan(p));p.getInventory().setItem(source,ItemStack.EMPTY);
           menu.setCarried(stash);menu.clicked(1,0,ClickType.PICKUP,p);
           check("vanilla 2x2 cannot accept trial via mouse",menu.getSlot(1).getItem().isEmpty()&&TrialShelf.owned(p,menu.getCarried()));menu.setCarried(ItemStack.EMPTY);p.getInventory().setItem(1,stash);
           menu.clicked(1,1,ClickType.SWAP,p);
           check("vanilla 2x2 cannot accept trial via number key",menu.getSlot(1).getItem().isEmpty()&&TrialShelf.owned(p,p.getInventory().getItem(1)));
           p.getInventory().setItem(3,new ItemStack(Items.BUNDLE));menu.setCarried(p.getInventory().getItem(1));p.getInventory().setItem(1,ItemStack.EMPTY);
           menu.clicked(39,1,ClickType.PICKUP,p);check("bundle cannot stash trial gun",TrialShelf.owned(p,menu.getCarried())&&!p.getInventory().getItem(3).hasTag());
           p.getInventory().setItem(1,menu.getCarried());menu.setCarried(ItemStack.EMPTY);
           p.getInventory().setItem(4,new ItemStack(Items.OAK_LOG));menu.clicked(1,4,ClickType.SWAP,p);
           check("ordinary crafting unrelated items unaffected",menu.getSlot(1).getItem().is(Items.OAK_LOG));menu.clicked(1,4,ClickType.SWAP,p);
           TrialShelf.clear(p);
           if(net.minecraftforge.fml.ModList.get().isLoaded("eclipseking")){
             int go=serv.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),"eclipseking on");
             check("existing isolated administrator King trial works from arena",go==1&&"eclipseking".equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(p.getMainHandItem().getItem()).getNamespace()));
             check("native King off restores same original",serv.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"eclipseking off")==1&&ItemStack.matches(p.getInventory().getItem(8),personal));
           }
           check("issue after native King restore",TrialShelf.Guns.issue(s,0));
           p.teleportTo(serv.overworld(),0.5,81,0.5,0,0);step++;}
       case 12 -> {check("actual dimension exit removed all loans",count(p)==0&&p.getInventory().items.stream().noneMatch(Training::loan));check("private item retained after exit",ItemStack.matches(p.getInventory().getItem(8),personal));
           check("outside training /train refused",serv.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"train")==0);
           p.kill();step++;}
       case 13 -> {if(!p.isDeadOrDying()){throw new IllegalStateException("actual death did not happen");}
           var after=serv.getPlayerList().respawn(p,false);
           check("actual respawn outside arena cloned no loan and retained proper original",after!=p&&after.getInventory().items.stream().noneMatch(Training::loan)&&ItemStack.matches(after.getInventory().getItem(8),personal));
           L.info("SHELF_PASS checks={} real client /train, actual outside death and respawn; logout/login are Forge listener injections, not physical reconnect",checks);end=true;}
       }
       }catch(Exception|LinkageError ex){L.error("SHELF_FAIL stage="+step,ex);end=true;}
    }
}
