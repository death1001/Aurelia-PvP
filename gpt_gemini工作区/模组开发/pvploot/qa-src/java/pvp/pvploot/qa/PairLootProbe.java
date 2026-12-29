package pvp.pvploot.qa;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.pvploot.*;
import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Method;

/** Test jar only. Runs ONLY in the central launcher's new disposable local world. */
@Mod.EventBusSubscriber(modid="pvploot", value=Dist.CLIENT)
public final class PairLootProbe {
    private static boolean ran;
    private static int captureDelay = -1;
    @SubscribeEvent
    public static void capture(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || captureDelay < 0 || captureDelay-- > 0) return;
        var mc = Minecraft.getInstance();
        try (var image=net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            check(mc.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, "real chest GUI not open");
            image.writeToFile(Path.of(System.getProperty("taotie.vfx.capture")).resolve("matched-chest.png"));
        } catch(Exception ex) { throw new IllegalStateException(ex); }
        mc.stop();
    }
    private static final Map<String,Integer> seen = new TreeMap<>();
    private static final List<String> results = new ArrayList<>();
    private static Map<String,Integer> expected;
    private static Method compatible, getCount, creative;
    @SubscribeEvent
    public static void ready(TickEvent.PlayerTickEvent e) {
        if (ran || !Boolean.getBoolean("pvploot.qa") || e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp) || sp.tickCount<40) return;
        String cwd=Path.of("").toAbsolutePath().normalize().toString().replace('\\','/');
        if (!cwd.contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")) return;
        ran=true;
        try {
            run(sp); results.add("PASS");
        } catch(Throwable t) {
            results.add("FAIL "+t); t.printStackTrace();
        } finally {
            try { Files.write(Path.of(System.getProperty("taotie.vfx.capture")).resolve("paired-results.txt"),results); }
            catch(Exception x){x.printStackTrace();}
            Minecraft.getInstance().execute(()->captureDelay=25);
        }
    }
    private static void check(boolean ok,String explanation){if(!ok)throw new AssertionError(explanation);}
    private static boolean inspect(Container c,boolean tally)throws Exception{
        ItemStack gun=null,box=null;
        for(int i=0;i<c.getContainerSize();i++){
            ItemStack st=c.getItem(i); if(st.isEmpty()) continue;
            String id=ForgeRegistries.ITEMS.getKey(st.getItem()).toString();
            if(id.equals("tacz:modern_kinetic_gun")){check(gun==null,"duplicate gun");gun=st;}
            if(id.equals("tacz:ammo_box")){check(box==null,"duplicate box");box=st;}
            check(!id.equals("tacz:ammo") && !id.equals("tacz:attachment"),"unpaired supply");
        }
        check((gun==null)==(box==null),"split pair");
        if(gun==null)return false;
        String gid=gun.getTag().getString("GunId");
        check(!gun.getTag().getAllKeys().stream().anyMatch(k->k.toLowerCase(java.util.Locale.ROOT).contains("attachment")),"not bare");
        check((boolean)compatible.invoke(box.getItem(),gun,box),"TaCZ rejects "+gid);
        int count=(int)getCount.invoke(box.getItem(),box);
        check(!(boolean)creative.invoke(box.getItem(),box) && count>1 && count==expected.get(gid),"invalid finite box "+gid+":"+count);
        if(tally && !seen.containsKey(gid)){
            var inv=new net.minecraftforge.items.ItemStackHandler(1);inv.setStackInSlot(0,box.copy());
            var consume=gun.getItem().getClass().getMethod("findAndExtractInventoryAmmos",net.minecraftforge.items.IItemHandler.class,ItemStack.class,int.class);
            int consumed=(int)consume.invoke(gun.getItem(),inv,gun,2);
            check(consumed==2 && (int)getCount.invoke(box.getItem(),inv.getStackInSlot(0))==count-2,"TaCZ failed to consume two finite rounds for "+gid);
        }
        if(tally)seen.merge(gid,1,Integer::sum);
        return true;
    }
    private static String fingerprint(Container c){
        StringBuilder s=new StringBuilder();for(int i=0;i<c.getContainerSize();i++){ItemStack t=c.getItem(i);s.append(i).append(':').append(t).append(t.getTag()).append(';');}return s.toString();
    }
    private static void run(ServerPlayer sp)throws Exception{
        Path target=LootPoolManager.poolsDir(),source=Path.of(System.getProperty("pvploot.qa.pools"));
        Files.createDirectories(target); expected=new HashMap<>();
        var pools=new EnumMap<LootTier, JsonObject>(LootTier.class);
        var gunGroups=new EnumMap<LootTier, JsonObject>(LootTier.class);
        for(LootTier t:LootTier.values()){
            Path file=source.resolve(t.id+".json");
            Files.copy(file,target.resolve(t.id+".json"),StandardCopyOption.REPLACE_EXISTING);
            JsonObject root=JsonParser.parseString(Files.readString(file)).getAsJsonObject(); pools.put(t,root);
            for(JsonElement el:root.getAsJsonArray("bonusGroups")){
                JsonObject g=el.getAsJsonObject();
                if(!g.getAsJsonArray("entries").get(0).getAsJsonObject().has("paired"))continue;
                gunGroups.put(t,g);
                for(JsonElement row:g.getAsJsonArray("entries")){
                    JsonObject it=row.getAsJsonObject();
                    String gid=net.minecraft.nbt.TagParser.parseTag(it.get("nbt").getAsString()).getString("GunId");
                    expected.put(gid,net.minecraft.nbt.TagParser.parseTag(it.getAsJsonObject("paired").get("nbt").getAsString()).getInt("AmmoCount"));
                }
            }
        }
        check(expected.size()==17,"pack must resolve all 17 gun IDs");
        Class<?> api=Class.forName("com.tacz.guns.api.item.IAmmoBox");
        compatible=api.getMethod("isAmmoBoxOfGun",ItemStack.class,ItemStack.class);getCount=api.getMethod("getAmmoCount",ItemStack.class);creative=api.getMethod("isCreative",ItemStack.class);
        LootPoolManager.reloadAll();
        ServerLevel sl=sp.serverLevel();
        for(LootTier t:LootTier.values()){
            var block=(LootChestBlock)ForgeRegistries.BLOCKS.getValue(new ResourceLocation("pvploot",t.id+"_loot_chest"));
            BlockPos pos=sp.blockPosition().offset(2,0,0);
            sl.setBlockAndUpdate(pos,block.defaultBlockState());
            var be=(LootChestBlockEntity)sl.getBlockEntity(pos);
            var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
            int got=0;
            for(int i=0;i<24;i++){
                be.setOpenedMatchId(0);
                block.use(sl.getBlockState(pos),sl,pos,sp,InteractionHand.MAIN_HAND,hit);
                check(be.getOpenedMatchId()==LootChestSavedData.get(sl).getCurrentMatchId(),"open did not mark match");
                got+=inspect(be,false)?1:0;
                // Mutate like a player who removed loot. The second open must NOT reroll or restore it.
                for(int s=0;s<27;s++)if(!be.getItem(s).isEmpty()){be.removeItemNoUpdate(s);break;}
                String before=fingerprint(be);
                block.use(sl.getBlockState(pos),sl,pos,sp,InteractionHand.MAIN_HAND,hit);
                check(before.equals(fingerprint(be)),"reroll on reopen");
                sp.closeContainer();
            }
            check(got>0 && got<24,"real use samples lacked both outcomes");
            results.add(t.id+" real chest use 24 first opens + 24 no-dup reopens; matched boxes="+got);
            sl.removeBlock(pos,false);
        }
        // Minimize log noise from absent unrelated optional mods during large deterministic stress.
        // Real first opens above use the full candidate config; below isolate only the unmodified gun group.
        for(LootTier t:LootTier.values()){
            JsonObject root=new JsonObject();root.addProperty("minRolls",0);root.addProperty("maxRolls",0);
            JsonArray arr=new JsonArray();arr.add(gunGroups.get(t));root.add("bonusGroups",arr);
            Files.writeString(target.resolve(t.id+".json"),root.toString());
        }
        LootPoolManager.reloadAll();
        for(LootTier t:LootTier.values()){
            RandomSource random=RandomSource.create(20261229L+t.ordinal());int guns=0;
            for(int n=0;n<4000;n++){
                SimpleContainer c=new SimpleContainer(27);LootPoolManager.populateContainer(t,c,random);if(inspect(c,true))guns++;
            }
            double p=gunGroups.get(t).get("chance").getAsDouble();check(Math.abs(guns-4000*p)<180,"distribution drift");
            int seed=20261229+t.ordinal();SimpleContainer a=new SimpleContainer(27),b=new SimpleContainer(27);
            RandomSource ra=RandomSource.create(seed),rb=RandomSource.create(seed);
            for(int i=0;i<100;i++){
                LootPoolManager.populateContainer(t,a,ra);LootPoolManager.populateContainer(t,b,rb);check(fingerprint(a).equals(fingerprint(b)),"seed replay");
            }
            results.add(t.id+" "+guns+"/4000 seeded unobstructed opens, match checked by installed TaCZ; 100 seed replays");
        }
        check(seen.keySet().equals(expected.keySet()),"missing gun path");results.add("validated game IDs: "+seen);
        JsonObject boundary=JsonParser.parseString("{\"minRolls\":0,\"maxRolls\":0,\"guaranteed\":[]}").getAsJsonObject();
        var guaranteed=boundary.getAsJsonArray("guaranteed");
        guaranteed.add(gunGroups.get(LootTier.COMMON).getAsJsonArray("entries").get(0));
        guaranteed.add(JsonParser.parseString("{\"item\":\"minecraft:apple\"}"));
        Path file=target.resolve("common.json");Files.writeString(file,boundary.toString());LootPoolManager.reloadAll();
        for(int size=0;size<=3;size++){
            var c=new SimpleContainer(size);LootPoolManager.populateContainer(LootTier.COMMON,c,RandomSource.create(5));
            check(inspect(c,false)==(size>=2),"atomic capacity "+size);
            if(size==1) check(c.getItem(0).is(net.minecraft.world.item.Items.APPLE),"legacy single not preserved");
        }
        results.add("capacity 0/1/2/3: no split pair; overflow single-slot fallback OK");
        var broken=guaranteed.get(0).getAsJsonObject().deepCopy();
        broken.getAsJsonObject("paired").addProperty("item","pvploot:missing_paired_test_id");
        guaranteed.set(0,broken);Files.writeString(file,boundary.toString());LootPoolManager.reloadAll();
        var c=new SimpleContainer(2);LootPoolManager.populateContainer(LootTier.COMMON,c,RandomSource.create(5));
        check(!inspect(c,false),"missing registry half left an orphan");
        check(c.countItem(net.minecraft.world.item.Items.APPLE)==1,"missing partner discarded unrelated loot");
        results.add("missing partner registry ID: both skipped, unaffected single survives");
        results.add("17 native TaCZ inventory draw paths verified: 2 units withdrawn, finite box balance decreases exactly by 2.");
        for (LootTier t:LootTier.values()) Files.copy(source.resolve(t.id+".json"), target.resolve(t.id+".json"), StandardCopyOption.REPLACE_EXISTING);
        LootPoolManager.reloadAll();
        var block=(LootChestBlock)PvpLootMod.LEGENDARY_CHEST.get();var pos=sp.blockPosition().offset(2,0,0);
        sl.setBlockAndUpdate(pos,block.defaultBlockState());var be=(LootChestBlockEntity)sl.getBlockEntity(pos);
        for(int n=0;n<64;n++){
            be.setOpenedMatchId(0);
            block.use(sl.getBlockState(pos),sl,pos,sp,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
            if(inspect(be,false))return;
            sp.closeContainer();
        }
        throw new AssertionError("Unable to show live pair");
    }
}
