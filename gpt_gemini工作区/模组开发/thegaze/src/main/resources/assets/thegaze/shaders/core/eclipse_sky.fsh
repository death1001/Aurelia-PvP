#version 150
uniform sampler2D Sampler0;
uniform float SkyTime, CastAge, SkyMix;
in vec3 worldRay;
out vec4 fragColor;
const mat2 TWIST=mat2(0.86,0.51,-0.51,0.86);
const vec3 STAR=vec3(0.240,0.555,0.796); // across the southern horizon, fixed in-world
float fbm(vec2 p){
    float s=0.0,a=0.52;
    for(int i=0;i<5;i++){
        s+=a*texture(Sampler0,p).r;
        p=TWIST*p*2.03+vec2(.21,.35); a*=.50;
    }
    return s;
}
float ramp(float a,float b,float x){return smoothstep(a,b,x);}
void main(){
    vec3 dir=normalize(worldRay),sun=normalize(STAR);
    vec3 east=normalize(cross(vec3(0.,1.,0.),sun)),up=cross(sun,east);
    float h=dir.y,sd=dot(dir,sun),age=CastAge;
    vec2 e=vec2(dot(dir,east),dot(dir,up));
    float radial=length(e), lon=atan(e.y,e.x);
    float vis=ramp(0.65,.94,sd);
    float open=ramp(13.,40.,age)*(1.-ramp(85.,112.,age));
    float pop=exp(-abs(age-40.)*.20);
    float warmth=exp(-abs(h-.035)*4.4);
    vec3 sky=mix(vec3(.215,.055,.099),vec3(.037,.020,.100),ramp(-.08,.76,h));
    sky+=warmth*vec3(.14,.041,.015)+vis*exp(-3.*radial)*vec3(.16,.023,.042);
    // Two wind fields at different altitudes. Continuous world-direction projection:
    // the field never uses UVs of the display or translates with the camera.
    vec2 wind=vec2(1.,-.45)*SkyTime*.0019;
    vec2 p=dir.xz/(max(h,0.)+.19);
    float veil=fbm(p*.015+wind*.53+vec2(.32,.12));
    sky+=vec3(.13,.045,.11)*smoothstep(.40,.70,veil)*(1.-warmth*.5);
    float disk=exp(-radial*radial*6.)*vis;
    float a=atan(e.y*1.25,e.x);
    float corona=fbm(vec2(cos(a),sin(a))*.08+vec2(.45,.17)+wind);
    float rings=exp(-abs(radial-.378-.025*(corona-.5))*70.)*.38
              +exp(-abs(radial-.402)*260.)*.18;
    float rays=(.5+.5*cos(26.*a+7.*corona))*(.5+.5*cos(17.*a-4.*corona));
    sky+=vis*(ramp(2.,25.,age)*(1.-ramp(93.,114.,age)))*(vec3(.62,.145,.065)*rings+vec3(.39,.044,.07)*rays*disk);
    // A colossal astral iris opening in a lotus-shaped breach, not a camera billboard.
    vec2 q=e/vec2(.305,.145); float lid=(1.-q.x*q.x)*open;
    float aperture=vis*(1.-ramp(lid-.044,lid+.004,abs(q.y)))*(1.-ramp(.99,1.04,abs(q.x)));
    vec2 iris=e/vec2(.117,.129); float r=length(iris);
    float streak=fbm(iris*.20+vec2(.39,.08))*.75+cos(lon*51.+7.*sin(lon*9.)+11.*r)*.12;
    vec3 white=mix(vec3(.44,.046,.073),vec3(.98,.42,.24),clamp(1.-abs(q.x),0.,1.));
    vec3 ruby=mix(vec3(.32,.018,.087),vec3(1.,.41,.12),clamp(streak+.40*(1.-r),0.,1.));
    ruby+=vec3(.68,.22,.08)*exp(-abs(r-.88)*17.);
    vec3 eye=mix(white,ruby,1.-ramp(.9,1.02,r));
    float pupil=length(iris/vec2(.16+.12*(1.-ramp(33.,43.,age)),.87));
    eye=mix(vec3(.026,.006,.035),eye,ramp(.78,1.,pupil));
    eye+=vec3(1.,.65,.34)*exp(-length(iris-vec2(-.32,.36))*22.);
    sky=mix(sky,eye,aperture);
    float lidline=exp(-abs(abs(q.y)-lid)*30.)*(1.-ramp(.91,1.04,abs(q.x)));
    sky+=vis*open*lidline*vec3(.92,.26,.14);
    // Structured violet storm bands, silver-red rims lit towards the rift.
    vec2 base=p*.041+wind;vec2 warp=vec2(veil-.48,fbm(base*.57+vec2(.69,.57))-.49);
    float c=fbm(base+warp*.085);
    float dense=ramp(.455,.624,c)*ramp(-.075,.13,h);
    float nearDensity=fbm(base+warp*.085-normalize(dir.xz-sun.xz+vec2(.0001))*.004);
    float rim=clamp((c-nearDensity)*5.8,0.,1.)+exp(-abs(c-.487)*31.)*.42;
    vec3 mass=mix(vec3(.13,.067,.155),vec3(.04,.028,.085),ramp(.49,.66,c));
    mass+=rim*mix(vec3(.34,.17,.30),vec3(.92,.31,.22),ramp(-.18,.96,sd));
    sky=mix(sky,mass,dense*(.97-.56*aperture));
    sky+=vis*pop*.18*(.4+disk)*vec3(.96,.49,.32);
    fragColor=vec4(clamp(sky,0.,1.),SkyMix);
}
