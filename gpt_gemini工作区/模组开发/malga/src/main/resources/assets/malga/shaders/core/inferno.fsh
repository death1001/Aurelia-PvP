#version 150
uniform sampler2D Sampler0;
uniform float Age;
uniform float Rim;
in vec3 localPos;
in vec2 kind;
in float opacity;
in vec3 cameraOffset;
out vec4 fragColor;
float grain(vec3 p){
    return (texture(Sampler0,p.xy).r+texture(Sampler0,p.yz).r+texture(Sampler0,p.zx).r)/3.;
}
vec3 hash3(vec3 p){
    p=fract(p*vec3(.1031,.1030,.0973));
    p+=dot(p,p.yxz+33.33);
    return fract((p.xxy+p.yxx)*p.zyx);
}
float cracks(vec3 p){
    vec3 cell=floor(p);
    vec3 uv=fract(p);
    vec2 nearest=vec2(10.);
    for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++){
        vec3 g=vec3(i,j,k);
        vec3 d=g-uv+.15+.7*hash3(g+cell);
        float r=dot(d,d);
        nearest=vec2(min(nearest.x,r),min(nearest.y,max(nearest.x,r)));
    }
    return sqrt(nearest.y)-sqrt(nearest.x);
}
void main(){
    vec3 p=localPos;
    float t=Age*.05;
    if(kind.x>2.5){
        float band=smoothstep(-.16,.62,p.y);
        fragColor=vec4(mix(vec3(.25,.065,.05),vec3(.032,.012,.052),band),opacity*(.67+.33*band));
    }else if(kind.x>1.5){
        float r=length(p.xz);
        float a=atan(p.z,p.x);
        vec2 q=vec2(cos(a+r*4.-t),sin(a+r*4.-t))*r;
        float turbulence=texture(Sampler0,fract(q*1.8+t*.12)).r;
        float fissure=abs(fract((a+1.25*r+t*.26)*3.8197186)-.5);
        float vein=1.-smoothstep(.006,.062,abs(fissure-.22+.14*sin(r*39.+t*6.)));
        float swirl=sin(a*7.+r*21.-t*9.+turbulence*6.);
        float stream=sin(47.*r+4.*a-t*8.+turbulence*9.);
        float flare=pow(max(0.,stream),3.)*smoothstep(.23,.95,r);
        vec3 c=mix(vec3(.02,.003,.033),vec3(.48,.033,.007),r*r)+vec3(.67,.19,.023)*flare;
        c+=vec3(.46,.064,.018)*vein*smoothstep(.35,.94,r);
        c+=vec3(.27,.035,.32)*max(0.,swirl)*(1.-r);
        c+=vec3(1.,.43,.08)*smoothstep(.89,1.,r);
        fragColor=vec4(c,opacity);
    }else if(kind.x>.5){
        fragColor=vec4(mix(vec3(.39,.025,.005),vec3(1.,.63,.12),kind.y),opacity);
    }else{
        if(p.y>Rim)discard;
        float eyeFade=smoothstep(4.,18.,length(cameraOffset));
        if(eyeFade<.02)discard;
        float g=grain(p*1.6),fine=grain(p*6.7);
        float d=cracks(p*3.8+.32*g+.05*fine);
        float burn=smoothstep(52.,78.,Age);
        float hot=1.-smoothstep(.004,.038+.033*burn,d);
        float warm=1.-smoothstep(.01,.13+.09*burn,d);
        float glow=.82+.17*sin(t*7.+p.y*13.+fine*4.);
        vec3 rock=vec3(.19,.117,.113)*(.23+g+fine*.8)*kind.y;
        rock+=vec3(.48,.034,.005)*warm*glow;
        rock+=vec3(1.,.36+.31*burn,.018)*hot*glow;
        rock+=vec3(.46,.064,.009)*burn*max(0.,-p.y)*g;
        rock+=vec3(.86,.23,.018)*(1.-smoothstep(.005,.095,Rim-p.y));
        fragColor=vec4(rock,opacity*eyeFade);
    }
}
