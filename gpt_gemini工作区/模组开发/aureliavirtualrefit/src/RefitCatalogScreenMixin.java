package net.aurelia.virtualrefit.mixins;

import java.util.Iterator;
import java.util.List;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.animation.screen.RefitTransform;
import com.tacz.guns.client.gui.GunRefitScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pagination only. Native attachment compatibility, request format and inventory are untouched. */
@Mixin(value=GunRefitScreen.class,remap=false)
public abstract class RefitCatalogScreenMixin extends Screen {
    protected RefitCatalogScreenMixin(Component title){super(title);}
    @Shadow private int currentPage;
    @Shadow public abstract void m_7856_();
    @Unique private AttachmentType aurelia$lastCategory;
    @Unique private int aurelia$total;
    @Unique private int aurelia$pageSize(){return Math.max(1, Math.min(8,(f_96544_-70)/18));}
    @Unique private int aurelia$pages(){return Math.max(1,(aurelia$total+aurelia$pageSize()-1)/aurelia$pageSize());}

    @Inject(method="addInventoryAttachmentButtons",at=@At("HEAD"),require=1)
    private void aurelia$resetCategory(CallbackInfo ci){
        AttachmentType selected=RefitTransform.getCurrentTransformType();
        if(selected!=aurelia$lastCategory){currentPage=0; aurelia$lastCategory=selected;}
        aurelia$total=0;
    }
    @ModifyConstant(method="addInventoryAttachmentButtons",constant=@Constant(intValue=8),require=3,expect=3,allow=3)
    private int aurelia$visibleRows(int vanilla){return aurelia$pageSize();}
    @ModifyConstant(method="addInventoryAttachmentButtons",constant=@Constant(intValue=144),require=1,allow=1)
    private int aurelia$pageButtonY(int vanilla){return 18*aurelia$pageSize();}
    @Redirect(method="addInventoryAttachmentButtons",at=@At(value="INVOKE",target="Ljava/util/List;iterator()Ljava/util/Iterator;"),require=1)
    private Iterator<?> aurelia$recordTotal(List<?> nativeChoices){
        aurelia$total=nativeChoices.size();return nativeChoices.iterator();
    }
    @Inject(method="m_7856_",at=@At("TAIL"),require=1)
    private void aurelia$clampAfterRemoval(CallbackInfo ci){
        int end=aurelia$pages()-1;
        if(currentPage>end){currentPage=end; m_7856_();}
    }
    @Override public boolean m_6050_(double x,double y,double delta){
        if(delta!=0 && aurelia$lastCategory!=null && aurelia$lastCategory!=AttachmentType.NONE && x>=f_96543_-100 && y>=27 && y<=60+aurelia$pageSize()*18){
            int next=Math.max(0,Math.min(aurelia$pages()-1,currentPage+(delta<0?1:-1)));
            if(next!=currentPage){currentPage=next; m_7856_();return true;}
        }
        return super.m_6050_(x,y,delta);
    }
    @Inject(method="m_88315_",at=@At("TAIL"),require=1)
    private void aurelia$showCatalogPage(GuiGraphics g,int mouseX,int mouseY,float partial,CallbackInfo ci){
        if(aurelia$lastCategory==null||aurelia$lastCategory==AttachmentType.NONE)return;
        var t=Component.m_237110_("ui.aureliavirtualrefit.catalog",aurelia$total,currentPage+1,aurelia$pages());
        int w=f_96547_.m_92852_(t), x=f_96543_-5-w, y=31;
        g.m_280509_(x-2,y-1,f_96543_-3,y+9,0xa8192028);
        g.m_280056_(f_96547_,t.getString(),x,y,0xffece8ce,true);
    }
}