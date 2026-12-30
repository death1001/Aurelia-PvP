#version 150
uniform float SkyMix,SkyTime,CastAge;
uniform sampler2D Sampler0;
in vec3 worldRay;
out vec4 fragColor;
const mat2 turn=mat2(.862,.506,-.506,.862);
float cloud(vec2 q){
 float f=0.,amp=.52;
 for(int i=0;i<5;i++){f+=amp*texture(Sampler0,q).r;q=turn*q*2.08+vec2(.37,.13);amp*=.5;}
 return f;
}
float stroke(float d,float w){return 1.-smoothstep(w,w+.0019,abs(d));}
void main(){
 vec3 d=normalize(worldRay);
 float age=max(0.,CastAge),t=SkyTime;
 float night=step(0.,CastAge)*(1.-smoothstep(100.,130.,age));
 float flash=step(100.,age)*exp(-.35*max(0.,age-100.));
 // Stable direction across the hand-off. Cloud parallax comes from world ray, never camera position.
 vec3 sun=normalize(vec3(.22,.49,-.84));
 vec3 u=normalize(cross(vec3(0.,1.,0.),sun)),v=cross(sun,u);
 vec2 q=vec2(dot(d,u),dot(d,v));
 float r=length(q),a=atan(q.y,q.x+.000001),front=smoothstep(.1,.85,dot(d,sun));
 float h=abs(d.y),haze=exp(-abs(d.y-.035)*4.);
 vec3 zen=mix(vec3(.24,.033,.091),vec3(.025,.018,.073),night);
 vec3 sky=mix(zen,mix(vec3(.96,.33,.077),vec3(.56,.086,.078),night),haze);
 vec2 wind=t*vec2(.0018,-.001);
 vec2 p=d.xz/(h+.165)*.046;
 float w=cloud(p*.72+wind);
 vec2 base=p+wind+vec2(w,cloud(p*.83-wind))*.123;
 float n=cloud(base),light=cloud(base-.008*normalize(d.xz-sun.xz+.00001));
 vec3 bank=mix(vec3(.34,.057,.081),vec3(.057,.022,.068),smoothstep(.44,.68,n));
 bank+=vec3(1.,.43,.11)*(.23*exp(-abs(n-.49)*39.)+clamp((n-light)*4.,0.,.74))*(.45+.55*front);
 sky=mix(sky,bank,smoothstep(.435,.63,n)*smoothstep(-.01,.145,d.y));
 sky+=vec3(.36,.082,.028)*front*exp(-r*2.)+flash*vec3(.21,.09,.023);
 float radius=.176+night*(.063*smoothstep(0.,36.,age)-.047*smoothstep(94.,100.,age));
 float rim=r-radius;
 vec2 dir=vec2(cos(a),sin(a));
 float plasma=cloud(.13*dir+.013*t+q*.12);
 float ray=pow(.5+.5*cos(73.*a+32.*plasma+.57*t),4.);
 float fan=exp(-max(0.,rim)*(13.-5.*ray));
 vec3 gold=vec3(1.,.61,.19),fire=vec3(1.,.156,.027);
 vec3 glow=sky+fire*fan*(.32+.38*ray+.28*plasma);
 for(int i=0;i<2;i++){
  float k=float(i),b=a+(1.-2.*k)*t*.058;
  float loop=.013+.098*pow(.5+.5*cos(b*(7.+4.*k)+plasma*8.),4.);
  float arc=rim-.113-.058*k;
  float tooth=pow(.5+.5*cos(b*48.),9.);
  glow+=fire*exp(-abs(rim-loop)*215.)*.62;
  glow+=gold*night*(.56*stroke(arc,.0008)*smoothstep(-.7,-.58,cos(8.*b))+
      .76*stroke(arc-.011,.0009+.012*tooth)*tooth);
 }
 glow+=gold*exp(-abs(rim)*171.)*(.89+flash*.75);
 float crown=abs(fract((a+.033*t)*1.27323954+.5)-.5);
 glow+=night*gold*stroke(crown*.51+abs(rim-.151)*.6-.043,.002);
 glow=mix(sky,glow,smoothstep(-.12,.08,d.y));
 float lava=cloud(q*.57+wind*1.4);
 vec3 disk=mix(vec3(.73,.082,.012),vec3(1.,.68,.18),smoothstep(.26,.7,lava));
 vec3 basalt=vec3(.024,.013,.038)+vec3(.18,.012,.006)*exp(-abs(lava-.49)*120.)+.18*fire*exp(-abs(rim)*85.);
 disk=mix(disk,basalt,night*smoothstep(0.,22.,age));
 vec3 result=mix(disk,glow,smoothstep(-.002,.002,rim));
 result+=vec3(1.,.85,.55)*exp(-abs(rim)*321.)*.77;
 fragColor=vec4(clamp(mix(sky,result,front),0.,1.),SkyMix);
}
