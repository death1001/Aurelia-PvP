package pvp.pvpbattle;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Occupy the right rail when it fits; on small viewports use the vacant opposite rail. */
final class HuntHud {
    private HuntHud() {}
    static void render(GuiGraphics g, Font f, PvpBattleMod.S2CSyncBattlePacket s,
                       int sw, int sh, String circle, boolean danger) {
        int role=s.huntRole();
        if(role<1 || role>3) return;
        float scale=(float)Math.max(.60,Math.min(PvpBattleConfig.SIDEBAR_SCALE.get(),sw/350.0));
        int w=Math.min(128,(int)((sw*.37)/scale)), pad=5;
        boolean storm=PvpBattleConfig.SHOW_TOP_DIRECTION_BAR.get();
        boolean allies=role==2 && PvpBattleConfig.SHOW_SQUAD_HUD.get();
        int base=27+(storm?11:0);
        int desired=allies?Math.min(s.squadMates().size(),3):0;
        int top=Math.min(98,Math.max(30,sh-60)), bottom=sh-(role==2?136:115);
        // At GUI4 the king's compass, minimap and combat belt occupy the entire right rail.
        // Move the card as a unit rather than cover a warning or discard allied health.
        boolean left=bottom-top<(base+13*desired)*scale;
        if(left) bottom=sh-44;
        int rows=Math.min(desired,Math.max(0,((int)((bottom-top)/scale)-base)/13));
        int h=base+13*rows, y=Math.max(top,Math.min(bottom-(int)Math.ceil(h*scale),sh/3+PvpBattleConfig.SIDEBAR_OFFSET_Y.get()));
        int width=(int)Math.ceil(w*scale);
        int offset=PvpBattleConfig.SIDEBAR_OFFSET_X.get();
        int x=left?Math.max(3,Math.min(Math.max(3,sw/2-width-12),6+offset))
                  :Math.max(sw/2+12,Math.min(sw-3-width,sw-6-width+offset));
        int accent=role==1?0xFFF4BE69:role==2?0xFF69DAE7:0xFFB9B8C8;
        var pose=g.pose();pose.pushPose();
        try {
            pose.translate(x,y,0);pose.scale(scale,scale,1);
            g.fill(0,0,w,h,0xD2151A24);g.fill(0,0,2,h,accent);g.fill(2,0,w,13,0xCC283244);
            g.drawString(f,"蚀日讨伐",pad,3,accent,false);
            String label=s.inJudgment()?"决斗中":role==1?"君王":role==2?"讨伐军":"观战";
            g.drawString(f,label,w-pad-f.width(label),3,accent,false);
            String count="猎手 "+s.t2Alive()+"/"+s.huntTotal();
            g.drawString(f,count,pad,16,0xFFF2F3F4,false);
            String noRevive="禁复活";
            g.drawString(f,noRevive,w-pad-f.width(noRevive),16,0xFFE9AD99,false);
            int line=27;
            if(storm){g.drawString(f,f.plainSubstrByWidth(circle,w-pad*2),pad,line,danger?0xFFFFA095:0xFFABC7D5,false);line+=11;}
            for(int i=0;i<rows;i++) {
                var m=s.squadMates().get(i);
                String status=switch(m.status()){
                    case 2->"已淘汰"; case 3->"断线"; case 4->"决斗中"; case 5->"场外";
                    default->m.maxHealth()>0?(int)Math.ceil(m.health())+"♥":"在场";};
                int c=m.status()==2?0xFFA5A8AE:m.status()==4?0xFFF2C077:0xFF9BD2CB;
                g.drawString(f,f.plainSubstrByWidth(m.name(),w-3*pad-f.width(status)),pad,line,0xFFE0E4EB,false);
                g.drawString(f,status,w-pad-f.width(status),line,c,false);
                if(m.maxHealth()>0){
                    int avail=w-2*pad;
                    int hp=(int)(avail*Math.max(0,Math.min(1,m.health()/m.maxHealth())));
                    int shield=(int)(avail*Math.max(0,Math.min(1,m.absorption()/m.maxHealth())));
                    g.fill(pad,line+9,w-pad,line+10,0xFF36414B);
                    g.fill(pad,line+9,pad+hp,line+10,0xFF68CBB6);
                    if(shield>0)g.fill(w-pad-shield,line+10,w-pad,line+11,0xFFF2CA69);
                }
                line+=13;
            }
        } finally {pose.popPose();}
    }
}
