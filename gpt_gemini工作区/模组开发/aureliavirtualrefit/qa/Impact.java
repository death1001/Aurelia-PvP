package net.aurelia.sniperqa;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.util.TacHitResult;
import com.mojang.authlib.GameProfile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import java.util.UUID;

public final class Impact {
 static float hit(ServerPlayer target,String id,boolean head,double hp,boolean armor, double distance) throws Exception{
    var lvl=target.m_284548_();
    var shooter=FakePlayerFactory.get(lvl,new GameProfile(UUID.fromString("77f7d691-1af2-4fb8-b767-18ac90d7bba1"),"SniperQA"));
    shooter.m_6034_(target.m_20185_()+distance,target.m_20186_(),target.m_20189_());
    var gid=new ResourceLocation("tacz",id);var idx=TimelessAPI.getCommonGunIndex(gid).orElseThrow();
    var gun=GunItemBuilder.create().setId(gid).setAmmoCount(5).setAmmoInBarrel(true).build();
    shooter.m_21008_(InteractionHand.MAIN_HAND,gun);
    AttachmentPropertyManager.postChangeEvent(shooter,gun);
    target.m_21051_(Attributes.f_22276_).m_22100_(hp);
    target.m_21051_(Attributes.f_22284_).m_22100_(armor?20:0);
    target.m_21051_(Attributes.f_22285_).m_22100_(armor?8:0);
    target.m_21153_((float)hp);target.f_19802_=0;
    var gd=idx.getGunData();var b=new EntityKineticBullet(lvl,shooter,gun,gd.getAmmoId(),gid,false,gd,gd.getBulletData());
    var pt=target.m_20182_().m_82520_(0,head?1.6:1,0);
    var meth=EntityKineticBullet.class.getDeclaredMethod("onHitEntity",TacHitResult.class,Vec3.class,Vec3.class);
    meth.setAccessible(true);meth.invoke(b,new TacHitResult(new EntityKineticBullet.EntityResult(target,pt,head)),b.m_20182_(),pt);
    float lost=(float)hp-target.m_21223_();
    Probe.log("HP "+id+" "+(head?"head":"body")+" armor="+target.m_21230_()+" max="+hp+" distance="+distance+" delta="+lost);
    return lost;
 }
 static void run(ServerPlayer p)throws Exception{
    String[] ids={"m700","svd","ai_awp","ak47","m4a1","hk416d","scar_l","sks_tactical","scar_h","glock_17","m249","hk_mp5a5","m870"};
    double[] values={27,20.52,45,6.075,4.725,4.725,5.0625,8.1,9.45,3.15,3.15,3.15,16.2}; // M870 native unsplit controlled collision (not a per-pellet readout).
    double[] heads={2,1.75,2,1.5,1.5,1.5,1.75,2,1.5,1.5,1.5,1.25,1.33};
    for(int i=0;i<ids.length;i++){
       String id=ids[i];float body=hit(p,id,false,100,false,8);
       Probe.test(Math.abs(body-values[i])<.02,id+" unarmored server HP");
       float heavy=hit(p,id,false,100,true,8);Probe.test(heavy>0&&heavy<body,id+" armor still mitigates on server");
       float high=hit(p,id,true,100,false,8);Probe.test(Math.abs(high-values[i]*heads[i])<.025,id+" high HP character head impact");
    }
    // At 190+ blocks the game's own falloff must still be applied before our multiplier.
    float distant=hit(p,"m700",false,100,false,210);
    Probe.test(distant<27 && distant>0,"M700 distance still reduces game damage");
    float ordinary=hit(p,"svd",true,20,false,8);
    Probe.test(ordinary==20 && p.m_21223_()==0,"SVD can now defeat a 20 HP unarmored player");
 }
}
