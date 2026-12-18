package sky;

import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

@Mod("skyportal")
public class Sky {
 static final DeferredRegister<Block> B=DeferredRegister.create(ForgeRegistries.BLOCKS,"skyportal");
 static final DeferredRegister<Item> I=DeferredRegister.create(ForgeRegistries.ITEMS,"skyportal");
 static final DeferredRegister<BlockEntityType<?>> E=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,"skyportal");
 public static final RegistryObject<Pad> PAD=B.register("portal_array",Pad::new);
 public static final RegistryObject<BlockEntityType<Node>> NODE=E.register("portal_array",()->BlockEntityType.Builder.of(Node::new,PAD.get()).build(null));
 static final RegistryObject<Item> ITEM=I.register("portal_array",()->new BlockItem(PAD.get(),new Item.Properties()));
 static final RegistryObject<Item> WAND=I.register("portal_linker",Linker::new);
 public Sky(){
  var bus=FMLJavaModLoadingContext.get().getModEventBus();
  B.register(bus); I.register(bus); E.register(bus);
  bus.addListener(this::tab);
  MinecraftForge.EVENT_BUS.register(Transit.class);
  Net.init();
 }
 void tab(BuildCreativeModeTabContentsEvent e){
  if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES){e.accept(ITEM.get());e.accept(WAND.get());}
 }
}
