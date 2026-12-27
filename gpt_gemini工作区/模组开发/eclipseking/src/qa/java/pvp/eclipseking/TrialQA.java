package pvp.eclipseking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.nbt.ListTag;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.world.level.GameType;
import java.io.File;

@Mod.EventBusSubscriber(modid="eclipseking",value=Dist.CLIENT)
public class TrialQA {
    static volatile int tick;
    static volatile boolean failed, captured, synced;
    static ListTag original;
    static double armor,baseHp;
    static boolean rings;
    static void require(boolean ok,String what) {
        if(!ok) throw new AssertionError(what);
        System.out.println("TRIAL PASS "+what);
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent e) {
        if(Boolean.getBoolean("king.crown") || Boolean.getBoolean("king.raid") || Boolean.getBoolean("king.model") || e.phase!=TickEvent.Phase.END || failed || System.getProperty("taotie.vfx.capture")==null
            || !e.getServer().isSingleplayer() || e.getServer().getPlayerCount()!=1) return;
        var p=e.getServer().getPlayerList().getPlayers().get(0);
        int n=++tick;
        try {
            var inv=p.getInventory();
            if(n==45) {
                p.setGameMode(GameType.SURVIVAL);
                p.setInvulnerable(true);
                inv.clearContent();
                inv.selected=2;
                inv.setItem(2,new ItemStack(Items.GOLDEN_APPLE,13));
                inv.setItem(38,new ItemStack(Items.IRON_CHESTPLATE));
                inv.setItem(40,new ItemStack(Items.SHIELD));
                p.addTag("pvp_class_archer");
                var h=top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).resolve();
                baseHp=p.getMaxHealth();
                net.puffish.skillsmod.api.SkillsAPI.getCategory(
                    new net.minecraft.resources.ResourceLocation("pvp_skills","warrior")).orElseThrow()
                    .getSkill("warrior_hp_1").orElseThrow().unlock(p);
                rings=h.isPresent();
                if(rings) {
                    var ring=h.get().getStacksHandler("ring").orElseThrow();
                    var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                        new net.minecraft.resources.ResourceLocation("aureliacurios","bloodhunt_ring"));
                    ring.getStacks().setStackInSlot(0,new ItemStack(item));
                }
                System.out.println("TRIAL Curios capability "+h.isPresent());
            }
            if(n==65) {
                require(hasRing(p)==rings,"initial accessory state");
                require(p.getMaxHealth()==baseHp+14,"warrior +14");
                original=inv.save(new ListTag());
                armor=p.getAttributeValue(Attributes.ARMOR);
                require(p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4),
                    "eclipseking on")==1,"command");
            }
            if(n==83) {
                require(!hasRing(p),"accessory suspended");
                require(p.getMaxHealth()==baseHp,"skill health suspended");
                require(Transformation.active(p)&&Transformation.intact(p),"equipped");
                require(!p.getTags().contains("pvp_class_archer"),"isolation");
                p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(3));
                p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                    net.minecraft.core.BlockPos.ZERO,net.minecraft.core.Direction.UP));
                p.connection.handleContainerClick(new ServerboundContainerClickPacket(0,p.inventoryMenu.getStateId(),
                    36,0,ClickType.PICKUP,ItemStack.EMPTY,new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>()));
                require(Transformation.intact(p),"packet locks");
            }
            if(n==150) {
                require(synced,"client sync");
                require(Transformation.end(p)==null,"off");
            }
            if(n==165) {
                require(hasRing(p)==rings,"accessory restored");
                require(p.getMaxHealth()==baseHp+14,"skill health restored");
                require(original.equals(inv.save(new ListTag())) && inv.selected==2,"inventory");
                require(p.getTags().contains("pvp_class_archer") && p.getAttributeValue(Attributes.ARMOR)==armor,"tags and armor");
                require(!Transformation.pending(p),"no residual");
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(EclipseKing.AUTHORITY.get()));
                p.gameMode.useItem(p,p.level(),p.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND);
                require(Transformation.active(p)&&Transformation.intact(p),"survival right click");
            }
            if(n==176) {
                require(Transformation.end(p)==null && p.getMainHandItem().isEmpty(),"spent exactly once");
            }
        } catch(Throwable ex) { failed=true; ex.printStackTrace(); }
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) {
        if(Boolean.getBoolean("king.crown") || Boolean.getBoolean("king.raid") || Boolean.getBoolean("king.model") || e.phase!=TickEvent.Phase.END || System.getProperty("taotie.vfx.capture")==null) return;
        var mc=Minecraft.getInstance();
        if(failed || tick>180) { mc.stop(); return; }
        if(mc.player!=null && tick>=90 && tick<140 && KingSync.clientActive(mc.player.getUUID())) {
            synced=true;
            if(!captured) {
                captured=true;
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            }
            if(tick>=110 && tick<120 && !shot) {
                shot=true;
                Screenshot.grab(new File(System.getProperty("taotie.vfx.capture")),"trial.png",mc.getMainRenderTarget(),c->{});
            }
        }
    }
    static boolean hasRing(net.minecraft.server.level.ServerPlayer p) {
        return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).resolve()
            .flatMap(h->h.getStacksHandler("ring")).map(s->!s.getStacks().getStackInSlot(0).isEmpty()).orElse(false);
    }
    static boolean shot;
}
