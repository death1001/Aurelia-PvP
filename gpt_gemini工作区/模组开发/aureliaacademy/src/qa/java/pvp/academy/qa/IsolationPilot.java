package pvp.academy.qa;

import java.util.*;
import java.nio.file.*;
import java.net.*;
import java.io.ByteArrayInputStream;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import pvp.academy.Academy;
import pvp.classskills.ClassSkillsAPI;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Opt-in single integrated-server test, two registered UUIDs, ONE rendering client.
 * The second ServerPlayer uses actual PlayerList lifecycle + real on-disk save/load,
 * but an in-process packet sink, no remote client, second game process or EULA. */
public final class IsolationPilot {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final UUID GUEST=UUID.fromString("89203044-3f77-4a78-8499-ccca94c8a390");
    private static final String LOAN="AureliaAcademyLoan", ESC="AureliaAcademyEscrow_v1";
    private static final String OV="aurelia_academy_practice";
    private static final String CL="pvp_class_archer";
    private static ServerPlayer q;
    private static Wire wire;
    private static EmbeddedChannel channel;
    private static int stage,started=-1,checks;
    private static Property propP,propQ;
    private static Path file;
    private static byte[] checkpoint;
    private static ListTag origSlots;
    private static final String[] CDS={"AureliaAfterstepFullAt","guandao_cd1","guandao_cd2","guandao_cd3","AcademyUntouchedTestCanary"};
    private static CompoundTag cdHost,cdGuest,cdBeforeHost;
    private static CompoundTag cds(ServerPlayer p){var out=new CompoundTag();for(var k:CDS)if(p.getPersistentData().contains(k))out.put(k,p.getPersistentData().get(k).copy());return out;}
    private static void restoreCds(ServerPlayer p,CompoundTag n){for(var k:CDS){p.getPersistentData().remove(k);if(n.contains(k))p.getPersistentData().put(k,n.get(k).copy());}}
    private static CompoundTag seedCds(ServerPlayer p,int offset){
        var data=p.getPersistentData();long n=p.server.overworld().getGameTime()+1200+offset;
        for(int i=0;i<CDS.length;i++)if(i==(offset==0?2:3))data.remove(CDS[i]);else data.putLong(CDS[i],n+i);
        return cds(p);
    }
    private static boolean baselineMode;
    private static final class Wire extends Connection {
        int pending=-1;
        Wire(){super(PacketFlow.SERVERBOUND);}
        @Override public void send(Packet<?> packet){accept(packet);}
        @Override public void send(Packet<?> packet, PacketSendListener callback){accept(packet);}
        private void accept(Packet<?> packet){if(packet instanceof ClientboundPlayerPositionPacket pos)pending=pos.getId();}
        @Override public SocketAddress getRemoteAddress(){return new InetSocketAddress(InetAddress.getLoopbackAddress(),0);}
        @Override public boolean isMemoryConnection(){return true;}
    }
    private static void check(String what,boolean ok){
        if(!ok)throw new IllegalStateException("ISOLATION stage="+stage+" "+what);
        LOG.info("ACADEMY_ISOLATION_CHECK {} {}", ++checks,what);
    }
    private static void next(int age){stage++;started=age;}
    private static final class Property {
        final ListTag items; final int slot,lvl,total; final float progress;
        Property(ServerPlayer p){items=p.getInventory().save(new ListTag());slot=p.getInventory().selected;lvl=p.experienceLevel;total=p.totalExperience;progress=p.experienceProgress;}
        boolean same(ServerPlayer p){return items.equals(p.getInventory().save(new ListTag())) && slot==p.getInventory().selected && lvl==p.experienceLevel && total==p.totalExperience && Math.abs(progress-p.experienceProgress)<0.000001;}
    }
    private static void connect(MinecraftServer s) {
        if(s.getPlayerList().getPlayer(GUEST)!=null)throw new IllegalStateException("guest already registered");
        wire=new Wire();channel=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        q=new ServerPlayer(s,s.overworld(),new GameProfile(GUEST,"AcademyQaGuest"));
        s.getPlayerList().placeNewPlayer(wire,q);
        check("guest registered on integrated PlayerList with its own ServerPlayer and connection",q==s.getPlayerList().getPlayer(GUEST));
    }
    private static void disconnect(MinecraftServer s){
        if(q!=null && s.getPlayerList().getPlayer(GUEST)==q)s.getPlayerList().remove(q);
        q=null;if(channel!=null)channel.finishAndReleaseAll();channel=null;wire=null;
    }
    private static void tickWire(){
        if(q==null||!wire.isConnected())return;
        if(wire.pending>=0){
            int id=wire.pending;wire.pending=-1;
            q.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));
        }
        // Embedded channel is not on the network listener tick list. Invoke the same native server handler once.
        q.connection.tick();
    }
    private static void land(ServerPlayer p,double x,double y,double z){
        p.teleportTo(p.serverLevel(),x,y,z,0,0);
    }
    private static void acknowledgeFloor(){
        if(q!=null && wire.pending<0 && !q.serverLevel().getBlockState(q.blockPosition().below()).getCollisionShape(q.serverLevel(),q.blockPosition().below()).isEmpty())
            q.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(q.getX(),q.getY(),q.getZ(),true));
    }
    private static boolean command(ServerPlayer p,String cmd){return p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),cmd)==1;}
    private static void sys(MinecraftServer s,String cmd){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),cmd);}
    private static void enter(ServerPlayer p){check(p.getScoreboardName()+" voluntarily enters",command(p,"academy enter")&&Academy.active(p));}
    private static void hall(ServerPlayer p,String hall){check(p.getScoreboardName()+" joins "+hall,command(p,"academy lesson "+hall)&&hall.equals(Academy.hall(p)));}
    private static boolean home(ServerPlayer p){return !Academy.active(p)&&p.serverLevel()==p.server.overworld()&&p.distanceToSqr(13680.5,75,-2335.5)<10;}
    private static boolean own(ServerPlayer p,ItemStack s){return s.hasTag()&&s.getTag().hasUUID(LOAN)&&p.getUUID().equals(s.getTag().getUUID(LOAN));}
    private static List<LivingEntity> bots(ServerPlayer p){return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(312,228,-58,505,245,61),e->e.isAlive()&&e.getTags().contains("academy.owner."+p.getUUID()));}
    private static boolean prof(ServerPlayer p){return p.getTags().contains(CL)&&Arrays.equals(ClassSkillsAPI.getEquippedSlots(p),new String[]{origSlots.getString(0),origSlots.getString(1),origSlots.getString(2)})&&!ClassSkillsAPI.hasOverride(p,OV);}
    private static ServerPlayerPatch patch(ServerPlayer p){return EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);}
    private static void flipMode(ServerPlayer p){
        var pp=patch(p);check("real Epic Fight patch present on QA guest",pp!=null);
        if(pp.isEpicFightMode())pp.toVanillaMode(true);else pp.toEpicFightMode(true);
        check("fixture changes only current fight stance",pp.isEpicFightMode()!=baselineMode);
    }
    private static byte[] readCheckpoint()throws Exception{
        long size=Files.size(file);
        if(size<=0||size>2_000_000)throw new IllegalStateException("unexpected QA playerdata size "+size);
        return Files.readAllBytes(file);
    }
    private static CompoundTag diskJournal(byte[] data)throws Exception{
        var n=NbtIo.readCompressed(new ByteArrayInputStream(data));
        return n.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG).getCompound(ESC);
    }
    private static void seed(ServerPlayer p){
        var inv=p.getInventory();inv.clearContent();
        var blade=new ItemStack(Items.IRON_SWORD);blade.setDamageValue(27);blade.setHoverName(Component.literal("private QA heirloom"));
        blade.getOrCreateTag().putUUID("AcademyTestOwner",p.getUUID());var nested=new CompoundTag();nested.putIntArray("layers",new int[]{3,1,4});blade.getOrCreateTag().put("privateBreakpoints",nested);
        inv.setItem(3,blade); inv.setItem(40,new ItemStack(Items.AMETHYST_SHARD,7)); inv.setItem(36,new ItemStack(Items.LEATHER_BOOTS)); inv.setItem(37,new ItemStack(Items.IRON_LEGGINGS));
        inv.setItem(38,new ItemStack(Items.CHAINMAIL_CHESTPLATE)); inv.setItem(39,new ItemStack(Items.GOLDEN_HELMET));inv.selected=3;
        p.experienceLevel=17;p.totalExperience=419;p.experienceProgress=.375f;
        p.addTag(CL);
        origSlots=new ListTag();List<String> ids=pvp.classskills.ActiveSkillSpec.allRegistered().values().stream()
            .filter(e->e.classId().equals("archer")).map(pvp.classskills.ActiveSkillSpec.Entry::skillNodeId).limit(2).toList();
        if(ids.size()<2)throw new IllegalStateException("missing two real archer slot IDs");
        origSlots.add(StringTag.valueOf(ids.get(0)));origSlots.add(StringTag.valueOf(""));origSlots.add(StringTag.valueOf(ids.get(1)));
        p.getPersistentData().put("pvp_class_active_slots",origSlots.copy());
    }
    private static void requireRelease(ServerPlayer p,String why){
        check(why+": original full armor/inventory/NBT/selected slot/XP restored once",home(p)&&propQ.same(p));
        check(why+": underlying archer role and three formal slots preserved; teaching override absent",prof(p));
        check(why+": four exact original cooldown tags including absence and unrelated data preserved",cdGuest.equals(cds(p)));
        check(why+": Epic fight stance restored",patch(p)!=null&&patch(p).isEpicFightMode()==baselineMode);
        check(why+": second leave cannot award or duplicate an item",!command(p,"academy leave")&&propQ.same(p));
    }
    public static boolean tick(ServerPlayer p,int age){
        var s=p.server;
        try{
            if(started<0){
                var root=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
                check("private launcher world only",s.isSingleplayer()&&"VfxTester".equals(p.getScoreboardName()) &&
                   root.toString().replace('\\','/').toLowerCase(Locale.ROOT).contains("/tools/vfx/.work/vfx_client_v2/runs/qa-")&&s.getPlayerList().getPlayerCount()==1);
                file=s.getWorldPath(LevelResource.PLAYER_DATA_DIR).toAbsolutePath().normalize().resolve(GUEST+".dat");
                check("test identity is new and below private world's playerdata",file.startsWith(root)&&!Files.exists(file));
                started=age;
            }
            if(age-started>160)throw new IllegalStateException("timeout stage="+stage+" q="+(q==null?"absent":q.blockPosition()+" "+Academy.hall(q)+":"+Academy.step(q))+" p="+p.blockPosition()+" "+Academy.hall(p)+":"+Academy.step(p));
            int t=age-started;
            tickWire();
            switch(stage){
            case 0->{
                check("main visit has finished before isolation checks",home(p));propP=new Property(p);cdBeforeHost=cds(p);cdHost=seedCds(p,0);
                connect(s);q.setGameMode(GameType.ADVENTURE);q.teleportTo(s.overworld(),13681.5,75,-2335.5,0,0);
                seed(q);cdGuest=seedCds(q,97);propQ=new Property(q);check("guest has distinct tagged armor, inventory/XP and native slot fixture",prof(q)&&q.getInventory().getItem(3).getTag().hasUUID("AcademyTestOwner"));
                baselineMode=patch(q)!=null&&patch(q).isEpicFightMode();
                enter(p);enter(q);hall(p,"movement");hall(q,"movement");
                land(p,324.5,232,32.5);next(age);
            }
            case 1->{
                if(Academy.step(p)!=1)return false;
                check("first visitor reaches step 2; second visitor is still on step 1",Academy.step(q)==0);
                land(q,325.5,232,32.5);next(age);
            }
            case 2->{
                acknowledgeFloor();if(Academy.step(q)!=1)return false;
                check("two independent sessions advanced from authoritative pad position, no shared progress",Academy.step(p)==1);
                hall(p,"combat");hall(q,"combat");
                var hc=cdHost.copy();var gc=cdGuest.copy();
                check("both combat entries preserve legacy dodge clock and guandao slots",hc.equals(cds(p))&&gc.equals(cds(q)));
                next(age);
            }
            case 3->{
                var a=bots(p);var b=bots(q);if(a.size()!=1||b.size()!=1)return false;
                var first=a.get(0);var second=b.get(0);
                check("two distinct, available personal targets on same integrated level",first.level()==second.level()&&!first.getUUID().equals(second.getUUID())&&!first.getBoundingBox().intersects(second.getBoundingBox()));
                var w=p.getMainHandItem();var v=q.getMainHandItem();
                check("lesson weapon ownership cannot alias",own(p,w)&&own(q,v)&&!own(p,v)&&!own(q,w));
                float hp1=first.getHealth(),hp2=second.getHealth();
                check("guest cannot damage host target",!first.hurt(q.damageSources().playerAttack(q),4)&&first.getHealth()==hp1);
                check("host cannot damage guest target",!second.hurt(p.damageSources().playerAttack(p),4)&&second.getHealth()==hp2);
                // Positive controls prevent a false pass because the targets are globally invulnerable.
                check("owner's melee damage actually lowers the first target's HP",first.hurt(p.damageSources().playerAttack(p),4)&&first.getHealth()<hp1);
                check("other owner independently damages their own target",second.hurt(q.damageSources().playerAttack(q),4)&&second.getHealth()<hp2);
                var chest=new SimpleContainer(27);
                q.openMenu(new SimpleMenuProvider((id,inv,u)->ChestMenu.threeRows(id,inv,chest),Component.literal("fixture")));
                check("foreign storage closed by real menu-open hook; chest remains empty",q.containerMenu==q.inventoryMenu&&chest.isEmpty());
                var copy=new ItemEntity(p.serverLevel(),p.getX(),p.getY(),p.getZ(),v.copy());
                check("real level rejects a marked loan item entity before another player can pick it up",!p.serverLevel().addFreshEntity(copy));
                int held=p.getMainHandItem().getCount();q.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.DROP_ITEM,BlockPos.ZERO,Direction.DOWN));
                check("guest's native drop never gives loan to host",p.getMainHandItem().getCount()==held&&own(p,p.getMainHandItem()) &&
                  p.serverLevel().getEntitiesOfClass(ItemEntity.class,q.getBoundingBox().inflate(8),e->own(q,e.getItem())).isEmpty());
                q.getPersistentData().putLong(CDS[0],q.server.overworld().getGameTime()+11);
                long dodgeOnly=q.getPersistentData().getLong(CDS[0]);hall(q,"weapon");
                check("weapon resets only its three cooldowns, not dodge or unrelated canary",q.getPersistentData().getLong(CDS[0])==dodgeOnly&&
                    !q.getPersistentData().contains(CDS[1])&&!q.getPersistentData().contains(CDS[2])&&!q.getPersistentData().contains(CDS[3])&&q.getPersistentData().getLong(CDS[4])==cdGuest.getLong(CDS[4]));
                for(int i=1;i<=3;i++)q.getPersistentData().putLong(CDS[i],dodgeOnly+30*i);
                check("guest entering different coursework doesn't clear main player's gear or target",command(q,"academy lesson professions")&&ClassSkillsAPI.hasOverride(q,OV)&&!ClassSkillsAPI.hasOverride(p,OV)&&bots(p).size()==1&&own(p,p.getMainHandItem()));
                flipMode(q);q.die(q.damageSources().genericKill());next(age);
            }
            case 4->{
                if(!home(q))return false;check("protected death cancels death and leaves host in their own course",q.isAlive()&&Academy.active(p));requireRelease(q,"death");
                enter(q);hall(q,"professions");
                q.teleportTo(s.overworld(),13682.5,76,-2335.5,0,0);next(age);
            }
            case 5->{
                if(!home(q))return false;requireRelease(q,"unexpected dimension exit");
                enter(q);hall(q,"combat");sys(s,"scoreboard players set #state alba 1");next(age);
            }
            case 6->{
                if(!home(p)||!home(q))return false;
                check("match-start ejects both distinct learners; host inventory unchanged",propP.same(p));
                requireRelease(q,"match start");
                sys(s,"scoreboard players set #state alba 0");
                enter(q);hall(q,"professions");flipMode(q);
                disconnect(s);
                check("real PlayerList logout writes recover-marked escrow to disk",diskJournal(readCheckpoint()).getBoolean("recover") && s.getPlayerList().getPlayer(GUEST)==null);
                connect(s);next(age);
            }
            case 7->{
                if(!home(q))return false;requireRelease(q,"actual integrated PlayerList logout/load/login");
                enter(q);hall(q,"combat");
                s.getPlayerList().saveAll();checkpoint=readCheckpoint();var journal=diskJournal(checkpoint);
                check("active pre-logout disk checkpoint contains precisely escrow owner, original NBT, no recover flag",journal.hasUUID("owner")&&GUEST.equals(journal.getUUID("owner"))&&propQ.items.equals(journal.getList("originalInventory",Tag.TAG_COMPOUND))&&!journal.getBoolean("recover"));
                disconnect(s);
                // Replay ONLY the test identity inside the disposable isolated world; do not stop the user's game.
                Files.write(file,checkpoint,StandardOpenOption.TRUNCATE_EXISTING);
                check("pre-logout checkpoint bytes replayed exactly",Arrays.equals(checkpoint,readCheckpoint()));
                connect(s); next(age);
            }
            case 8->{
                if(!home(q))return false;requireRelease(q,"unclean pre-logout checkpoint reload (without terminating process)");
                check("original host no foreign gear/XP/cooldown from guest sessions",propP.same(p)&&cdHost.equals(cds(p)));restoreCds(p,cdBeforeHost);
                disconnect(s);check("guest removed and lobby has one participant again",s.getPlayerList().getPlayerCount()==1);
                LOG.info("ACADEMY_ISOLATION_PASS checks={} scope=two registered ServerPlayer identities/one renderer/native PlayerList save-load, not remote two-client latency",checks);
                stage=9;return true;
            }
            default->{return true;}
            }return false;
        }catch(Throwable failure){try{disconnect(s);}catch(Throwable cleanup){failure.addSuppressed(cleanup);}throw new IllegalStateException("Academy isolation stage "+stage+" age "+age+" after "+checks+" checks",failure);}
    }
    private IsolationPilot(){}
}
