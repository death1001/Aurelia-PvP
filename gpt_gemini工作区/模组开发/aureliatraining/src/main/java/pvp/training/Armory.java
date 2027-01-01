package pvp.training;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;
import pvp.classskills.ClassSkillsAPI;
import top.theillusivec4.curios.api.CuriosApi;

final class Armory {
    static final String[] CATEGORIES={"神兵武器","防具装备","魔法饰品","变身装置","传奇圣物","特殊召唤","机动装备","娱乐道具"};
    static final String[] SLOTS="ring bracelet hands body necklace head back belt charm curio".split(" ");
    static final String[] GEMS=("bloodhunt_ring thunder_verdict_ring timesand_bracelet astral_echo_bracelet shieldbreaker_knuckles flamechain_gauntlets "+
        "arrowward_brooch azure_mirror_emblem purity_pendant desperation_heartlock shadowseer_circlet starvault_crown windrider_cape meteor_warcloak "+
        "purifier_belt arcane_engine_belt crimson_bounty_charm phantom_decoy_charm concord_sigil hyper_morph_core").split(" ");
    static final String[] DEVICES="ironman:transformer hulk:morpher captainamerica:morpher spiderman:transform_item saiyan:saiyan_morpher taotie:taotie_morpher witherstorm:wither_storm_morpher joker:transformer thanos:morpher".split(" ");
    static final String[] FOOD="ironman:energy hulk:buffet_fried_rice captainamerica:ration spiderman:latiao saiyan:moonlight - - joker:chocolate thanos:raccoon_driftwood".split(" ");
    static final String[] MANAGER="ironman.item.IronManArmor hulk.item.HulkArmor captainamerica.item.CaptainAmericaArmor spiderman.item.SpiderArmor saiyan.ability.SaiyanManager taotie.TaotieManager witherstorm.WitherStormManager joker.item.JokerArmor thanos.item.ThanosMorphStorage".split(" ");
    static final String[] STONES="power space reality soul time mind".split(" ");
    static final String GLOVE="infinitygauntlet:infinity_gauntlet", MINI="zulan_titan:zulan_mini_summoner";
    static final String[] FUN="banquet67:banquet_invitation banquet67:chocolate_sausage_noodles banquet67:arctic_shell flashbang:flashbang geminiitems:pill minecraft:golden_carrot".split(" ");
    static String stone(int i){return "infinitygauntlet:"+STONES[i]+"_stone";}
    static String gem(int i){return "aureliacurios:"+GEMS[i];}
    static Item item(String name){
        return ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(name));
    }
    static Item icon(String name,Item fallback){
        var a=item(name);return a==null||a==Items.AIR?fallback:a;
    }
    static boolean permitted(String name){
        return Arrays.asList(FOOD).contains(name)||Arrays.asList(DEVICES).contains(name)||GLOVE.equals(name)
            || Arrays.stream(STONES).anyMatch(k->name.equals("infinitygauntlet:"+k+"_stone"));
    }
    final Practice s;
    final ServerPlayer p;
    int form=-1;
    List<ItemStack> armor=List.of();
    Entity mini;
    long snapAt;
    Armory(Practice session){s=session;p=s.player;}
    void paint(Panel ui){
        if(ui.page==15 && s.arena.active()){
            ui.buttons[45]=null;ui.getSlot(45).set(ItemStack.EMPTY);
            ui.buttons[47]=null;ui.getSlot(47).set(ItemStack.EMPTY);
            ui.link(49,Items.SPECTRAL_ARROW,"返回对战",7);
        }else{
            ui.button(47,Items.CHEST,"§e归还全部借物并解除变身",()->Training.reclaim(p,true));
            if(ui.page==2){
                String[] icons={Panel.KIT[8],Panel.KIT[19],gem(0),DEVICES[0],GLOVE,MINI,Panel.KIT[17],FUN[0]};
                Item[] alt={Items.BOW,Items.DIAMOND_CHESTPLATE,Items.AMETHYST_SHARD,Items.BEACON,Items.TOTEM_OF_UNDYING,Items.END_CRYSTAL,Items.ELYTRA,Items.CAKE};
                for(int i=0;i<8;i++)ui.link(10+i%4*2+i/4*18,icon(icons[i],alt[i]),CATEGORIES[i],12+i);
                ui.button(4,Items.BOOK,"§6选择分类 · 饰品直接穿戴 · 装置直接变身",null);
                ui.link(39,Items.CROSSBOW,"靶场装备 · 战利品同款",20);
                ui.link(41,Items.WRITTEN_BOOK,"战场限定 · 卷轴与王冠说明",21);
                if(transformed())ui.button(51,Items.MILK_BUCKET,"§e解除变身",this::stop);
                return;
            }
            ui.link(49,Items.SPECTRAL_ARROW,"返回武库",2);
        }
        switch(ui.page){
            case 12->{
                for(int i=0;i<16;i++)offer(ui,9+i,Panel.KIT[i],i==15?64:1);
                offer(ui,25,"captainamerica:shield",1);
            }
            case 13->{for(int i=18;i<26;i++)offer(ui,10+i-18,Panel.KIT[i],1);offer(ui,22,Panel.KIT[14],1);
                for(int i=0;i<TrialShelf.ARMOR.length;i++)offer(ui,28+i,"minecraft:"+TrialShelf.ARMOR[i],1);}
            case 20->TrialShelf.range(ui);
            case 21->TrialShelf.info(ui);
            case 14->jewels(ui);
            case 15->{
                for(int i=0;i<9;i++){
                    int k=i;
                    action(ui,9+i,DEVICES[i],"点击变身 · 下方为补给",()->transform(k));
                    if(!FOOD[i].equals("-"))offer(ui,18+i,FOOD[i],8);
                }
                ui.button(31,Items.MILK_BUCKET,"§a解除变身 · 恢复试用职业",this::stop);
                int active=activeForm();ui.button(4,active<0?Items.BOOK:item(DEVICES[active]),"§6上排变身 · 下排补给 · /train 返回",null);
            }
            case 16->{
                for(int i=0;i<6;i++)offer(ui,10+i+(i>=3?1:0),stone(i),1);
                offer(ui,13,GLOVE,1);
                ui.button(31,Items.NETHERITE_INGOT,"§6借齐六颗宝石与手套 · 主手右键仅作用于本人假人",()->{
                    for(int i=0;i<6;i++)borrow(stone(i),1);
                    borrow(GLOVE,1);
                });
            }
            case 17->{
                offer(ui,11,MINI,1);offer(ui,15,"zulan_titan:zulan_reactor_core",1);
                ui.button(31,Items.LEAD,"§e召回微型泰坦 · 每人限一只",this::recall);
            }
            case 18->{action(ui,11,Panel.KIT[16],"试戴双钩 · 不占快捷栏",this::equipMovement);offer(ui,13,Panel.KIT[17],1);offer(ui,15,"qinggong:eagle_chestplate",1);ui.link(31,Items.ELYTRA,"御风航道与竞速",8);}
            case 19->{
                TrialShelf.snacks(ui);
                for(int i=0;i<FUN.length;i++)offer(ui,10+i+(i>=3?1:0),FUN[i],i==0?1:8);
                for(int i=0;i<FOOD.length;i++)if(!FOOD[i].equals("-"))offer(ui,27+i,FOOD[i],8);
                ui.link(40,icon(DEVICES[7],Items.CAKE),"宴会邀请函需小丑或蜘蛛侠形态",15);
            }
        }
    }
    void action(Panel ui,int slot,String name,String hint,Runnable fn){
        Item a=icon(name,Items.BARRIER);
        if(a==Items.BARRIER){ui.button(slot,a,"§c未安装 "+name,null);return;}
        ui.button(slot,a,hint,fn);
        // Keep the translatable name on the client, including on a dedicated server.
        ui.getSlot(slot).getItem().setHoverName(a.getDescription().copy().append(" §7· "+hint));
    }
    boolean equipMovement(){
        if(!Training.allowed(p))return false;
        var item=item("arcanegrapple:grapple");
        var handler=CuriosApi.getCuriosInventory(p).resolve().map(a->a.getCurios().get("odm_gear")).orElse(null);
        var old=net.minecraftforge.fml.ModList.get().getModContainerById("arcanegrapple");
        var root=p.server.getCommands().getDispatcher().getRoot().getChild("arcanegrapple");
        if(handler==null && item!=null && item!=Items.AIR && (root==null||root.getChild("equip")==null)
                && old.map(c->c.getModInfo().getVersion().getMajorVersion()==1).orElse(false))
            return p.getInventory().contains(new ItemStack(item))||Training.lend(s,item,1);
        if(item==null||item==Items.AIR||handler==null||handler.getStacks().getSlots()<1){
            s.msg("§e未安装配套的双钩机动槽。");return false;
        }
        var slot=handler.getStacks();
        var current=slot.getStackInSlot(0);
        if(!current.isEmpty()){
            if(current.is(item) && (!Training.loan(current)||p.getUUID().equals(current.getTag().getUUID(Training.LOAN))))return true;
            s.msg("§e机动槽已有装备，未替换。");return false;
        }
        var loan=new ItemStack(item);
        loan.getOrCreateTag().putUUID(Training.LOAN,p.getUUID());
        if(!slot.isItemValid(0,loan)){s.msg("§e机动槽不接受此装置。");return false;}
        slot.setStackInSlot(0,loan);s.issued.add(item);
        s.msg("§b双钩已装入机动槽，离场归还。");return true;
    }
    void offer(Panel ui,int slot,String name,int count){
        action(ui,slot,name,"借用 / 补充",()->borrow(name,count));
        var stack=ui.getSlot(slot).getItem();stack.setCount(Math.min(count,stack.getMaxStackSize()));
    }
    boolean borrow(String name,int count){
        Item a=item(name);
        if(a==null||a==Items.AIR||!Training.lend(s,a,Math.min(count,a.getMaxStackSize())))return false;
        if(a instanceof BowItem||a instanceof CrossbowItem||name.startsWith("starbolt:")||name.startsWith("crescentbow:"))Training.lend(s,Items.ARROW,64);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§a已借用或补充 ").append(a.getDescription()));
        return true;
    }

    static final String STASH="TrainingCurioOriginalsV1";
    static final String SAVE="TrainingCuriosV1";
    static final String[] BUILDS={"近战吸血","法术爆发","破盾追击","远程防御","净化支援","变身强化"};
    static final int[][] SETS={{0,5,9,13,16},{1,3,11,15},{2,4,10,12},{6,8,12,17},{7,8,14,18},{3,9,13,19}};
    void jewels(Panel ui){
        for(int i=0;i<20;i++){
            int k=i,slot=9+i/10*18+i%10/2+(i%2)*9+1;
            boolean on=worn(i);
            action(ui,slot,gem(i),on?"已佩戴 · 点击卸下":"点击佩戴或替换",()->equip(k,true));
            if(on)ui.getSlot(slot).getItem().enchant(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING,1);
        }
        for(int i=0;i<6;i++){
            int k=i;
            ui.button(16+i%2+i/2*9,icon(gem(SETS[i][0]),Items.BOOK),"§6套装 · "+BUILDS[i],()->apply(SETS[k]));
        }
        ui.button(4,Items.BOOK,"§6上下成对 · 同槽二选一 · 右侧六套预设",null);
        ui.button(43,Items.WRITABLE_BOOK,"§b保存当前饰品组合",()->{
            Bridge.prefs(p).putIntArray(SAVE,java.util.stream.IntStream.range(0,20).filter(this::worn).toArray());
            s.msg("§a已保存个人饰品组合。");
        });
        ui.button(44,Items.ENCHANTED_BOOK,"§b穿戴个人组合",()->{
            var tag=Bridge.prefs(p);
            if(tag.contains(SAVE))apply(tag.getIntArray(SAVE));else s.msg("§e请先保存组合。");
        });
        ui.button(51,Items.SHEARS,"§e卸下训练饰品",()->clearJewels(p,false));
    }
    boolean worn(int i){
        var h=CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().get(SLOTS[i/2]);
        if(h==null||h.getStacks().getSlots()==0)return false;
        var a=h.getStacks().getStackInSlot(0);
        return Training.loan(a)&&a.is(item(gem(i)));
    }
    void equip(int i,boolean toggle){
        if(i<0||i>=20||icon(gem(i),Items.AIR)==Items.AIR)return;
        var h=CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getCurios().get(SLOTS[i/2]);
        if(h==null||h.getStacks().getSlots()==0){s.msg("§e缺少饰品槽 "+SLOTS[i/2]);return;}
        var list=h.getStacks();
        var old=list.getStackInSlot(0);
        var data=Bridge.prefs(p);
        String key=SLOTS[i/2];
        if(!old.isEmpty()&&!Training.loan(old)){
            var originals=data.getCompound(STASH);
            if(originals.contains(key)){s.msg("§e请先腾出原饰品槽。");return;}
            originals.put(key,old.save(new net.minecraft.nbt.CompoundTag()));
            data.put(STASH,originals);
        }
        var a=new ItemStack(item(gem(i)));a.getOrCreateTag().putUUID(Training.LOAN,p.getUUID());
        if(toggle&&worn(i)){
            list.setStackInSlot(0,ItemStack.EMPTY);
            restore(p,key,list);
        }else list.setStackInSlot(0,a);
    }
    static void restore(ServerPlayer p,String key,net.minecraftforge.items.IItemHandlerModifiable list){
        var data=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if(!data.contains(STASH))return;
        var originals=data.getCompound(STASH);
        if(!originals.contains(key)||list.getSlots()==0)return;
        var stack=ItemStack.of(originals.getCompound(key));
        if(stack.isEmpty())return;
        if(list.getStackInSlot(0).isEmpty())list.setStackInSlot(0,stack);
        else {
            int free=p.getInventory().getFreeSlot();
            if(free<0)return;
            p.getInventory().setItem(free,stack);
        }
        originals.remove(key);
        if(originals.isEmpty())data.remove(STASH);
    }
    void apply(int[] ids){clearJewels(p,false);for(int i:ids)equip(i,false);}
    private static void clearSlots(net.minecraftforge.items.IItemHandlerModifiable list){
        for(int i=0;i<list.getSlots();i++)if(Training.loan(list.getStackInSlot(i)))list.setStackInSlot(i,ItemStack.EMPTY);
    }
    static void clearJewels(ServerPlayer p){clearJewels(p,true);}
    static void clearJewels(ServerPlayer p,boolean clearMovement){
        CuriosApi.getCuriosInventory(p).resolve().ifPresent(inv->inv.getCurios().forEach((key,h)->{
            if(!clearMovement && key.equals("odm_gear"))return;
            clearSlots(h.getStacks());
            clearSlots(h.getCosmeticStacks());
            restore(p,key,h.getStacks());
        }));
    }

    private static final String[] OVERRIDES=Arrays.stream(DEVICES).map(id->id.substring(0,id.indexOf(':')))
        .map(id->id.equals("saiyan")?"saiyan_form":id).toArray(String[]::new);
    static String overrideId(int i){return OVERRIDES[i];}
    int activeOverride(){
        for(int i=0;i<DEVICES.length;i++)if(ClassSkillsAPI.hasOverride(p,overrideId(i)))return i;
        return -1;
    }
    int activeForm(){return form>=0?form:activeOverride();}
    boolean transformed(){return activeForm()>=0;}
    void tick(){
        if(mini!=null&&mini.isRemoved())mini=null;
        if(form>=0&&!ClassSkillsAPI.hasOverride(p,overrideId(form)))stop();
    }
    void invoke(int idx,String name,Class<?> type,Object value)throws ReflectiveOperationException{
        Class<?> cls=Class.forName("pvp."+MANAGER[idx]);
        var method=type==null?cls.getDeclaredMethod(name,ServerPlayer.class):cls.getDeclaredMethod(name,ServerPlayer.class,type);
        method.setAccessible(true);
        if(type==null)method.invoke(null,p);else method.invoke(null,p,value);
    }
    boolean stop(){
        return stopFor(p,this);
    }
    static boolean stopFor(ServerPlayer p,Armory live){
        // The King owns a separate inventory journal, not a normal class override. End it first.
        try {
            if(p.getPersistentData().contains("eclipseking:trial_v1")) {
                if(!Boolean.TRUE.equals(Class.forName("pvp.eclipseking.Transformation")
                    .getMethod("finishTrainingTrial",ServerPlayer.class).invoke(null,p)))return false;

            }
        }catch(ReflectiveOperationException|LinkageError e){com.mojang.logging.LogUtils.getLogger().error("Training: king rollback unavailable",e);return false;}
        String current=ClassSkillsAPI.activeForm(p);
        int active=-1;for(int i=0;i<DEVICES.length;i++)if(DEVICES[i].startsWith(current+":")){active=i;break;}
        if(active<0 && !current.isEmpty())return false;
        if(active<0 && live!=null)active=live.activeForm();
        // Also check orphaned hero escrow with no HUD override.
        if(active<0)return ClassSkillsAPI.exitHeroForms(p);
        try{
            p.stopUsingItem();
            if(!ClassSkillsAPI.exitHeroForms(p)||!ClassSkillsAPI.activeForm(p).isEmpty())return false;
            var inv=p.getInventory();
            for(int i=0;i<inv.getContainerSize();i++){
                var a=inv.getItem(i);
                if(Training.loan(a)&&a.is(item(DEVICES[active])))inv.setItem(i,ItemStack.EMPTY);
            }
            if(live!=null && live.form>=0){
                // Move the original stacks back, never spawn copies from the snapshot.
                for(int i=0;i<live.armor.size();i++){
                    ItemStack old=live.armor.get(i);
                    if(old.isEmpty()||!inv.armor.get(i).isEmpty())continue;
                    for(int j=0;j<36;j++)if(ItemStack.matches(old,inv.items.get(j))){
                        inv.armor.set(i,inv.items.set(j,ItemStack.EMPTY));break;
                    }
                }
            }
            if(live!=null){live.armor=List.of();live.form=-1;live.s.sync();}
            p.inventoryMenu.broadcastChanges();return true;
        }catch(RuntimeException|LinkageError e){com.mojang.logging.LogUtils.getLogger().error("Training: hero rollback failed",e);return false;}
    }
    void error(Exception e){
        com.mojang.logging.LogUtils.getLogger().error("Training morph {}",form,e);
        s.msg("§c变身接口异常，详情已记录。");
    }
    void transform(int i){
        if(activeForm()==i){stop();return;}
        if(!stop()||transformed())return;
        var inv=p.getInventory();
        if(inv.items.stream().filter(ItemStack::isEmpty).count()<6){
            s.msg("§e请先预留六格背包空间，供变身装置、战甲及专属武器使用。");return;
        }
        var personal=inv.items.stream().filter(x->x.is(item(DEVICES[i]))&&!Training.loan(x)).findFirst().orElse(null);
        ItemStack a=personal;
        if(a==null){
            if(!Training.lend(s,item(DEVICES[i]),1))return;
            a=inv.items.stream().filter(x->Training.loan(x)&&x.is(item(DEVICES[i]))).findFirst().orElseThrow();
            armor=inv.armor.stream().map(ItemStack::copy).toList();
            form=i;
        }
        p.closeContainer();
        int slot=inv.items.indexOf(a);
        if(slot>=9)inv.pickSlot(slot);
        else inv.selected=slot;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(inv.selected));
        p.inventoryMenu.broadcastChanges();
        ClassSkillsAPI.clearOverride(p,Practice.ID);
        try{
            if(i==4){
                var cls=Class.forName("pvp.saiyan.SaiyanForm");
                invoke(i,"adminSetForm",cls,cls.getField("BASE").get(null));
            }else invoke(i,i==5?"activate":i==8?"activateFromMorpher":"toggle",ItemStack.class,a);
            if(!ClassSkillsAPI.hasOverride(p,overrideId(i))){
                stop();s.msg("§e装置尚未激活，请检查随身装备。");return;
            }
            s.msg("§b使用变身技能键 · /train → 武库可解除形态。");
        }catch(ReflectiveOperationException e){error(e);stop();}
    }
    void recall(){if(mini!=null){mini.discard();mini=null;}}
    boolean cleanup(){
        if(!stop())return false;
        cleanupAfterStop();return true;
    }
    void cleanupAfterStop(){
        recall();clearJewels(p);
        if(net.minecraftforge.fml.ModList.get().isLoaded("aureliacurios")){
            try{pvp.aureliacurios.CurioCombatHandler.clearTraining(p);}
            catch(NoSuchMethodError oldVersion){s.msg("§e请同步更新饰品模组以隔离训练冷却。");}
        }
    }
    boolean owns(ItemStack a,String id){
        return Training.loan(a)&&a.getTag().getUUID(Training.LOAN).equals(p.getUUID())&&a.is(item(id));
    }
    int snap(){
        if(!Training.allowed(p)||s.games.active()||s.arena.active()||!owns(p.getMainHandItem(),GLOVE))return 0;
        if(s.time()<snapAt){s.msg("§e训练响指冷却中。");return 0;}
        for(int i=0;i<6;i++){
            String id=stone(i);
            if(p.getInventory().items.stream().noneMatch(a->owns(a,id))&&!owns(p.getOffhandItem(),id)){
                s.msg("§e请先借齐六颗宝石。");return 0;
            }
        }
        if(s.targets.isEmpty())s.deploy(5,2,25);
        if(s.targets.isEmpty())return 0;
        snapAt=s.time()+100;
        int count=0;
        var targets=new ArrayList<>(s.targets);
        Collections.shuffle(targets);
        for(var t:targets.subList(0,(targets.size()+1)/2)){
            var m=t.mob();
            if(m.isAlive()&&m.hurt(p.damageSources().playerAttack(p),m.getMaxHealth()))count++;
        }
        s.msg("§d训练响指 · 命中 "+count+" 个个人假人 · 冷却 5 秒");
        return count;
    }
}
