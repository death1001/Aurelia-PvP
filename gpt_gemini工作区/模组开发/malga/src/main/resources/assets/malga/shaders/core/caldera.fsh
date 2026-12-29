#version 150
uniform sampler2D Sampler0;
uniform float Clock;
in vec4 tint;
in vec2 flow;
out vec4 fragColor;
vec4 tile(vec2 cell,vec2 p){
    return texture(Sampler0,(cell+clamp(p,vec2(.006),vec2(.994)))*.25);
}
void main(){
    vec2 cell=floor(flow*4.);
    vec2 p=fract(flow*4.);
    int k=int(cell.x+cell.y*4.);
    vec4 col=texture(Sampler0,flow);
    if(k==2||k==4||k==12||k==13){
        float d=sin(p.y*17.+Clock*1.8+cos(p.x*7.))*.034+cos(Clock*2.6+p.x*25.+p.y*9.)*.021;
        vec2 uv=vec2(p.x+d,p.y+.04*cos(Clock+p.x*14.));
        vec4 tap=tile(cell,uv);
        if(k==12){
            float ridge=smoothstep(.33,.95,tap.g);
            col.rgb=mix(vec3(.35,.028,.006),vec3(1.,.77,.25),ridge);
            col.a=(.21+.79*ridge)*smoothstep(.0,.12,min(p.y,1.-p.y));
        }else if(k==4){
            col.rgb=tap.rgb;
            col.a*=tap.a*(.8+.2*cos(p.y*12.+Clock*3.));
        }else{
            vec3 melt=tile(vec2(2.,0.),vec2(uv.x,fract(uv.y+Clock*.11))).rgb;
            vec3 liquid=mix(tap.rgb,melt,.43)*vec3(1.24,1.16,.9);
            float stone=tile(vec2(3.,0.),p).r;
            float crust=smoothstep(.49,.96,abs(p.x*2.-1.+d*3.)+stone*.82);
            col.rgb=mix(liquid,vec3(.26,.057,.026)+stone*.33,crust*.92);
            col.rgb+=vec3(.29,.084,.01)*sin(crust*3.14159);
        }
    }
    if(k==0||k==1){
        float hot=pow(.5+.5*cos(atan(p.y-.5,p.x-.5)*4.+Clock*2.1),4.);
        col.rgb=mix(col.rgb,vec3(1.,.83,.43),hot*.5);
    }
    fragColor=col*tint;
}
