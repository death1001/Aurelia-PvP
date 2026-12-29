#version 150
uniform sampler2D Sampler0;
in vec4 tint;
in vec2 flow;
out vec4 fragColor;
float line(float x,float w){
    return 1.-smoothstep(w,w+max(fwidth(x),.002),abs(x));
}
float brand(vec2 p){
    p=abs(p);
    return max(max(line(p.x+p.y*.69-.253,.019),line(p.x,.019)*step(p.y,.45)),
        line(p.y-.20+p.x*.62,.017)*step(p.x,.33));
}
void main(){
    if(flow.y>8.5){
        vec2 q=vec2(fract(flow.x*16.)-.5,flow.y-9.5);
        float ink=max(brand(q),line(abs(q.y)-.455,.014));
        fragColor=vec4(tint.rgb*(.45+ink)+vec3(.21,.17,.04)*ink,tint.a*(.13+ink*.86));
        return;
    }
    if(flow.y>5.5){
        vec2 p=flow-vec2(0.,6.);
        float r=length(p),a=atan(p.x,max(.00001,p.y))*1.27323954;
        float bands=abs(fract(r*5.)-.5);
        float web=abs(fract(a*6.)-.5);
        float sigil=brand(vec2(fract(a*6.)-.5,(r-.71)*10.))*step(abs(r-.71),.047);
        float filigree=max(line(bands-.45,.007),line(abs(r-.71)-.051,.0018));
        float petal=line(bands-.67*web-.10,.012)*step(.13,r);
        float etch=line(abs(fract(a*24.)-.5)-.32,.045)*step(abs(r-.966),.018);
        float inner=line(abs(abs(a)-.31)-.19*sin(15.7*r),.013)*step(.025,r)*step(r,.2);
        float ink=max(max(inner,etch),max(sigil,max(filigree,petal*.68)));
        vec3 hue=tint.rgb;
        if(hue.b<.4)hue+=vec3(.1,.41,.035)*ink;
        fragColor=vec4(hue,min(.94,tint.a*(.53+1.75*ink)));
        return;
    }
    float wave=sin(flow.x*4.+sin(flow.y*6.+flow.x*1.3))*0.12+sin(flow.x*11.-flow.y*5.)*.055;
    if(flow.y>1.5){
        float x=flow.y-2.;
        float vein=abs(x-.5+wave*.88);
        float fire=1.-smoothstep(.02,.24,vein);
        float stone=.20+.32*smoothstep(0.,.55,abs(wave)*2.+.35*x);
        vec3 lava=mix(tint.rgb*stone,tint.rgb+vec3(.12,.33,.05),fire);
        fragColor=vec4(lava,tint.a*(.71+.28*fire));
        return;
    }
    if(tint.b>.99 && tint.r<.01){
        vec2 size=vec2(textureSize(Sampler0,0));
        vec2 px=gl_FragCoord.xy;
        float hot=sin(flow.y*3.14159);
        vec2 shift=vec2(sin(px.y*.19+flow.x*2.),cos(px.x*.08+flow.x))*hot*3.;
        fragColor=vec4(texture(Sampler0,clamp((px+shift)/size,vec2(.001),vec2(.999))).rgb+vec3(.07,.022,0.),hot*tint.a);
        return;
    }
    float d=abs(flow.y*2.-1.);
    float core=1.-smoothstep(.06,.62+wave,d);
    float rim=1.-smoothstep(.63,1.,d);
    vec3 c=mix(tint.rgb*.33,tint.rgb,rim);
    c+=vec3(.25,.44,.12)*core*(1.+wave)*tint.r;
    fragColor=vec4(c,tint.a*(1.-smoothstep(.84,1.,d)));
}
