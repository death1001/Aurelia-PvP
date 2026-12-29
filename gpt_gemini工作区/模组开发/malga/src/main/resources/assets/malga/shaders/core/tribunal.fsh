#version 150
uniform sampler2D Sampler0;
uniform float Clock;
in vec4 tint;
in vec2 flow;
out vec4 fragColor;
void main(){
    vec2 cell=floor(flow*4.), p=fract(flow*4.);
    int k=int(cell.x+4.*cell.y);
    vec4 c=texture(Sampler0,flow);
    if(k==12 || k==13){
        float n=texture(Sampler0,(vec2(3.,0.)+fract(vec2(p.x+Clock*.23,p.y*.57)))*.25).r;
        float y=p.y+.08*(n-.38);
        float crest=exp(-abs(y-.76)*15.);
        vec3 steel=mix(vec3(.115,.043,.076),vec3(.67,.159,.04),n);
        vec3 heat=mix(vec3(1.,.16,.012),vec3(1.,.87,.42),crest);
        c=vec4(mix(steel,heat,smoothstep(.2,.72,y)),smoothstep(.0,.34,y)*smoothstep(.0,.09,1.-y));
        if(k==13)c.a*=smoothstep(.01,.22,min(p.x,1.-p.x));
    }else if(k==8){
        float x=abs(p.x-.5)*2.;
        c=vec4(mix(vec3(.19,.04,.03),vec3(1.,.62,.22),smoothstep(.83,.94,x)),.32+.65*smoothstep(.82,.94,x));
    }else if(k==15)c=vec4(1.);
    fragColor=c*tint;
}
