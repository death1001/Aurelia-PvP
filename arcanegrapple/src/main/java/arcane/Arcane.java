package arcane;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.*;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod(Arcane.ID)
public final class Arcane {
    public static final String ID="arcanegrapple";
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<GrappleItem> GUN=ITEMS.register("grapple",GrappleItem::new);
    public static final RegistryObject<EntityType<GrappleHookEntity>> HOOK=TYPES.register("hook",
        ()->EntityType.Builder.<GrappleHookEntity>of(GrappleHookEntity::new,MobCategory.MISC)
            .sized(.24f,.24f).clientTrackingRange(160).updateInterval(1).setShouldReceiveVelocityUpdates(true)
            .noSave().noSummon().build(ID+":hook"));
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(id("cable"),()->"1","1"::equals,"1"::equals);
    public static Consumer<S2CCablePacket> receive=p->{throw new IllegalStateException("Client not initialized");};
    public Arcane(FMLJavaModLoadingContext ctx){
        var bus=ctx.getModEventBus();
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(this::tab);
        ctx.registerConfig(ModConfig.Type.SERVER,Distribution.CONFIG);
        MinecraftForge.EVENT_BUS.register(new Distribution());
        MinecraftForge.EVENT_BUS.register(new Grapples());
        NET.messageBuilder(C2SGrapplePullPacket.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SGrapplePullPacket::encode).decoder(C2SGrapplePullPacket::decode)
            .consumerMainThread((p,c)->Grapples.pull(c.get().getSender(),p.hook())).add();
        NET.messageBuilder(S2CCablePacket.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CCablePacket::encode).decoder(S2CCablePacket::decode)
            .consumerMainThread((p,c)->receive.accept(p)).add();
        NET.messageBuilder(Toggle.class,2,NetworkDirection.PLAY_TO_SERVER)
            .encoder((p,b)->b.writeBoolean(p.offhand())).decoder(b->new Toggle(b.readBoolean()))
            .consumerMainThread((p,c)->Grapples.toggle(c.get().getSender(),p.offhand())).add();
    }
    public record Toggle(boolean offhand){}
    private void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(GUN.get());
    }
}