#version 150
uniform sampler2D Sampler0;
in vec4 tint;
in vec2 flow;
out vec4 fragColor;
void main(){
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
