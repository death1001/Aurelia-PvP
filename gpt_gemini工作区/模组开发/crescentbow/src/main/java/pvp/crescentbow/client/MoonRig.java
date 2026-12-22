package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import static java.lang.Math.*;

final class MoonRig {
    private static final int GOLD=0xffbc52, BLUE=0x365795, WHITE=0xfffcd7;
    static void draw(MoonMesh m,ItemDisplayContext view,int light,int phase,double pull,double kick,double t){
        PoseStack p=m.pose;
        int c=switch(phase){case 3 -> 0xffdc59; case 4 -> 0xb08aff; default -> 0x60edff;};
        p.pushPose();
        p.translate(.5,.5,.5);
        boolean hand=view.firstPerson();
        boolean display=view==ItemDisplayContext.FIXED || view==ItemDisplayContext.GROUND;
        if(hand){
            double side=view==ItemDisplayContext.FIRST_PERSON_LEFT_HAND?-1:1;
            p.translate(-side*.13*pull,.095*pull,.12*pull-.08*kick);
            p.mulPose(Axis.ZP.rotationDegrees((float)(side*(10*pull-5*kick))));
            p.mulPose(Axis.XP.rotationDegrees((float)(4*kick)));
        }
        p.mulPose(Axis.ZP.rotationDegrees(-45));
        float scale=display?.041f:.057f;
        p.scale(scale,scale,scale);
        p.translate(-2,0,0);
        double nock=3.6+pull*5.7+(phase==4?.085*sin(t*2.8):0);
        m.light=light;
        m.blade(0,-2,0,2,.56,.56,.47,0x2e1d3e,0x120f24);
        for(int z:new int[]{-1,1}){
            p.pushPose();
            p.translate(0,0,z*.49);
            for(int i=-3;i<=3;i++)m.line(-.53,i*.41-.13,.53,i*.41+.13,.095,0xda944b);
            p.popPose();
        }
        for(int sign:new int[]{1,-1}){
            p.pushPose();
            p.scale(1,sign,1);
            m.light=light;
            m.blade(0,1.23,.06,1.86,.6,.91,.58,GOLD,0x88462a);
            m.blade(.06,1.86,.13,2.72,.91,.16,.57,0xffdf86,GOLD);
            m.light=15728880;
            m.blade(.06,1.64,.13,2.51,.36,.018,.605,c,WHITE);
            double x=0,y=1.55;
            for(int i=0;i<3;i++){
                double angle=LunarMotion.bend(i,pull);
                double dx=DX[i],dy=DY[i];
                double u=x+dx*cos(angle)+dy*sin(angle),v=y+dy*cos(angle)-dx*sin(angle);
                m.light=light;
                m.blade(x,y,u,v,WIDTH[i],WIDTH[i+1],.46,GOLD,0x98553a);
                m.blade(x,y,u,v,WIDTH[i]*.80,WIDTH[i+1]*.80,.50,BLUE,0x152040);
                for(int side:new int[]{-1,1}){
                    p.pushPose();
                    p.translate(0,0,side*.55);
                    m.light=15728880;
                    m.blade(x,y,u,v,.115,.052,.035,c,WHITE);
                    double q=.94*(1-((t*.085+i*.33)%1));
                    m.line(x+(u-x)*q,y+(v-y)*q,x+(u-x)*(q+.06),y+(v-y)*(q+.06),.14,WHITE);
                    p.popPose();
                }
                if(i==0){
                    p.pushPose();
                    p.translate(u,v,0);
                    p.mulPose(Axis.ZP.rotation((float)(pull*.76)));
                    m.light=light;
                    m.blade(0,0,-1.45,1.55,.54,.32,.34,GOLD,0x884426);
                    m.blade(-1.45,1.55,-1.82,3.35,.34,.22,.29,WHITE,GOLD);
                    m.blade(-1.82,3.35,-1.44,5.18,.23,.012,.22,GOLD,WHITE);
                    m.blade(-1.53,1.6,-1.77,3.42,.16,.04,.32,BLUE,GOLD);
                    m.blade(-.45,.6,-.78,3.16,.36,.01,.4,BLUE,GOLD);
                    m.light=15728880;
                    m.blade(-.47,.8,-.82,2.82,.14,.01,.43,c,WHITE);
                    m.blade(-.82,2.82,-.57,3.84,.12,.01,.19,c,WHITE);
                    for(int z:new int[]{-1,1}){
                        p.pushPose();
                        p.translate(0,0,z*.61);
                        m.blade(0,-.55,0,0,.01,.38,.07,GOLD,WHITE);
                        m.blade(0,0,0,.55,.38,.01,.07,GOLD,WHITE);
                        m.blade(0,-.36,0,0,.01,.22,.09,c,WHITE);
                        m.blade(0,0,0,.36,.22,.01,.09,c,WHITE);
                        p.popPose();
                    }
                    p.popPose();
                }
                x=u;y=v;
            }
            m.light=light;
            m.blade(x,y,x-.45,y+1.42,.28,.01,.21,GOLD,WHITE);
            m.blade(x,y,x-.98,y+.74,.18,.01,.26,WHITE,GOLD);
            m.light=15728880;
            m.line(x,y,nock,0,.075,c);
            m.line(x-.054,y,nock-.054,0,.032,WHITE);
            p.popPose();
        }
        if(phase!=0){
            double tip=nock-15;
            m.line(tip,0,nock,0,.15,c);
            for(int sign:new int[]{-1,1}){
                m.blade(tip,0,tip+2,sign*.62,.035,.18,.135,WHITE,c);
                m.blade(nock,0,nock-1.55,sign*.62,.13,.02,.1,c,GOLD);
            }
            double r=2.8-1.3*pull;
            p.pushPose();
            p.translate(tip+1.4,0,0);
            p.mulPose(Axis.YP.rotationDegrees(90));
            for(int i=0;i<2;i++)m.arc(r,t*.21+i*PI,PI*(.25+.73*pull),16,.085,c);
            p.popPose();
        }
        if(phase==3){
            m.arc(6,PI*.63,PI*.74,26,.12,GOLD);
            m.arc(5.6,PI*.77,PI*.46,18,.07,WHITE);
        }
        p.translate(-1.3+.09*sin(t*.16),0,0);
        for(int i=0;i<2;i++){
            p.pushPose();
            p.mulPose(Axis.YP.rotationDegrees(i==0?42:-42));
            m.arc(1.46+i*.23,t*.05*(1-2*i),phase==3?2*PI:PI*1.52,24,.079,i==0?GOLD:c);
            p.popPose();
        }
        p.mulPose(Axis.YP.rotation((float)(t*.067)));
        for(int i=0;i<4;i++){
            for(int sign:new int[]{1,-1}){
                m.blade(0,0,0,sign*1.14,.68,.01,.17,GOLD,0xad6444);
                m.blade(0,0,0,sign*.94,.5,.01,.27,c,WHITE);
                m.blade(0,0,0,sign*.64,.2,.01,.32,WHITE,c);
            }
            p.mulPose(Axis.YP.rotationDegrees(90));
        }
        p.popPose();
    }

    private static final double[] DX={.5,1.85,1.25},DY={3,2.85,2.15},WIDTH={.78,.87,.52,.22};
}
