package net.aurelia.virtualrefit.mixins;
import net.aurelia.virtualrefit.VirtualRefit;
import java.util.*;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.*;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.InventoryAttachmentSlot;
import com.tacz.guns.client.gui.components.refit.GunAttachmentSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=GunRefitScreen.class,remap=false)
public abstract class RefitScreenMixin {
    @Unique private UUID aurelia$token;
    @Unique private int aurelia$slot;
    @Inject(method="m_7856_",at=@At("HEAD"),require=1,remap=false)
    private void aurelia$remember(CallbackInfo ci){
        var p=Minecraft.m_91087_().f_91074_; if(p!=null&&aurelia$token==null){aurelia$token=VirtualRefit.token(p.m_21205_());aurelia$slot=p.m_150109_().f_35977_;}
    }
    @Redirect(method="addInventoryAttachmentButtons",at=@At(value="INVOKE",target="Lcom/tacz/guns/api/item/IAttachment;getIAttachmentOrNull(Lnet/minecraft/world/item/ItemStack;)Lcom/tacz/guns/api/item/IAttachment;"),require=1,remap=false)
    private IAttachment aurelia$virtualNotInventory(ItemStack ignored){ return null; }
    @Inject(method="getVirtualOemAttachments",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$choices(ItemStack held, IGun gun, AttachmentType type, Set<ResourceLocation> exclude, CallbackInfoReturnable<List<ItemStack>> cb){
        var current=gun.getAttachmentId(held,type);
        var out=new ArrayList<ItemStack>();
        TimelessAPI.getAllCommonAttachmentIndex().stream().filter(e->e.getValue().getType()==type).sorted(Comparator.comparingInt((Map.Entry<ResourceLocation,com.tacz.guns.resource.index.CommonAttachmentIndex> e)->e.getValue().getSort()).thenComparing(e->e.getKey().toString())).forEach(e->{
            if(e.getKey().equals(current))return;
            var stack=VirtualRefit.choice(held,gun,type,e.getKey()); if(!stack.m_41619_())out.add(stack);
        });
        if(type==AttachmentType.SCOPE && net.aurelia.virtualrefit.SniperBalance.eligible(gun.getGunId(held))) out.sort(Comparator.comparingInt(stack -> net.aurelia.virtualrefit.SniperBalance.opticRank(IAttachment.getIAttachmentOrNull(stack).getAttachmentId(stack)))); cb.setReturnValue(out);
    }
    @Redirect(method="addInventoryAttachmentButtons",at=@At(value="INVOKE",target="Ljava/util/List;sort(Ljava/util/Comparator;)V"),require=1,remap=false)
    private void aurelia$nativeSort(List<Object> entries, Comparator<Object> original){
        var p=Minecraft.m_91087_().f_91074_;
        if(p!=null && RefitTransform.getCurrentTransformType()==AttachmentType.SCOPE){
            var held=p.m_21205_();var gun=IGun.getIGunOrNull(held);
            if(gun!=null && net.aurelia.virtualrefit.SniperBalance.eligible(gun.getGunId(held)))return;
        }
        entries.sort(original);
    }
    @Unique private static void aurelia$send(AttachmentType type,ResourceLocation id){
        var m=Minecraft.m_91087_(); if(!(m.f_91080_ instanceof GunRefitScreen)||m.f_91074_==null)return;
        var mix=(RefitScreenMixin)(Object)m.f_91080_;
        if(mix.aurelia$token==null||!mix.aurelia$token.equals(VirtualRefit.token(m.f_91074_.m_21205_()))||mix.aurelia$slot!=m.f_91074_.m_150109_().f_35977_)return;
        VirtualRefit.NET.sendToServer(new VirtualRefit.Request(mix.aurelia$slot,mix.aurelia$token,type,id));
    }
    @Inject(method="lambda$addInventoryAttachmentButtons$11",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$install(LocalPlayer p,Inventory i,AttachmentType type,Button button,CallbackInfo ci){
        ci.cancel(); ItemStack stack=((InventoryAttachmentSlot)button).getItemStack();IAttachment a=IAttachment.getIAttachmentOrNull(stack);
        if(a!=null)aurelia$send(type,a.getAttachmentId(stack));
    }
    @Inject(method="lambda$addAttachmentTypeButtons$17",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private static void aurelia$remove(GunAttachmentSlot slot,Inventory i,LocalPlayer p,Button button,CallbackInfo ci){
        ci.cancel(); if(!slot.getAttachmentItem().m_41619_())aurelia$send(RefitTransform.getCurrentTransformType(),null);
    }
}