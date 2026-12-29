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
 static float hit(ServerPlayer target,String id,boolean head,double hp,boolean armor) throws Exception{
    var lvl=target.m_284548_();
    var shooter=FakePlayerFactory.get(lvl,new GameProfile(UUID.fromString("77f7d691-1af2-4fb8-b767-18ac90d7bba1"),"SniperQA"));
    shooter.m_6034_(target.m_20185_()+8,target.m_20186_(),target.m_20189_());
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
    Probe.log("HP "+id+" "+(head?"head":"body")+" armor="+target.m_21230_()+" max="+hp+" delta="+lost);
    return lost;
 }
 static void run(ServerPlayer p)throws Exception{
    for(String id:new String[]{"m700","svd","ai_awp","sks_tactical"}){
       double expected=switch(id){case "m700"->13.5;case "svd"->10.26;case "ai_awp"->22.5;default->5.4;};
       double hp=id.equals("ai_awp")?100:20;
       float body=hit(p,id,false,hp,false);Probe.test(Math.abs(body-expected)<.10,id+" unarmored server HP");
       float heavy=hit(p,id,false,hp,true);Probe.test(heavy>0&&heavy<body,id+" armor still mitigates on server");
       double head=switch(id){case "m700"->27;case "svd"->17.955;case "ai_awp"->45;default->10.8;};
       float high=hit(p,id,true,100,false);Probe.test(Math.abs(high-head)<.15,id+" high HP character head impact");
    }
    float ordinary=hit(p,"svd",true,20,false);Probe.test(ordinary<18.01&&ordinary>17.8,"uninjured normal SVD target survives head impact");
 }
}