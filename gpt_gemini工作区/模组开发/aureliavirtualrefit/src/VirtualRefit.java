package net.aurelia.virtualrefit;

import java.util.*;
import java.util.function.Supplier;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.advancement.GunRefitTrigger;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ServerMessageRefreshRefitScreen;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.util.VirtualOemAttachment;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod("aureliavirtualrefit")
public final class VirtualRefit {
    public static final String TOKEN="AureliaRefitToken";
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(new ResourceLocation("aureliavirtualrefit","main"),()->"1","1"::equals,"1"::equals);
    private record Session(ItemStack stack,int slot,UUID id) {}
    private static final Map<UUID,Session> selected=new HashMap<>();
    private static final Map<UUID,Long> cooldown=new HashMap<>();
    private static final Map<UUID,Long> lastAttempt=new HashMap<>();
    private static final net.minecraftforge.common.ForgeConfigSpec.Builder CONFIG_BUILDER=new net.minecraftforge.common.ForgeConfigSpec.Builder(); private static final net.minecraftforge.common.ForgeConfigSpec.IntValue COOLDOWN=CONFIG_BUILDER.comment("Successful virtual refit cooldown in game ticks (20 ticks = one second)").defineInRange("cooldownTicks",40,1,200); static {SniperBalance.define(CONFIG_BUILDER);} private static final net.minecraftforge.common.ForgeConfigSpec CONFIG=CONFIG_BUILDER.build();
    public VirtualRefit() { net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.SERVER,CONFIG);
        NET.registerMessage(0,Request.class,Request::encode,Request::decode,VirtualRefit::receive,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        MinecraftForge.EVENT_BUS.register(SniperBalance.class); MinecraftForge.EVENT_BUS.addListener(VirtualRefit::tick);
        MinecraftForge.EVENT_BUS.addListener(VirtualRefit::logout);
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent e){UUID id=e.getEntity().m_20148_(); selected.remove(id);cooldown.remove(id);lastAttempt.remove(id);}
    private static void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        UUID pid=p.m_20148_(); ItemStack stack=p.m_21205_(); int slot=p.m_150109_().f_35977_;
        if(IGun.getIGunOrNull(stack)==null||!p.m_6084_()||p.m_5833_()){selected.remove(pid);return;}
        Session s=selected.get(pid);
        if(s==null||s.stack()!=stack||s.slot()!=slot||!s.id().equals(token(stack))){
            UUID id=UUID.randomUUID();stack.m_41784_().m_128362_(TOKEN,id);
            selected.put(pid,new Session(stack,slot,id)); p.f_36095_.m_38946_();
        }
    }
    public static UUID token(ItemStack stack){return stack.m_41783_()!=null&&stack.m_41783_().m_128403_(TOKEN)?stack.m_41783_().m_128342_(TOKEN):new UUID(0,0);}
    public static ItemStack choice(ItemStack held,IGun gun,AttachmentType type,ResourceLocation id) {
        if(gun==null||type==null||type==AttachmentType.NONE||id==null||TimelessAPI.getCommonGunIndex(gun.getGunId(held)).isEmpty()||!gun.allowAttachmentType(held,type))return ItemStack.f_41583_;
        if(TimelessAPI.getCommonAttachmentIndex(id).filter(idx->idx.getType()==type).isEmpty())return ItemStack.f_41583_;
        ItemStack item=AttachmentItemBuilder.create().setId(id).build();
        if(IAttachment.getIAttachmentOrNull(item)==null||!gun.allowAttachment(held,item))return ItemStack.f_41583_;
        return item;
    }
    public record Request(int slot,UUID token,AttachmentType type,ResourceLocation attachment) {
        static void encode(Request r,FriendlyByteBuf b){b.writeByte(r.slot);b.m_130077_(r.token);b.writeByte(r.type.ordinal());b.writeBoolean(r.attachment!=null);if(r.attachment!=null)b.m_130085_(r.attachment);}
        static Request decode(FriendlyByteBuf b){int slot=b.readUnsignedByte();UUID token=b.m_130259_();int t=b.readUnsignedByte(); String raw=b.readBoolean()?b.m_130136_(256):null;ResourceLocation id=raw==null?null:ResourceLocation.m_135820_(raw);return new Request(slot,token,t>=AttachmentType.values().length||(raw!=null&&id==null)?AttachmentType.NONE:AttachmentType.values()[t],id);}
    }
    private static void receive(Request msg,Supplier<NetworkEvent.Context> ctx){var c=ctx.get(); c.enqueueWork(()->{var p=c.getSender();if(p!=null)apply(p,msg);});c.setPacketHandled(true);}
    public static boolean apply(ServerPlayer p, Request r){
        var inv=p.m_150109_(); UUID pid=p.m_20148_();long now=p.m_20194_().m_129921_();
        Long attempt=lastAttempt.put(pid,now); if(attempt!=null&&attempt==now)return false;
        if(r==null||r.slot<0||r.slot>8||r.slot!=inv.f_35977_||!p.m_6084_()||p.m_5833_()||p.f_36096_!=p.f_36095_||r.type==null||r.type==AttachmentType.NONE)return false;
        Session s=selected.get(pid); ItemStack held=p.m_21205_();
        if(s==null||s.stack()!=held||s.slot()!=r.slot||!s.id().equals(r.token)||!s.id().equals(token(held)))return false;
        IGun gun=IGun.getIGunOrNull(held);if(gun==null||gun.hasAttachmentLock(held)||!gun.allowAttachmentType(held,r.type))return false;
        if(now<cooldown.getOrDefault(pid,Long.MIN_VALUE)){p.m_5661_(Component.m_237115_("message.aureliavirtualrefit.cooldown"),true);return false;}
        var op=IGunOperator.fromLivingEntity(p);if(op.getSynIsAiming()||op.getSynAimingProgress()>0.05f||op.getSynIsBolting()||op.getSynReloadState().getStateType().isReloading()||op.getSynShootCoolDown()>0||op.getSynDrawCoolDown()>0)return false;
        ItemStack old=gun.getAttachment(held,r.type); ItemStack item=r.attachment==null?ItemStack.f_41583_:choice(held,gun,r.type,r.attachment);
        if(r.attachment!=null&&item.m_41619_())return false;
        if(r.attachment==null&&old.m_41619_())return false;
        if(!old.m_41619_()&&!VirtualOemAttachment.isMarked(old)&&inv.m_36062_()<0)return false;
        ItemStack before=held.m_41777_();
        // Prevent modifying an installed physical item into a free one without returning it exactly once.
        if(!old.m_41619_()&&!VirtualOemAttachment.isMarked(old)&&!inv.m_36054_(old))return false;
        if(r.attachment==null)gun.unloadAttachment(held,r.type);
        else {VirtualOemAttachment.mark(item);gun.installAttachment(held,item);}
        if(r.type==AttachmentType.EXTENDED_MAG)gun.dropAllAmmo(p,held);
        GunRefitTrigger.INSTANCE.trigger(p,before,held);
        AttachmentPropertyManager.postChangeEvent(p,held);
        cooldown.put(pid,now+COOLDOWN.get());p.f_36095_.m_38946_();NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(),p);
        return true;
    }
}