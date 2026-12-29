package pvp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import java.io.File;
import java.util.UUID;
import com.mojang.authlib.GameProfile;

@Mod.EventBusSubscriber(modid="qinggong",value=Dist.CLIENT)
public final class AirJumpQa {
    static final org.slf4j.Logger L=com.mojang.logging.LogUtils.getLogger();
    static volatile boolean armed,done,respawnRequested,respawnSent;
    static volatile int press,handled,shot;
    static int release,grace,stage,wait,checks,age;
    static boolean started; static ServerPlayer deathPlayer;
    static final boolean KING=Boolean.getBoolean("airqa.king");
    static void check(String text,boolean ok){if(!ok)throw new AssertionError(text);L.info("AIRQA_PASS {} {}",++checks,text);}
    static void eq(String label,float actual,float expected){check(label+" actual="+actual+" expected="+expected, Math.abs(actual-expected)<.08f);}
    static ServerPlayerPatch patch(ServerPlayer p){return EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);}
    static void stamina(ServerPlayer p,float n){patch(p).setStamina(n);patch(p).resetActionTick();eq("setup stamina",patch(p).getStamina(),n);}
    static void air(ServerPlayer p){p.teleportTo(p.serverLevel(),.5,102,.5,0,0);p.setOnGround(false);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);}
    static void ground(ServerPlayer p){p.teleportTo(p.serverLevel(),.5,81,.5,0,0);p.setOnGround(true);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);}
    static void next(){stage++;wait=0;}
    static void input(){press++;}
    static boolean ready(){return wait>=8 && handled==press;}
    static void item(ServerPlayer p,String id){
        var a=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id));check("registered "+id,a!=null&&a!=Items.AIR);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(a));
        p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);
    }
    static void toggle(ServerPlayer p){p.gameMode.useItem(p,p.level(),p.getMainHandItem(),InteractionHand.MAIN_HAND);}
    static void clear(ServerPlayer p){p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);p.removeTag(Qinggong.BASIC);p.removeTag(Qinggong.BOOST);p.removeTag(Qinggong.THIRD);Qinggong.resetAir(p);ground(p);}
    static void setupWater(ServerPlayer p){
        clear(p);p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(QinggongItems.EAGLE_CHESTPLATE.get()));
        for(int y=81;y<=83;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(0,y,0),Blocks.WATER.defaultBlockState());
        p.teleportTo(p.serverLevel(),.5,81.45,.5,0,0);p.setOnGround(false);
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!Boolean.getBoolean("airqa"))return;
        var mc=Minecraft.getInstance();
        if(done){if(++grace==10)mc.stop();return;}
        if(respawnRequested && !respawnSent && mc.player!=null && mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen){ mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN)); respawnSent=true; }
        if(mc.player==null||mc.getSingleplayerServer()==null||mc.screen!=null||mc.getOverlay()!=null||!"VfxTester".equals(mc.player.getScoreboardName()))return;
        if(System.getProperty("taotie.vfx.capture","").isBlank()||!mc.gameDirectory.getAbsolutePath().replace((char)92,'/').contains("/tools/vfx/.work/vfx_client_v2/runs/qa-"))return;
        armed=true;
        if(release>0&&--release==0){
            mc.options.keyJump.setDown(false);
            MinecraftForge.EVENT_BUS.post(new InputEvent.Key(mc.options.keyJump.getKey().getValue(),0,0,0));
        }
        if(handled!=press&&release==0){
            var k=mc.options.keyJump;
                        try{
                L.info("AIRQA_INPUT {} ground={} y={} joker={} spider={}",press,mc.player.onGround(),mc.player.getY(),
                    Class.forName("pvp.joker.client.ClientAbilityState").getMethod("localTransformed").invoke(null),
                    Class.forName("pvp.spiderman.client.ClientAbilityState").getMethod("localTransformed").invoke(null));
            }catch(Exception x){L.warn("AIRQA input reflect",x);}
            k.setDown(true);
            MinecraftForge.EVENT_BUS.post(new InputEvent.Key(k.getKey().getValue(),0,1,0));
            release=3;
            handled=press;
        }
        if(shot>0){
            try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                image.writeToFile(new File(System.getProperty("taotie.vfx.capture"),"airjump-"+shot+".png"));
            }catch(Exception x){L.error("AIRQA screenshot",x);}
            shot=0;
        }
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!armed||done||!e.getServer().isSingleplayer()||e.getServer().getPlayerCount()!=1)return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        if(!"VfxTester".equals(p.getScoreboardName()))return;
        try {
            if(!started){started=true;p.setGameMode(GameType.SURVIVAL);p.setInvulnerable(true);
                for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,80,z),Blocks.STONE.defaultBlockState());
                p.serverLevel().setDayTime(6000);clear(p);patch(p).toVanillaMode(true);}
            if(++age>1500)throw new AssertionError("timeout stage "+stage+" wait "+wait);
            wait++;
            switch(stage){
                case 0->{if(wait<10)return;check("ordinary grounded",p.onGround());stamina(p,4);check("ground cannot consume air budget",!Qinggong.trySpendExtraJump(p,1));eq("ground guard did not spend",patch(p).getStamina(),4);input();next();}
                case 1->{if(!ready())return;eq("ordinary ground jump free",patch(p).getStamina(),4);check("ground jump moved",p.getY()>81);input();next();}
                case 2->{if(!ready())return;eq("unqualified air jump free/no launch",patch(p).getStamina(),4);check("unqualified used zero",Qinggong.used(p)==0);clear(p);p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(QinggongItems.EAGLE_CHESTPLATE.get()));air(p);next();}
                case 3->{if(wait<8)return;stamina(p,4);check("eagle airborne",!p.onGround());p.getAbilities().flying=true;check("creative flight state denied",!Qinggong.trySpendExtraJump(p,1));p.getAbilities().flying=false;check("air cannot spoof free enhanced ground jump",!Qinggong.tryStartGroundJump(p));eq("flight/ground guards no cost",patch(p).getStamina(),4);input();next();}
                case 4->{if(!ready())return;eq("Eagle exactly four consumed",patch(p).getStamina(),0);check("Eagle used one",Qinggong.used(p)==1);check("Eagle moved upward y="+p.getY(),p.getY()>101);shot=1;stamina(p,4);input();next();}
                case 5->{if(!ready())return;eq("Eagle second extra blocked",patch(p).getStamina(),4);check("one only",Qinggong.used(p)==1);
                    MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));check("logout midair budget retained",Qinggong.used(p)==1);
                    clear(p);p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(QinggongItems.EAGLE_CHESTPLATE.get()));patch(p).toEpicFightMode(true);air(p);next();}
                case 6->{if(wait<8)return;stamina(p,3.9f);input();next();}
                case 7->{if(!ready())return;eq("Eagle battle under four unchanged",patch(p).getStamina(),3.9f);check("no movement authorization below four",Qinggong.used(p)==0);stamina(p,4);input();next();}
                case 8->{if(!ready())return;eq("Eagle battle four",patch(p).getStamina(),0);check("battle launch",Qinggong.used(p)==1);clear(p);p.addTag(Qinggong.BASIC);p.addTag(Qinggong.THIRD);p.addTag(Qinggong.BOOST);air(p);next();}
                case 9->{if(wait<8)return;stamina(p,8);input();next();}
                case 10->{if(!ready())return;eq("legacy grant first",patch(p).getStamina(),4);check("legacy first",Qinggong.used(p)==1);input();next();}
                case 11->{if(!ready())return;eq("legacy grant second",patch(p).getStamina(),0);check("legacy two",Qinggong.used(p)==2);stamina(p,4);input();next();}
                case 12->{if(!ready())return;eq("legacy third denied",patch(p).getStamina(),4);check("two cap",Qinggong.used(p)==2);
                    var other=FakePlayerFactory.get(p.serverLevel(),new GameProfile(UUID.randomUUID(),"AirQaSecond"));check("independent UUID air budget",Qinggong.used(other)==0);
                    clear(p);patch(p).toVanillaMode(true);item(p,"joker:transformer");next();}
                case 13->{if(wait<12)return;stamina(p,4);input();next();}
                case 14->{if(!ready())return;eq("Joker ground enhanced jump free",patch(p).getStamina(),4);check("Joker rose above regular floor y="+p.getY()+" blocked="+Qinggong.blocked(p)+" stamp="+p.getPersistentData().getLong("qinggong:air_next"),p.getY()>82.5);check("no free ground-intent replay in air",!Qinggong.tryStartGroundJump(p));input();next();}
                case 15->{if(!ready())return;eq("Joker air four",patch(p).getStamina(),0);check("Joker one additional",Qinggong.used(p)==1);stamina(p,4);input();next();}
                case 16->{if(!ready())return;eq("Joker extra cap",patch(p).getStamina(),4);toggle(p);clear(p);item(p,"spiderman:transform_item");next();}
                case 17->{if(wait<12)return;stamina(p,4);input();next();}
                case 18->{if(!ready())return;eq("Spider ground enhanced free",patch(p).getStamina(),4);check("Spider rose y="+p.getY()+" blocked="+Qinggong.blocked(p)+" stamp="+p.getPersistentData().getLong("qinggong:air_next"),p.getY()>82.5);check("no free ground-intent replay in air",!Qinggong.tryStartGroundJump(p));input();next();}
                case 19->{if(!ready())return;eq("Spider air four",patch(p).getStamina(),0);check("Spider additional used",Qinggong.used(p)==1);stamina(p,4);input();next();}
                case 20->{if(!ready())return;eq("Spider extra cap",patch(p).getStamina(),4);toggle(p);clear(p);if(!KING){setupWater(p);stage=27;wait=0;return;}
                    check("King on command",p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),"eclipseking on")==1);next();}
                case 21->{if(wait<15)return;check("real King permission",Qinggong.KingLink.active(p));air(p);next();}
                case 22->{if(wait<8)return;stamina(p,8);input();next();}
                case 23->{if(!ready())return;eq("King first",patch(p).getStamina(),4);check("King first used",Qinggong.used(p)==1);input();next();}
                case 24->{if(!ready())return;eq("King second",patch(p).getStamina(),0);check("King second used",Qinggong.used(p)==2);shot=2;stamina(p,4);input();next();}
                case 25->{if(!ready())return;eq("King third denied",patch(p).getStamina(),4);check("King cap",Qinggong.used(p)==2);check("King off command",p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),"eclipseking off")==1);input();next();}
                case 26->{if(!ready())return;eq("King off cannot launch",patch(p).getStamina(),4);check("King revoked",!Qinggong.KingLink.active(p));setupWater(p);next();}
                case 27->{if(wait<10)return;check("real water volume",p.isInWaterOrBubble());stamina(p,4);check("water entry-point guard",!Qinggong.trySpendExtraJump(p,1));input();next();}
                case 28->{if(!ready())return;eq("water no stamina consumed",patch(p).getStamina(),4);check("water no air authorization",Qinggong.used(p)==0);
                    for(int y=81;y<=83;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(0,y,0),Blocks.AIR.defaultBlockState());air(p);next();}
                case 29->{if(wait<8)return;stamina(p,4);input();next();}
                case 30->{if(!ready())return;eq("fresh jump before death",patch(p).getStamina(),0);check("one stored before death",Qinggong.used(p)==1);
                    deathPlayer=p;respawnRequested=true;p.setInvulnerable(false);p.kill();next();}
                case 31->{if(!respawnSent||p==deathPlayer||!p.isAlive())return;check("actual replacement player respawned",p.getUUID().equals(deathPlayer.getUUID()));check("death resets stored air budget",Qinggong.used(p)==0);done=true;L.info("AIRQA_COMPLETE {}",checks);}
            }
        }catch(Throwable ex){L.error("AIRQA_FAILED stage {} wait {}",stage,wait,ex);done=true;}
    }
}