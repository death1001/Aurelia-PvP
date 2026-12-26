package pvp.training;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

final class Records extends SavedData {
    record Row(int game,UUID id,String name,long value,String detail){}
    final Map<String,Row> data=new HashMap<>();
    static Records get(Practice s){
        return s.player.server.overworld().getDataStorage().computeIfAbsent(Records::load,Records::new,"aurelia_training_records");
    }
    static Records load(CompoundTag tag){
        var r=new Records();
        for(var raw:tag.getList("rows",Tag.TAG_COMPOUND)){
            var t=(CompoundTag)raw;
            if(!t.hasUUID("player"))continue;
            var row=new Row(t.getInt("game"),t.getUUID("player"),t.getString("name"),t.getLong("score"),t.getString("detail"));
            r.data.put(row.game+":"+row.id,row);
        }
        return r;
    }
    @Override public CompoundTag save(CompoundTag tag){
        var list=new ListTag();
        for(var row:data.values()){
            var t=new CompoundTag();
            t.putInt("game",row.game);t.putUUID("player",row.id);t.putString("name",row.name);
            t.putLong("score",row.value);t.putString("detail",row.detail);list.add(t);
        }
        tag.put("rows",list);return tag;
    }
    static String format(int g,long v){
        if(g<5)return Panel.fmt(v/20.0)+" 秒";
        if(g==5)return Panel.fmt(v/100.0)+" 伤害";
        return v+switch(g){case 6->" 轮";case 7->" 靶";default->" 胜";};
    }
    List<Row> top(int game){
        Comparator<Row> c=Comparator.comparingLong(Row::value);
        if(game>=5)c=c.reversed();
        return data.values().stream().filter(r->r.game==game).sorted(c.thenComparing(Row::name)).toList();
    }
    Row best(Practice s,int game){return data.get(game+":"+s.player.getUUID());}
    void submit(Practice s,int game,long score,String detail){
        if(score<=0||!Arena.present(s))return;
        Row old=best(s,game);
        if(game>=8 && old!=null)score+=old.value;
        boolean improved=old==null || (game<5?score<old.value:score>old.value);
        if(improved){
            data.put(game+":"+s.player.getUUID(),new Row(game,s.player.getUUID(),s.player.getScoreboardName(),score,detail));
            setDirty();
        }
        s.msg("§6"+Games.NAMES[game]+" §f"+format(game,score)+(improved && game<8?" §a个人新纪录":"")+" §7"+detail);
        s.msg("§e个人最佳 "+format(game,best(s,game).value)+" · 全服第 "+(top(game).indexOf(best(s,game))+1)+" 名");
    }
}
