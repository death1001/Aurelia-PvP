#version 150
uniform float SkyMix,SkyTime,CastAge;
uniform sampler2D Sampler0;
in vec3 worldRay;
out vec4 fragColor;
// Two separately advected strata. All sampling is in world directions, never framebuffer UV.
const mat2 rot=mat2(.862,.506,-.506,.862);
float mist(vec2 p){float v=0.,w=.52;for(int i=0;i<5;++i){v+=w*texture(Sampler0,p).r;p=rot*p*2.06+vec2(.246,.31);w*=.5;}return v;}
float sat(float x){return clamp(x,0.,1.);}
void main(){
 vec3 d=normalize(worldRay); float g=step(0.,CastAge),t=SkyTime;
 vec3 sun=normalize(mix(vec3(-.98,.21,.03),vec3(.22,.49,-.84),g));
 vec3 u=normalize(cross(vec3(0.,1.,0.),sun)),v=cross(sun,u);
 vec2 q=vec2(dot(d,u),dot(d,v));float a=atan(q.y,q.x),r=length(q),front=smoothstep(.05,.85,dot(d,sun));
 float age=max(CastAge,0.),summon=smoothstep(0.,34.,age),flare=exp(-abs(age-99.)*.115)*g;
 float R=mix(.155,.122+.082*summon,g),rim=r-R;
 vec2 uw=vec2(cos(a),sin(a));float turbulence=mist(uw*.115+vec2(.26,.59)+t*.0012);
 float filament=.5+.5*sin(16.*a+15.*turbulence+1.4*sin(5.*a-.24*t));
 float h=max(0.,d.y),amber=exp(-abs(d.y-.03)*5.);
 vec3 zen=mix(vec3(.19,.065,.20),vec3(.033,.039,.095),g);
 vec3 sky=mix(zen,vec3(.72,.246,.115)*(1.-g*.33),amber);
 sky+=vec3(.2,.082,.05)*front*exp(-1.8*r);
 vec2 map=d.xz/(h+.185);vec2 wind=vec2(.002,-.0012)*t;
 float cirrus=mist(map*vec2(.031,.017)+wind*.42+vec2(.51,.12));
 float streak=smoothstep(.47,.64,cirrus)*smoothstep(-.05,.18,d.y);sky+=vec3(.16,.075,.095)*streak;
 // Heliosphere, two asymmetric ribbons of prominence and the ivory contact ring.
 float sep=max(0.,rim),fan=exp(-sep*(9.+8.*(1.-filament)));
 float rays=fan*(.14+.42*filament+.32*pow(filament,5.))*smoothstep(-.012,.003,rim);
 float loop1=.026+.08*pow(.5+.5*cos(7.*a+3.*turbulence),3.);
 float loop2=.038+.06*pow(.5+.5*cos(11.*a-6.*turbulence+.09*t),3.);
 vec3 disk=mix(vec3(1.,.37,.057)+vec3(.28,.21,.08)*(1.-r/R),vec3(.028,.018,.042)+.03*mist(q*.07),g);
 vec3 system=sky+vec3(.99,.32,.047)*rays+vec3(.75,.064,.021)*fan*.29;
 system+=vec3(.97,.29,.061)*(exp(-abs(rim-loop1)*190.)*.68+exp(-abs(rim-loop2)*260.)*.48)*smoothstep(.002,.018,rim);
 system+=vec3(1.,.73,.38)*exp(-abs(rim)*225.)*(.85+.85*flare);
 system=mix(disk,system,smoothstep(-.002,.002,rim));
 sky=mix(sky,system,front);
 // Voluminous banks in front of the sun, without obscuring the whole event.
 vec2 base=map*.041+wind;vec2 warp=vec2(cirrus-.50,mist(base*.54+vec2(.72,.13))-.49);
 float n=mist(base+warp*.11);float density=smoothstep(.46,.63,n)*smoothstep(-.11,.09,d.y);
 float nearN=mist(base+warp*.11-normalize(d.xz-sun.xz+vec2(.0001))*.006);
 float light=sat((n-nearN)*5.8)+.32*exp(-abs(n-.482)*34.);
 vec3 cloud=mix(vec3(.28,.075,.10),vec3(.068,.043,.091),smoothstep(.47,.66,n));
 cloud+=mix(vec3(.43,.13,.095),vec3(1.,.51,.17),front)*light;
 float hole=front*exp(-r*r*9.5);sky=mix(sky,cloud,density*(.96-.55*hole));
 fragColor=vec4(clamp(sky,0.,1.),SkyMix);
}