package pvp.training;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraftforge.fml.ModList;

/** Optional pack integrations stay isolated so a server without TaCZ can load the armory. */
final class TrialShelf {
    static final String SEAL="AureliaRangeTicket";
    static final String MARK = "AureliaRangeLoan";
    static final String[] IDS = "glock_17 hk_mp5a5 m870 ak47 m4a1 hk416d scar_l sks_tactical ai_awp m700 svd scar_h m249 pkm".split(" ");
    static final String[] GROUP = {"手枪","冲锋","霰弹","步枪","步枪","步枪","步枪","精射","狙击","狙击","精射","步枪","支援","支援"};
    static final String[] SCROLL = "teleport binding demon revival swap".split(" ");
    static final String[] NOTE = {"传送 · 需要活跃对局的敌人","禁锢 · 需要活跃对局的敌人","恶魔 · 需要活跃对局的敌人","复活 · 需要对局内已阵亡的队友","换队 · 可能修改真实队伍"};
    static final String[] ARMOR = "iron_helmet iron_chestplate iron_leggings iron_boots".split(" ");
    static boolean owned(ServerPlayer p,ItemStack a){ return Training.loan(a) && a.getTag().getBoolean(MARK) && p.getUUID().equals(a.getTag().getUUID(Training.LOAN)); }
    static void clear(ServerPlayer p){
        var state=Training.sessions.get(p.getUUID()); if(state!=null){state.rangeTicket=null;state.rangeModel=null;}
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++) if(owned(p,inv.getItem(i))) inv.setItem(i,ItemStack.EMPTY);
        if(owned(p,p.containerMenu.getCarried()))p.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=1;i<=4;i++)if(owned(p,p.inventoryMenu.getSlot(i).getItem()))p.inventoryMenu.getSlot(i).set(ItemStack.EMPTY);
        inv.setChanged();
    }
    static final String[] SNACKS={"apple_pie_slice","chocolate_pie_slice","sweet_berry_cheesecake_slice","chicken_sandwich","bacon_sandwich","hamburger"};
    static final int[] SNACK_SLOTS={36,37,38,42,43,44};
    static void snacks(Panel ui){
        for(int i=0;i<SNACKS.length;i++){String id="farmersdelight:"+SNACKS[i];
            if(Armory.icon(id,Items.AIR)!=Items.AIR) ui.s.armory.offer(ui,SNACK_SLOTS[i],id,2);
        }
    }
    static void info(Panel ui){
        ui.button(4,Items.WRITABLE_BOOK,"§6战场限定 · 此页只展示规则，不发实物",null);
        for(int i=0;i<SCROLL.length;i++) ui.button(11+i,Armory.icon("pvpbattle:"+SCROLL[i]+"_scroll",Items.PAPER),"§e"+NOTE[i],null);
        ui.button(30,Items.GOLDEN_HELMET,"§7君王王冠 · 会接管背包和阵营，不在武库开放",null);
        ui.button(39,Items.COMMAND_BLOCK,"§7独立试服 · 管理员 /eclipseking on 试用，/eclipseking off 退出",null);
        ui.button(32,Items.FIRE_CHARGE,"§7范围爆炸、背包供弹与持久召唤物不作靶场借物",null);
    }
    static void range(Panel ui){
        ui.button(4,Items.TARGET,"§6一次一件 · 换样或切换职业时收回旧借物",null);
        if(!ModList.get().isLoaded("tacz")){ui.button(22,Items.BARRIER,"§7未安装射击模组",null);return;}
        for(int i=0;i<IDS.length;i++){
            final int k=i;int slot=10+(i/7)*9+i%7;
            ItemStack stack=Guns.make(i);if(stack.isEmpty()){ui.button(slot,Items.BARRIER,"§7当前资源包缺少 "+IDS[i],null);continue;}
            stack.setHoverName(stack.getHoverName().copy().append(" §7· "+GROUP[i]+"试用"));
            ui.getSlot(slot).set(stack); ui.buttons[slot]=()->Guns.issue(ui.s,k);
        }
        ui.button(31,Items.ARROW,"§b补满手持试用枪备弹 · 上限 6 个基础弹匣",()->Guns.refill(ui.s));
        ui.button(40,Items.HOPPER,"§e只归还本人的靶场借物",()->{clear(ui.s.player);ui.s.msg("§a已归还靶场借物。");});
    }
    static final class Guns {
        static ItemStack make(int index){
            var id=ResourceLocation.parse("tacz:"+IDS[index]);var entry=com.tacz.guns.api.TimelessAPI.getCommonGunIndex(id);
            if(entry.isEmpty())return ItemStack.EMPTY;
            var data=entry.get().getGunData();
            if(data.getAmmoAmount()<=0 || data.getFireModeSet().isEmpty())return ItemStack.EMPTY;
            int cap=data.getAmmoAmount();
            var stack=com.tacz.guns.api.item.builder.GunItemBuilder.create().setId(id).setAmmoCount(cap).setAmmoInBarrel(false).setFireMode(data.getFireModeSet().get(0)).build();
            var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(stack);if(gun==null)return ItemStack.EMPTY;
            gun.setMaxDummyAmmoAmount(stack,cap*3);gun.setDummyAmmoAmount(stack,cap*3);
            // No personal physical attachment may be installed and then lost when the loan is reclaimed.
            gun.setAttachmentLock(stack,true);
            return stack;
        }
        static boolean live(Practice s){return s!=null&&Training.sessions.get(s.player.getUUID())==s&&Training.allowed(s.player)&&!s.armory.transformed()&&!s.games.active()&&!s.arena.active();}
        static boolean valid(Practice s,ItemStack a){
            if(!live(s)||!owned(s.player,a)||s.rangeTicket==null||!a.getTag().hasUUID(SEAL)||!s.rangeTicket.equals(a.getTag().getUUID(SEAL)))return false;
            var g=com.tacz.guns.api.item.IGun.getIGunOrNull(a);
            return g!=null && g.useDummyAmmo(a) && g.getGunId(a).equals(s.rangeModel) && s.player.getMainHandItem()==a;
        }
        static boolean refill(Practice s){
            if(!live(s))return false;
            var p=s.player;var a=p.getMainHandItem();
            if(!valid(s,a)){s.msg("§e请主手拿着你借的试用枪，再点补给。");return false;}
            var g=com.tacz.guns.api.item.IGun.getIGunOrNull(a);
            var idx=com.tacz.guns.api.TimelessAPI.getCommonGunIndex(s.rangeModel);
            if(idx.isEmpty())return false;
            int cap=idx.get().getGunData().getAmmoAmount()*6;
            if(cap<=0)return false;
            if(g.getDummyAmmoAmount(a)>=cap){s.msg("§7训练备弹已满。");return false;}
            g.setMaxDummyAmmoAmount(a,cap);g.setDummyAmmoAmount(a,cap);
            p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();s.msg("§b已补满训练备弹："+cap+"，当前弹匣和配件不变。");return true;
        }
        static boolean issue(Practice s,int index){
            ServerPlayer p=s.player;
            if(!live(s)){s.msg("§e请先结束变身、比赛或专项挑战再借用。");return false;}
            ItemStack next=make(index);if(next.isEmpty())return false;
            var inv=p.getInventory();int pos=-1;
            if(owned(p,p.containerMenu.getCarried())){s.msg("§e请把鼠标上的借物放回背包。");return false;}
            for(int i=0;i<inv.getContainerSize();i++)if(owned(p,inv.getItem(i))){pos=i;break;}
            if(pos<0)pos=inv.getFreeSlot();
            if(pos<0){s.msg("§e背包已满，请先腾一格。");return false;}
            clear(p);s.rangeTicket=java.util.UUID.randomUUID();var gun=com.tacz.guns.api.item.IGun.getIGunOrNull(next);s.rangeModel=gun.getGunId(next);
            next.getOrCreateTag().putUUID(SEAL,s.rangeTicket);
            // Only unlock when the validated virtual path is installed; never spend a player's physical attachments.
            gun.setAttachmentLock(next,!ModList.get().isLoaded("aureliavirtualrefit"));
            next.getOrCreateTag().putBoolean(MARK,true);next.getOrCreateTag().putUUID(Training.LOAN,p.getUUID());
            inv.setItem(pos,next);s.issued.add(next.getItem());inv.setChanged();p.inventoryMenu.broadcastChanges();
            p.sendSystemMessage(Component.literal("§a已借用：").append(next.getHoverName()).append(" §7· 手持试用枪按改装键（默认 I）；/train 靶场装备可补满备弹"));return true;
        }
    }
}
