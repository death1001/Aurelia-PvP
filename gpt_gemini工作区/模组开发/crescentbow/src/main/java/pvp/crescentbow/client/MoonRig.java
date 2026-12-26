package pvp.crescentbow.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import static java.lang.Math.*;

final class MoonRig {
    private static final int GOLD=0xffd482, BLUE=0x182b50, WHITE=0xdbe6ff;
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
        body(m,light,phase,pull,t);
        p.popPose();
    }

    static double nock(int phase,double pull,double t){
        return 3.6+pull*5.7+(phase==4?.085*sin(t*2.8):0);
    }

    static void body(MoonMesh m,int light,int phase,double pull,double t){
        PoseStack p=m.pose;
        p.pushPose();
        int c=switch(phase){case 3 -> 0xffdc59; case 4 -> 0xb08aff; default -> 0x60edff;};
        double nock=nock(phase,pull,t);
        double flex=flexion(nock);
        m.light=light;
        m.blade(0,-1.93,0,1.93,.39,.39,.36,0x382842,0x120f24);
        for(int i=-4;i<=4;i++)
            m.blade(0,i*.32-.09,0,i*.32+.09,.415,.42,.39,i%2==0?0x624456:0x493345,0x251931);
        m.blade(-.56,-.32,.61,-.32,.078,.05,.62,GOLD,BLUE);
        for(int z:new int[]{-1,1}){
            p.pushPose();
            p.translate(0,0,z*.405);
            for(int i=-3;i<=3;i++)m.line(-.41,i*.41-.11,.41,i*.41+.11,.038,0xda944b);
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
            for(int i=0;i<DX.length;i++){
                double angle=BEND[i]*flex;
                double dx=DX[i],dy=DY[i];
                double u=x+dx*cos(angle)+dy*sin(angle),v=y+dy*cos(angle)-dx*sin(angle);
                m.light=light;
                m.blade(x,y,u,v,WIDTH[i],WIDTH[i+1],.46,GOLD,0x98553a);
                m.blade(x,y,u,v,WIDTH[i]*.84,WIDTH[i+1]*.84,.50,BLUE,0x152040);
                double nx=-(v-y)/hypot(u-x,v-y),ny=(u-x)/hypot(u-x,v-y);
                double a=WIDTH[i]*.55,b=WIDTH[i+1]*.55;
                m.blade(x+a*nx,y+a*ny,u+b*nx,v+b*ny,a*.37,b*.37,.525,WHITE,0x8298ce);
                if(i>=2 && i<8){
                    double d=1.42*sin((i-2)*PI/6),e=1.42*sin((i-1)*PI/6);
                    m.blade(x-d,y,u-e,v,.12,.085,.19,WHITE,GOLD);
                }
                for(int side:new int[]{-1,1}){
                    p.pushPose();
                    p.translate(0,0,side*.55);
                    m.light=15728880;
                    m.blade(x,y,u,v,.115,.052,.035,c,WHITE);
                    double q=.94*(1-((t*.085+i*.33)%1));
                    m.line(x+(u-x)*q,y+(v-y)*q,x+(u-x)*(q+.06),y+(v-y)*(q+.06),.14,WHITE);
                    p.popPose();
                }
                if(i==2){
                    p.pushPose();
                    p.translate(u,v,0);
                    p.mulPose(Axis.ZP.rotation((float)(flex*.76)));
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
            p.pushPose();
            p.translate(nock,0,0);
            p.mulPose(Axis.YP.rotation(.055f));
            p.translate(-nock,0,0);
            m.blade(tip,0,nock,0,.083,.058,.065,WHITE,c);
            m.blade(tip,0,tip+1.4,0,.01,.28,.14,WHITE,GOLD);
            m.blade(tip+1.4,0,tip+2.37,0,.28,.01,.14,c,WHITE);
            for(int sign:new int[]{-1,1}){
                m.blade(tip,0,tip+2,sign*.62,.035,.18,.135,WHITE,c);
                m.blade(nock,0,nock-1.55,sign*.62,.13,.02,.1,c,GOLD);
            }
            for(int i=0;i<18;i++){
                double q=(i*.618+t*.045)%1,a=i*2.4+t*.16;
                p.pushPose();
                p.translate(tip+1.4+q*8,cos(a)*q*2.25,sin(a)*q*2.25);
                SkyArt.star(m,0,0,.03+.07*(1-q),i%3==0?WHITE:c);
                p.popPose();
            }
            double r=2.8-1.3*pull;
            p.pushPose();
            p.translate(tip+1.4,0,0);
            p.mulPose(Axis.YP.rotationDegrees(90));
            for(int i=0;i<2;i++)m.arc(r,t*.21+i*PI,PI*(.25+.73*pull),16,.085,c);
            p.popPose();
            p.popPose();
        }
        if(phase>0){
            for(int i=0;i<10;i++){
                double u=(t*.063+i*.37)%1, a=i*2.4+t*.08;
                double r=(1-u)*4.1+.5;
                SkyArt.star(m,-2+r*cos(a),1.85+r*sin(a),.04+.08*u,c);
            }
        }
        if(phase==3){
            m.arc(6,PI*.63,PI*.74,26,.12,GOLD);
            m.arc(5.6,PI*.77,PI*.46,18,.07,WHITE);
        }
        p.translate(-1.52+.09*sin(t*.16),1.85,0);
        for(int i=0;i<2;i++){
            p.pushPose();
            p.mulPose(Axis.YP.rotationDegrees(i==0?42:-42));
            m.arc(1.46+i*.23,t*(.05+.15*pull)*(1-2*i),phase==3?2*PI:PI*1.52,24,.079,i==0?GOLD:c);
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

    // Rotate rigid segments until both string halves retain their braced length.
    static double halfLength(double nock,double flex){
        double x=0,y=1.55;
        for(int i=0;i<DX.length;i++){
            double a=BEND[i]*flex;
            x+=DX[i]*cos(a)+DY[i]*sin(a);
            y+=DY[i]*cos(a)-DX[i]*sin(a);
        }
        return hypot(nock-x,y);
    }
    static double flexion(double nock){
        double lo=0,hi=1;
        for(int i=0;i<13;i++){
            double mid=(lo+hi)*.5;
            if(halfLength(nock,mid)>BRACED)lo=mid;
            else hi=mid;
        }
        return (lo+hi)*.5;
    }

    private static final double[] DX={-.42,-.14,.25,.56,.81,.96,.84,.62,.18,-.16,-.37},
        DY={.92,1.12,1.07,1.01,1.02,.93,.99,.91,.84,.73,.57},
        BEND={.02,.06,.09,.14,.21,.29,.38,.46,.53,.57,.61},
        WIDTH={.48,.52,.49,.54,.48,.42,.37,.32,.28,.23,.18,.12};
    private static final double BRACED=halfLength(3.6,0);
}
