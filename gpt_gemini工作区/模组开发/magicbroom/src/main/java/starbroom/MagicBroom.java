package starbroom;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod(MagicBroom.ID)
public final class MagicBroom {
    public static final String ID="magicbroom";
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<BroomItem> ITEM=ITEMS.register("magic_broom",BroomItem::new);
    public static final RegistryObject<EntityType<MagicBroomEntity>> TYPE=TYPES.register("magic_broom",
        ()->EntityType.Builder.<MagicBroomEntity>of(MagicBroomEntity::new,MobCategory.MISC)
            .sized(.65f,1.65f).clientTrackingRange(10).updateInterval(1).noSave().noSummon()
            .build("magicbroom:magic_broom"));
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(id("flight"),()->"1","1"::equals,"1"::equals);
    public MagicBroom(FMLJavaModLoadingContext ctx){
        var bus=ctx.getModEventBus();
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(this::tab);
        NET.messageBuilder(C2SBroomInputPacket.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SBroomInputPacket::encode).decoder(C2SBroomInputPacket::decode)
            .consumerMainThread((msg,c)->msg.handle(c.get().getSender())).add();
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(this::login);
        events.addListener(this::logout);
        events.addListener(this::fall);
        events.addListener(this::tick);
        events.addListener(EventPriority.LOWEST,this::death);
    }
    private void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(ITEM.get());
    }
    private void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p)MagicBroomEntity.recover(p,null,false);
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)release(p,false);
    }
    private void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p)
            release(p,!p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY));
    }
    private void release(ServerPlayer p,boolean drop){
        MagicBroomEntity.recover(p,null,drop);
        if(p.getVehicle() instanceof MagicBroomEntity b)b.discard();
    }
    private void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        if(!(p.getVehicle() instanceof MagicBroomEntity)&&p.isAlive()&&p.getPersistentData().contains(MagicBroomEntity.KEY))
            MagicBroomEntity.recover(p,null,false);
        if(MagicBroomEntity.protectedFromFall(p))p.fallDistance=0;
    }
    private void fall(LivingFallEvent e){
        if(e.getEntity() instanceof ServerPlayer p && MagicBroomEntity.protectedFromFall(p)){
            p.fallDistance=0;
            e.setCanceled(true);
        }
    }
}