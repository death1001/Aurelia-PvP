package pvp.infinitygauntlet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

/** Additive, never replaces an existing roll. Does not affect blocks, mobs, fishing or player deaths. */
public final class ChestRelics extends LootModifier {
    public static final Codec<ChestRelics> CODEC=RecordCodecBuilder.create(i->codecStart(i).apply(i,ChestRelics::new));
    private static final Set<String> COMMON=Set.of("chests/simple_dungeon","chests/abandoned_mineshaft");
    private static final Set<String> RARE=Set.of("chests/stronghold_library","chests/bastion_treasure");
    ChestRelics(LootItemCondition[] c){super(c);}
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot,LootContext ctx){
        var t=ctx.getQueriedLootTableId();
        if(t==null||!t.getNamespace().equals("minecraft"))return loot;
        String p=t.getPath();
        double chance=COMMON.contains(p)?Settings.LOOT_COMMON.get():RARE.contains(p)?Settings.LOOT_RARE.get():
            p.equals("chests/end_city_treasure")?Settings.LOOT_EPIC.get():0;
        if(chance>0 && ctx.getRandom().nextDouble()<chance){
            int ix=ctx.getRandom().nextInt(13);
            loot.add(new ItemStack(ix==12?Gauntlet.GLOVE.get():Gauntlet.STONES.get(Stone.values()[ix/2]).get()));
        }
        return loot;
    }
    @Override public Codec<? extends IGlobalLootModifier> codec(){return CODEC;}
}
