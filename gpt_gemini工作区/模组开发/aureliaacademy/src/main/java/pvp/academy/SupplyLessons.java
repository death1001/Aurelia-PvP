package pvp.academy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

/** No chests, scoreboard writes, real ammunition, physical attachments or combat.
 * The owner has already escrowed the player's inventory before these methods run.
 * UI-open receipts elsewhere never call our authoritative inventory/stance checks. */
public final class SupplyLessons {
    private static final String OWNER="AureliaAcademyLoan", KIND="WhitecourtSupplyKind", SERIAL="WhitecourtSupplySerial";
    private static final String SAMPLE="sample", GUN="demonstrator";
    private static final String WORLD="aurelia:training_ground";
    private static final Map<UUID,Session> sessions=new HashMap<>();
    private static final class Session {
        final UUID token=UUID.randomUUID();
        String hall="";
        int step=-1, hold, lastHoldTick=-1, reloadStart=-1, reloadBefore, modeStart=-1;
        boolean mainSample, securing, signalled;
        String scopeStart;
    }
    public SupplyLessons(){
        if(tacz()) MinecraftForge.EVENT_BUS.register(new NativeGun());
    }
    private static boolean tacz(){return ModList.get().isLoaded("tacz");}
    private static boolean here(ServerPlayer p,String room) {
        if(!p.isAlive() || p.isSpectator() || !p.level().dimension().location().toString().equals(WORLD)
                || !room.equals(Academy.hall(p)) || p.getX()<469 || p.getX()>=500 || p.getY()<231 || p.getY()>=240) return false;
        return "loot".equals(room)?p.getZ()>=-12 && p.getZ()<15:"team".equals(room) && p.getZ()>=28 && p.getZ()<55;
    }
    private static boolean station(ServerPlayer p,double z){
        double dx=p.getX()-484.5, dz=p.getZ()-z;
        return dx*dx+dz*dz<=8.0 && Math.abs(p.getY()-231)<1.6 && p.onGround();
    }
    private static void msg(ServerPlayer p,String s){p.sendSystemMessage(Component.literal("§e[白石学院] §f"+s));}
    private static boolean named(ItemStack a,String kind){
        return !a.isEmpty() && a.hasTag() && a.getTag().hasUUID(OWNER) && a.getTag().hasUUID(SERIAL) && kind.equals(a.getTag().getString(KIND));
    }
    private static boolean ours(ServerPlayer p,ItemStack a){
        return (named(a,SAMPLE)||named(a,GUN)) && a.getTag().getUUID(OWNER).equals(p.getUUID());
    }
    private static boolean live(ServerPlayer p,Session s,ItemStack a,String kind){
        return s!=null && named(a,kind) && (SAMPLE.equals(kind)?a.is(Items.ECHO_SHARD):true) &&
               a.getTag().getUUID(OWNER).equals(p.getUUID()) && a.getTag().getUUID(SERIAL).equals(s.token);
    }
    private static Session state(ServerPlayer p,String room){
        Session s=sessions.computeIfAbsent(p.getUUID(),k->new Session());
        int step=Academy.step(p);
        if(s.step!=step||!room.equals(s.hall)){
            s.step=step;s.hall=room;s.hold=0;s.securing=false;s.mainSample=false;s.signalled=false;
            s.reloadStart=-1;s.reloadBefore=0;s.modeStart=-1;s.scopeStart=null;
            if("loot".equals(room) && (step==0 || step==3))issue(p,s,step==0?SAMPLE:GUN);
            if("loot".equals(room) && step==1)s.mainSample=live(p,s,p.getMainHandItem(),SAMPLE);
            if("loot".equals(room) && tacz() && live(p,s,p.getMainHandItem(),GUN))NativeGun.baseline(s,p.getMainHandItem());
        }
        return s;
    }
    private static void done(ServerPlayer p,Session s,String id){
        if(!s.signalled){s.signalled=true;Academy.proof(p,id);}
    }
    private static ItemStack existing(ServerPlayer p,String kind){
        Inventory inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){ItemStack a=inv.getItem(i);if(named(a,kind)&&ours(p,a))return a;}
        for(int i=1;i<=4;i++){ItemStack a=p.inventoryMenu.getSlot(i).getItem();if(named(a,kind)&&ours(p,a))return a;}
        ItemStack c=p.containerMenu.getCarried();
        return named(c,kind)&&ours(p,c)?c:ItemStack.EMPTY;
    }
    private static void issue(ServerPlayer p,Session s,String kind){
        if(p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty())return;
        ItemStack old=existing(p,kind);
        if(!old.isEmpty())return; // Never mint a second loan, including one held on the cursor/offhand.
        Inventory inv=p.getInventory();
        int slot=inv.selected;
        if(!inv.getItem(slot).isEmpty()){
            slot=-1;
            for(int i=0;i<9;i++)if(inv.getItem(i).isEmpty()){slot=i;break;}
        }
        if(slot<0){msg(p,"快捷栏没有空位；学院不会覆盖已有物品。");return;}
        ItemStack a;
        if(GUN.equals(kind)){
            if(!tacz()){msg(p,"本服未加载 TaCZ，枪械实训未计分。");return;}
            a=NativeGun.make(s.step==3);
            if(a.isEmpty()){msg(p,"未找到演示枪的数据包，枪械实训未计分。");return;}
        }else a=new ItemStack(Items.ECHO_SHARD);
        a.setHoverName(Component.literal(GUN.equals(kind)?"学院演示枪 · 禁止发射":"补给交接牌 · 仅供换手与丢弃"));
        var n=a.getOrCreateTag();n.putUUID(OWNER,p.getUUID());n.putUUID(SERIAL,s.token);n.putString(KIND,kind);
        inv.setItem(slot,a);inv.setChanged();p.inventoryMenu.broadcastChanges();
        msg(p,"请选快捷栏第 "+(slot+1)+" 格："+(GUN.equals(kind)?"演示枪只用于换弹、改装和切换模式。":"这块练习牌不是战利品，不用动自己的装备。"));
    }
    public static void prepare(ServerPlayer p){
        if(here(p,"loot")){
            var s=state(p,"loot");
            if(s.step>=0 && s.step<=2)issue(p,s,SAMPLE);
            if(s.step>=3 && s.step<=5)issue(p,s,GUN);
        }else if(here(p,"team"))state(p,"team");
    }
    public static void leave(ServerPlayer p){
        sessions.remove(p.getUUID());
        Inventory inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(ours(p,inv.getItem(i)))inv.setItem(i,ItemStack.EMPTY);
        for(int i=1;i<=4;i++)if(ours(p,p.inventoryMenu.getSlot(i).getItem()))p.inventoryMenu.getSlot(i).set(ItemStack.EMPTY);
        if(ours(p,p.containerMenu.getCarried()))p.containerMenu.setCarried(ItemStack.EMPTY);
        inv.setChanged();p.containerMenu.broadcastChanges();
    }
    public static void tick(ServerPlayer p){
        if(here(p,"loot")){
            Session s=state(p,"loot");
            if(s.signalled)return;
            if(s.step==1){
                s.mainSample|=live(p,s,p.getMainHandItem(),SAMPLE);
                if(s.mainSample && live(p,s,p.getOffhandItem(),SAMPLE))done(p,s,"loot_offhand");
            }else if(s.step>=3 && s.step<=5 && tacz() && live(p,s,p.getMainHandItem(),GUN)){
                NativeGun.tick(p,s,p.getMainHandItem());
            }
        }else if(here(p,"team")){
            Session s=state(p,"team");
            if((s.step==2||s.step==3) && !s.signalled){
                double z=s.step==2?34.5:48.5;
                if(p.tickCount%12==0) p.serverLevel().sendParticles(p,ParticleTypes.HAPPY_VILLAGER,false,484.5,231.65,z,4,.45,.12,.45,0);
                if(s.step==3 && s.securing){
                    if(!station(p,z)||p.tickCount-s.lastHoldTick>1){s.securing=false;s.hold=0;msg(p,"已离开目标圈，模拟占点中断。");}
                    else if(p.tickCount!=s.lastHoldTick && ++s.hold>=40){s.securing=false;done(p,s,"team_secure");}
                    else if(s.hold%10==0)p.displayClientMessage(Component.literal("§6模拟占点 "+s.hold*100/40+"%"),true);
                    s.lastHoldTick=p.tickCount;
                }
            }
        }else{
            Session s=sessions.get(p.getUUID());
            if(s!=null){s.securing=false;s.hold=0;s.reloadStart=-1;}
        }
    }
    public static boolean interact(ServerPlayer p){
        if(here(p,"loot")){
            prepare(p);
            int step=Academy.step(p);
            String[] guide={"打开背包，找到学院发的补给交接牌，再关闭背包。","选中交接牌，用换手键（默认 F）把它移至副手。",
              "再按换手键把牌换回，选中它后用丢弃键（默认 Q）上交；不会生成掉落。",
              "选中空的演示枪，用换弹键（本整合包默认 F），等装填完成。禁止试射。",
              "持演示枪，不瞄准，按改装键（默认 I），进入瞄具栏，选装一种新的虚拟瞄具。只打开界面不会计分。",
              "退出改装界面，持演示枪，用射击模式键（默认 H）切换单发／连发。"};
            if(step>=0&&step<guide.length)msg(p,guide[step]);
            return true;
        }
        if(!here(p,"team"))return false;
        Session s=state(p,"team");
        switch(s.step){
            case 0->msg(p,"用玩家列表键（默认 Tab）查看队伍，再松开。此处不加入真实队伍。");
            case 1->msg(p,"打开地图，找到北面的蓝色集合位和南面的金色目标位，然后回到场地。");
            case 2->{if(station(p,34.5))done(p,s,"team_rally");else msg(p,"到北侧蓝线正中（484 / 231 / 34），右键地面或使用 /academy practice 集合。");}
            case 3->{
                if(!station(p,48.5))msg(p,"去南侧金线正中（484 / 231 / 48），右键地面或使用 /academy practice 后守住 2 秒。");
                else if(!s.securing && !s.signalled){s.securing=true;s.hold=0;s.lastHoldTick=p.tickCount;msg(p,"模拟占点开始，留在金线中央两秒。");}
            }
        }
        return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public void stationClick(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND||!here(p,"team"))return;
        int step=Academy.step(p);if(step!=2&&step!=3)return;
        BlockPos b=e.getPos();int z=step==2?34:48;
        if(Math.abs(b.getX()-484)<=2 && Math.abs(b.getZ()-z)<=2 && b.getY()==230 && station(p,z+.5)){
            e.setCanceled(true);interact(p);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public void toss(ItemTossEvent e){
        ItemStack a=e.getEntity().getItem();
        if(!named(a,SAMPLE)&&!named(a,GUN))return;
        // Forge has taken this stack out of its slot. Only our synthetic item is consumed.
        // No reinsertion, no drop entity and no attempt to touch any normal property.
        e.setCanceled(true);
        if(!(e.getPlayer() instanceof ServerPlayer p) || !here(p,"loot"))return;
        Session s=state(p,"loot");
        if(s.step==2 && live(p,s,a,SAMPLE))done(p,s,"loot_discard");
        else if(ours(p,a)){s.reloadStart=-1;s.scopeStart=null;s.modeStart=-1;msg(p,"练习物已收回；如还需要，可用 /academy practice 重新领取。");}
    }
    /** Lazily loaded: non-gun halls and the safe-keep path work without TaCZ classes. */
    public static final class NativeGun {
        private static final com.tacz.guns.api.item.attachment.AttachmentType OPTIC=com.tacz.guns.api.item.attachment.AttachmentType.SCOPE;
        static ItemStack make(boolean reload){
            ItemStack a=com.tacz.guns.api.item.builder.GunItemBuilder.create().setId(new ResourceLocation("tacz","m4a1"))
                .setAmmoCount(0).setAmmoInBarrel(false).setFireMode(com.tacz.guns.api.item.gun.FireMode.SEMI).build();
            var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(a);
            if(gun==null)return ItemStack.EMPTY;
            gun.setMaxDummyAmmoAmount(a,4);gun.setDummyAmmoAmount(a,reload?4:0);
            return a;
        }
        static String optic(ItemStack a,com.tacz.guns.api.item.IGun gun){
            var lens=gun.getAttachment(a,OPTIC);
            if(lens.isEmpty() || !com.tacz.guns.util.VirtualOemAttachment.isMarked(lens))return "";
            return String.valueOf(gun.getAttachmentId(a,OPTIC));
        }
        static void baseline(Session s,ItemStack a){
            var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(a);if(gun==null)return;
            if(s.step==4 && s.scopeStart==null)s.scopeStart=optic(a,gun);
            if(s.step==5 && s.modeStart<0)s.modeStart=gun.getFireMode(a).ordinal();
        }
        static void tick(ServerPlayer p,Session s,ItemStack a){
            var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(a);if(gun==null)return;
            baseline(s,a);
            if(s.step==3 && s.reloadStart>=0 && p.tickCount-s.reloadStart<=160 &&
                     gun.getCurrentAmmoCount(a)+(gun.hasBulletInBarrel(a)?1:0)>s.reloadBefore){
                gun.setDummyAmmoAmount(a,0);gun.setCurrentAmmoCount(a,0);gun.setBulletInBarrel(a,false);
                p.inventoryMenu.broadcastChanges(); done(p,s,"loot_reload");
            }else if(s.step==4){String optic=optic(a,gun);if(!optic.isEmpty()&&!optic.equals(s.scopeStart))done(p,s,"loot_refit");}
            else if(s.step==5 && gun.getFireMode(a)!=com.tacz.guns.api.item.gun.FireMode.UNKNOWN && s.modeStart!=gun.getFireMode(a).ordinal())done(p,s,"loot_mode");
        }
        @SubscribeEvent(priority=EventPriority.LOWEST)
        public void reload(com.tacz.guns.api.event.common.GunReloadEvent e){
            ItemStack a=e.getGunItemStack();if(!named(a,GUN))return;
            if(!(e.getEntity() instanceof ServerPlayer p))return;
            if(!here(p,"loot") || Academy.step(p)!=3){e.setCanceled(true);return;}
            var s=state(p,"loot");var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(a);
            if(gun==null||!live(p,s,a,GUN)||a!=p.getMainHandItem()){e.setCanceled(true);return;}
            s.reloadBefore=gun.getCurrentAmmoCount(a)+(gun.hasBulletInBarrel(a)?1:0);s.reloadStart=p.tickCount;
        }
        @SubscribeEvent(priority=EventPriority.HIGHEST) public void noShooting(com.tacz.guns.api.event.common.GunShootEvent e){if(named(e.getGunItemStack(),GUN))e.setCanceled(true);}
        @SubscribeEvent(priority=EventPriority.HIGHEST) public void noFire(com.tacz.guns.api.event.common.GunFireEvent e){if(named(e.getGunItemStack(),GUN))e.setCanceled(true);}
        @SubscribeEvent(priority=EventPriority.HIGHEST) public void noMelee(com.tacz.guns.api.event.common.GunMeleeEvent e){if(named(e.getGunItemStack(),GUN))e.setCanceled(true);}
    }
}