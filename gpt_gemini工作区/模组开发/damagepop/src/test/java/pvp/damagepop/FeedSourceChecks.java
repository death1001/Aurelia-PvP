package pvp.damagepop;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.SharedConstants;
import java.util.Objects;

/** Executable regression checks: ./gradlew --offline feedSourceChecks; does not launch a client or world. */
public final class FeedSourceChecks {
    private static int n;
    private static void eq(Object a,Object b){if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);++n;}
    private static DamagePopNetwork.S2CPopupPacket round(DamagePopNetwork.S2CPopupPacket p){
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{DamagePopNetwork.S2CPopupPacket.encode(p,buf);var read=DamagePopNetwork.S2CPopupPacket.decode(buf);eq(buf.readableBytes(),0);return read;}finally{buf.release();}
    }
    public static void main(String[] ignored){
        SharedConstants.tryDetectVersion();
        var gun=new FeedSource("M700","tacz.gun.m700.name");
        var skill=new FeedSource("   §a迟发\n法术   ","");
        eq(gun.name(),"M700");eq(gun.key(),"tacz.gun.m700.name");eq(skill.name(),"迟发 法术");
        eq(new FeedSource("untrusted","bad key").key(),"");
        eq(new FeedSource("x","k".repeat(161)).key(),"");
        eq(new FeedSource("x".repeat(47)+"🚀","").name().length(),47);
        eq(FeedSource.resolve("迟发法术",null,null,null,true).name(),"迟发法术");
        eq(FeedSource.resolve(null,null,null,null,false),FeedSource.UNKNOWN);
        eq(FeedSource.present("迟发法术","","damagepop.source.physical"),"迟发法术");
        eq(FeedSource.present("Mystery gun","unknown.qa.key","damagepop.source.physical"),"Mystery gun");
        for(var label:java.util.List.of(gun,skill,FeedSource.UNKNOWN,new FeedSource("Unarmed","damagepop.source.unarmed"))){
            var p=new DamagePopNetwork.S2CPopupPacket(7,1,2,3,1.25f,(byte)DamageKind.ABSORPTION.ordinal(),false,false,true,label.name(),"敌人",label.key());
            eq(round(p),p);
        }
        var privatePacket=new DamagePopNetwork.S2CPopupPacket(7,1,2,3,2,(byte)0,false,false,false,"secret","target","item.private");
        var seen=round(privatePacket);eq(seen.sourceName(),"");eq(seen.sourceKey(),"");eq(seen.targetName(),"");
        System.out.println("[DAMAGEPOP_OFFLINE_PASS] "+n+" checks");
    }
}
