package pvp.eclipseking;

import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.server.level.ServerPlayer;

/** The modifier is also the network/persistence token for the form's exact health scale.
 * No global attribute range or player base value is modified. */
public final class CrownVitality {
    private CrownVitality(){}
    public static final UUID ID=UUID.fromString("ec42698f-c6a3-4b8e-b6bc-f101b4ed63f5");
    static void install(ServerPlayer p,int max){
        AttributeInstance a=p.getAttribute(Attributes.MAX_HEALTH);
        AttributeModifier old=a.getModifier(ID);
        if(old!=null && old.getAmount()==max)return;
        if(old!=null)a.removeModifier(ID);
        // Must survive the vanilla Attributes -> Health save/load order (including above 1024).
        a.addPermanentModifier(new AttributeModifier(ID,"eclipseking.crown.vitality",max,AttributeModifier.Operation.ADDITION));
    }
    // Matched with pvp.pvpbattle.Judgment.HP_TOKEN; kept local for optional PvPBattle installs.
    public static final UUID DUEL_ID=UUID.fromString("1f7d09cd-f108-49af-bd74-37d82c6e98f4");
    static boolean duel(ServerPlayer p){return p.getAttribute(Attributes.MAX_HEALTH).getModifier(DUEL_ID)!=null;}
    static void clear(ServerPlayer p){p.getAttribute(Attributes.MAX_HEALTH).removeModifier(DUEL_ID);p.getAttribute(Attributes.MAX_HEALTH).removeModifier(ID);}
}
