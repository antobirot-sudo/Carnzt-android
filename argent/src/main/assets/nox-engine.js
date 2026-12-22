/* NOX — moteur d'atmosphère : heure solaire, météo, paysage par plans, sphère vivante.
   Tout se passe dans un seul canvas WebGL placé derrière l'interface ; l'interface ne lit que des variables CSS. */
(()=>{
const S=window.NOX_SCENES,LSK='nox-set',root=document.documentElement;
const clamp=(x,a,b)=>x<a?a:x>b?b:x,mix=(a,b,t)=>a+(b-a)*t,smooth=(a,b,x)=>{x=clamp((x-a)/(b-a),0,1);return x*x*(3-2*x)};
const set=(()=>{let v={};try{v=JSON.parse(localStorage.getItem(LSK))||{}}catch(e){}return Object.assign({theme:'auto',city:{n:'Madrid',lat:40.4168,lon:-3.7038},wx:true,q:'bal',priv:false,rem:false,wg:'i',due:true},v)})();
const save=()=>{try{localStorage.setItem(LSK,JSON.stringify(set))}catch(e){}};
const RM=matchMedia('(prefers-reduced-motion:reduce)');

/* ——— Soleil : calcul local (formules de la NOAA, précision d'environ une minute) ——— */
const rad=Math.PI/180;
function sunAlt(d,lat,lon){const n=d/864e5+2440587.5-2451545,L=(280.46+.9856474*n)%360,g=(357.528+.9856003*n)*rad,l=(L+1.915*Math.sin(g)+.02*Math.sin(2*g))*rad,e=(23.439-4e-7*n)*rad;
 const ra=Math.atan2(Math.cos(e)*Math.sin(l),Math.cos(l)),de=Math.asin(Math.sin(e)*Math.sin(l)),st=((18.697374558+24.06570982441908*n)%24)*15*rad+lon*rad,h=st-ra;
 return Math.asin(Math.sin(lat*rad)*Math.sin(de)+Math.cos(lat*rad)*Math.cos(de)*Math.cos(h))/rad}
function sunTimes(day,lat,lon){const t0=new Date(day);t0.setHours(0,0,0,0);let up=null,dn=null,p=sunAlt(+t0,lat,lon);for(let m=5;m<=1440;m+=5){const a=sunAlt(+t0+m*6e4,lat,lon);if(p<-.833&&a>=-.833)up=new Date(+t0+(m-5*(a+.833)/(a-p))*6e4);if(p>=-.833&&a<-.833)dn=new Date(+t0+(m-5*(a+.833)/(a-p))*6e4);p=a}return{up,dn}}
/* position sur le cycle : 0 Minuit · 1 Horizon · 2 Aurore */
function cycle(now){const a=sunAlt(now,set.city.lat,set.city.lon);return a<=-2?smooth(-9,-3,a):1+smooth(1.5,9,a)}

/* ——— Couleurs : interpolation perceptuelle OKLab ——— */
const lin=c=>c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4),gam=c=>c<=.0031308?c*12.92:1.055*Math.pow(c,1/2.4)-.055;
function toLab(h){let r,g,b,a=1;if(h[0]==='#'){r=parseInt(h.slice(1,3),16);g=parseInt(h.slice(3,5),16);b=parseInt(h.slice(5,7),16);if(h.length>7)a=parseInt(h.slice(7,9),16)/255}
 r=lin(r/255);g=lin(g/255);b=lin(b/255);const l=Math.cbrt(.4122214708*r+.5363325363*g+.0514459929*b),m=Math.cbrt(.2119034982*r+.6806995451*g+.1073969566*b),s=Math.cbrt(.0883024619*r+.2817188376*g+.6299787005*b);
 return[.2104542553*l+.793617785*m-.0040720468*s,1.9779984951*l-2.428592205*m+.4505937099*s,.0259040371*l+.7827717662*m-.808675766*s,a]}
function fromLab(L){const l=(L[0]+.3963377774*L[1]+.2158037573*L[2])**3,m=(L[0]-.1055613458*L[1]-.0638541728*L[2])**3,s=(L[0]-.0894841775*L[1]-1.291485548*L[2])**3;
 return[4.0767416621*l-3.3077115913*m+.2309699292*s,-1.2684380046*l+2.6097574011*m-.3413193965*s,-.0041960863*l-.7034186147*m+1.707614701*s].map(c=>Math.round(clamp(gam(clamp(c,0,1)),0,1)*255)).concat(+L[3].toFixed(3))}
const css=c=>'rgba('+c.join(',')+')';
// chaque ligne : Minuit, Horizon, Aurore. « s » suit la nuit → jour en continu ; « p » (papier) bascule d'un bloc pour ne jamais passer par un gris illisible
const TOK={
 bg:['#02080F','#02132A','#F6F9FD','p'],ink:['#F5F9FC','#F5F9FC','#0A1D3C','p'],ink2:['#AABFD1','#B4C9E0','#3B5372','p'],ink3:['#71889E','#7E9ABA','#687F9B','p'],
 card:['#0A1521D6','#0C2746B8','#FFFFFFD9','p'],card2:['#0E1B29','#0B2645','#FFFFFF','p'],sheet:['#07111C','#04182F','#F1F6FC','p'],sep:['#BFD9EE36','#C4DEF84A','#0F3B7224','p'],rim:['#C8E2F640','#C8E2F600','#FFFFFFFF','p'],
 fill:['#9CC4E01F','#9CC8F024','#1B56A014','p'],fill2:['#9CC4E03D','#9CC8F045','#1B56A026','p'],thumb:['#2A4259','#2A5789','#FFFFFF','p'],
 acc:['#A6DAFB','#7CC1FA','#0D4DC0','p'],btn:['#91CCF5','#91CCF5','#0D4DC0','p'],onbtn:['#06121F','#04162E','#FFFFFF','p'],
 r1:['#DCE8F2','#8ECBFC','#0A43B0','p'],r2:['#84BDF2','#4D8FD6','#5C97F5','p'],r3:['#5F8AAE','#D5E8FB','#9CC3F6','p'],
 gain:['#CFE9FB','#CFE9FB','#0B47B8','p'],dep:['#7FA3C2','#7FA9D6','#5578A6','p'],inv:['#91CCF5','#7CC1FA','#3F86EE','p'],neg:['#B9C6D6','#BCCCE0','#4A5F7E','p'],del:['#8E5F6C','#8E5F74','#B25468','p'],
 glow:['#0E2A44','#15508C','#CFE2F8','s'],dockt:['#0E1C2A80','#0B2A4C80','#244A72C9','s'],dockb:['#0F2030E6','#0C2D52E6','#2B527BEB','s'],blob:['#9CC4E02E','#8FC4F533','#FFFFFF2B','s'],plusa:['#5E93BE','#5AA1E6','#3F86D6','s'],plusb:['#16324C','#123F70','#0C4590','s']};
for(const k in TOK)TOK[k]=TOK[k].slice(0,3).map(toLab).concat(TOK[k][3]);
let lastCss='';
function paint(cy,paper){const o=[];for(const k in TOK){const t=TOK[k],h=Math.min(cy,1);let c;
  if(t[3]==='p'){const d=[0,1,2,3].map(i=>mix(t[0][i],t[1][i],h));c=[0,1,2,3].map(i=>mix(d[i],t[2][i],paper))}
  else c=cy<=1?[0,1,2,3].map(i=>mix(t[0][i],t[1][i],cy)):[0,1,2,3].map(i=>mix(t[1][i],t[2][i],cy-1));
  o.push('--'+k+':'+css(fromLab(c)))}
 const s=o.join(';');if(s!==lastCss){lastCss=s;let st=paint.el||(paint.el=document.head.appendChild(document.createElement('style')));st.textContent='html:root:root{'+s+'}';if(window.NOXP)window.NOXP()}}

/* ——— Météo (Open-Meteo, sans clé) : facultative, en cache, jamais bloquante ——— */
const WX0={sun:.35,cloud:.15,fog:0,rain:0,snow:0,k:'clear'};
let wx=Object.assign({},WX0),wxT=Object.assign({},WX0),wxInfo=null;
function wxFrom(code,cc,fogv){const w=Object.assign({},WX0,{cloud:cc/100});w.sun=clamp(1-cc/70,0,1);
 if(code===45||code===48){w.fog=1;w.sun=0;w.k='fog'}else if(code>=71&&code<=77||code===85||code===86){w.snow=1;w.sun=.1;w.k='snow'}else if(code>=51&&code<=67||code>=80&&code<=82||code>=95){w.rain=code>=61?1:.55;w.sun=0;w.k='rain'}else w.k=cc>65?'cloud':'clear';return w}
const WXL={clear:'Dégagé',cloud:'Nuageux',fog:'Brouillard',rain:'Pluie',snow:'Neige'};
let http=(u)=>fetch(u).then(r=>r.text());
async function weather(force){if(!set.wx){wxT=Object.assign({},WX0);wxInfo=null;return}
 let c=null;try{c=JSON.parse(localStorage.getItem('nox-wx'))}catch(e){}
 const same=c&&c.lat===set.city.lat&&c.lon===set.city.lon;if(same&&Date.now()-c.at<12*36e5){wxInfo=c;wxT=wxFrom(c.code,c.cc)}
 if(!force&&same&&Date.now()-c.at<45*6e4)return;
 try{const j=JSON.parse(await http('https://api.open-meteo.com/v1/forecast?latitude='+set.city.lat+'&longitude='+set.city.lon+'&current=temperature_2m,weather_code,cloud_cover'));
  if(j.current){c={at:Date.now(),lat:set.city.lat,lon:set.city.lon,code:j.current.weather_code,cc:j.current.cloud_cover,t:Math.round(j.current.temperature_2m)};localStorage.setItem('nox-wx',JSON.stringify(c));wxInfo=c;wxT=wxFrom(c.code,c.cc);wake()}}catch(e){}}
async function cities(q){const j=JSON.parse(await http('https://geocoding-api.open-meteo.com/v1/search?count=5&language=fr&name='+encodeURIComponent(q)));return(j.results||[]).map(r=>({n:r.name,lat:+r.latitude.toFixed(3),lon:+r.longitude.toFixed(3),s:[r.admin1,r.country].filter(Boolean).join(', ')}))}

/* ——— WebGL ——— */
const cv=document.getElementById('sky');let gl=null,P={},tex={},buf,snowB,N=0,ready=0,W=384,H=360,dpr=1;
const QL={eco:{n:1500,d:1.25,f:20},bal:{n:3200,d:2,f:30},max:{n:5000,d:2.75,f:60}};let qDrop=0;
const q=()=>{const b=QL[set.q]||QL.bal;return{n:Math.max(1500,Math.round(b.n*(1-qDrop*.25))),d:Math.max(1,b.d*(1-qDrop*.2)),f:b.f}};
const VS='attribute vec2 a;varying vec2 p;void main(){p=a;gl_Position=vec4(a,0.,1.);}';
const FS=`precision highp float;varying vec2 p;
uniform vec2 uR;uniform float uT,uTop,uPar,uFade,uPx;uniform vec3 uW,uPage;uniform vec4 uOrb;uniform float uGlow,uInkO,uShine;uniform vec4 uWx;uniform float uSun;
uniform sampler2D tA,tAm,tB,tBm,tC,tCm,tN,tR;uniform vec2 yA,yB,yC;
float ns(vec2 q){return texture2D(tN,q).r;}
vec3 sky(float v,float row){return texture2D(tR,vec2(clamp(v/.72,0.,1.),(row+.5)/3.)).rgb;}
vec4 land(sampler2D t,sampler2D m,vec2 y,float u,float v){float h=y.y-y.x,s=clamp((v-y.x)/h,0.,1.);float d=texture2D(m,vec2(u,s)).g;
 float o=uPar*uPx*mix(3.,9.,d);float s2=clamp((v+o-y.x)/h,0.002,.998);vec2 md=texture2D(m,vec2(u,s2)).rg;vec4 c=vec4(texture2D(t,vec2(u,s2)).rgb,md.r*step(y.x,v+o));
 c.rgb=mix(c.rgb,vec3(dot(c.rgb,vec3(.3,.5,.2)))*vec3(.72,.86,1.),uWx.y*.25);return c;}
vec3 scene(int i,float u,float v){float row=i==0?0.:i==1?1.:2.;vec2 y=i==0?yA:i==1?yB:yC;float wl=y.y;
 float my=v,wet=0.,dv=0.;
 if(i<2&&v>wl){dv=v-wl;wet=1.;float per=dv/(.02+dv);float rp=(ns(vec2(u*1.2+uT*.004,dv*7.-uT*.012))-.5)*(.6+uWx.y*1.5)+(ns(vec2(u*3.-uT*.006,dv*26.+uT*.02))-.5)*(.35+uWx.y*1.6);
  u+=rp*.018*per;my=wl-dv*1.55-rp*.05*per;}
 vec4 c;float my2=my;
 if(i==0)c=land(tA,tAm,y,u,my);else if(i==1)c=land(tB,tBm,y,u,my);else c=land(tC,tCm,y,u,my);
 if(wet>.5){vec4 e;for(int k=1;k<4;k++){float vv=my-float(k)*.016;if(i==0)e=land(tA,tAm,y,u,vv);else e=land(tB,tBm,y,u,vv);c+=e;}c*=.25;}
 float dep=i==0?texture2D(tAm,vec2(u,clamp((my-y.x)/(y.y-y.x),0.,1.))).g:i==1?texture2D(tBm,vec2(u,clamp((my-y.x)/(y.y-y.x),0.,1.))).g:texture2D(tCm,vec2(u,clamp((my-y.x)/(y.y-y.x),0.,1.))).g;
 vec3 sk=sky(my,row);
 // nuages très lents
 float cl=ns(vec2(u*.5+uT*.0016,my*1.1))*.6+ns(vec2(u*1.3-uT*.0011,my*2.4+.3))*.4;cl=smoothstep(.62-uWx.x*.24,.95,cl)*smoothstep(.05,.42,my);
 vec3 hz=sky(.6,row);sk=mix(sk,mix(hz,vec3(.7,.82,.93),i==2?.45:.1),cl*(.16+.4*uWx.x));
 // sommets plus clairs au soleil et sous la neige
 float l=dot(c.rgb,vec3(.3,.5,.2));c.rgb*=1.+(uSun*.14+uWx.w*.16+uShine*.35)*smoothstep(.45,.9,l);c.rgb*=1.-uWx.x*.1-uWx.y*.16;
 // brouillard : les plans lointains s'effacent d'abord
 float fog=uWx.z*(1.-dep*.85);c.rgb=mix(c.rgb,hz,clamp(fog*.85,0.,.92));
 vec3 o=mix(sk,c.rgb,c.a);
 // brume entre les plans
 float b=smoothstep(wl-.15,wl-.02,my)*(i==2?1.:.8);float m=ns(vec2(u*.7+uT*.003,my*2.2-uT*.0006))*.65+ns(vec2(u*1.7-uT*.0022,my*4.+.5))*.35;
 float mi=b*smoothstep(.36,.78,m)*(.24+.42*uWx.x+.5*uWx.z)*(1.-uSun*.4);o=mix(o,mix(hz,vec3(.93,.965,1.),i==2?.9:.12),mi*(1.-dep*.35));
 if(wet>.5){float sp=(ns(vec2(u*.6,dv*30.+uT*.006))-.45)*.35;o*=(.66+sp)*(1.-smoothstep(.0,.3,dv)*.55);o=mix(o,sky(.05,row),smoothstep(.02,.26,dv)*.45);
  // traînée de la sphère sur l'eau
  float gx=(p.x*.5+.5)-uOrb.x;float col=exp(-gx*gx/(.004+dv*.05))*exp(-dv*9.);float st=.45+.9*ns(vec2(u*2.6,dv*42.-uT*.03));o+=vec3(.42,.72,1.)*col*st*(i==1?.75:.12)*uGlow;
  o+=vec3(.55,.78,.95)*exp(-dv*uR.x*.35/uR.x*900.)*.5;}
 if(i==0){vec2 g=floor(vec2(p.x*.5+.5,v)*120.);float r=fract(sin(dot(g,vec2(12.98,78.23)))*43758.5);float r2=fract(r*57.31);vec2 f=fract(vec2(p.x*.5+.5,v)*120.)-.5-(vec2(r2,fract(r2*31.7))-.5)*.6;float star=step(.965,r)*smoothstep(.16*(.5+r2),.0,length(f));o+=vec3(.7,.85,1.)*star*.55*(1.-c.a)*(1.-wet)*clamp(1.-uWx.x*1.3-uWx.y-uWx.z,0.,1.)*smoothstep(.5,.2,v);}
 float en=i==0?.88:i==1?.76:.835;float st=i==0?.74:i==1?.58:.70;return mix(o,uPage,smoothstep(st,en,v));}
void main(){float u=p.x*.5+.5,vv=(1.-(p.y*.5+.5))*uR.y/uR.x,v=vv-uTop;v=max(v,0.);vec3 c=vec3(0.);
 if(uFade>.004){if(uW.x>.003)c+=scene(0,u,v)*uW.x;if(uW.y>.003)c+=scene(1,u,v)*uW.y;if(uW.z>.003)c+=scene(2,u,v)*uW.z;}
 float a=uFade;
 // corps sombre et halo de la sphère
 vec2 q=vec2(u,vv)-uOrb.xy;float d=length(q)/uOrb.z;vec2 n=q/max(length(q),1e-4);
 float in_=smoothstep(1.005,.97,d);c*=mix(1.,.46+.3*d*d,in_*uOrb.w*(1.-uInkO));
 float tr=pow(clamp(dot(n,normalize(vec2(.75,-.62)))*.5+.5,0.,1.),2.),bl=pow(clamp(dot(n,normalize(vec2(-.62,.78)))*.5+.5,0.,1.),2.2);
 float ha=d>1.?exp(-(d-1.)*9.):pow(clamp(d,0.,1.),9.);vec3 g=(vec3(.62,.82,1.)*tr*.5+vec3(.16,.46,.92)*bl*.62+vec3(.25,.5,.8)*.05)*ha*uGlow*uOrb.w*(1.-uInkO);
 c=c*a+g;gl_FragColor=vec4(c,clamp(max(a,max(g.r,g.b)*.85),0.,1.));}`;
const PV=`precision highp float;attribute vec4 a;attribute vec3 b;uniform vec2 uR;uniform vec4 uOrb;uniform float uT,uD,uForm,uInkO,uBr,uConv,uDisp,uWave,uRing,uRingT,uSpin,uDens;uniform vec3 uTouch;uniform vec2 uDrag;uniform vec2 uDot;
varying vec4 vC;
vec3 rx(vec3 q,float t){float c=cos(t),s=sin(t);return vec3(q.x,q.y*c-q.z*s,q.y*s+q.z*c);}vec3 ry(vec3 q,float t){float c=cos(t),s=sin(t);return vec3(q.x*c+q.z*s,q.y,-q.x*s+q.z*c);}
void main(){vec3 q;float lum,sz;float s1=b.x,s2=b.y;
 if(a.w<.5){ // enveloppe : spirale de Fibonacci, courants asymétriques
  q=a.xyz;vec3 f=q*2.6+vec3(uT*.11,-uT*.07,uT*.09);vec3 c=vec3(sin(f.y+1.7*sin(f.z)),sin(f.z*1.3+1.1*sin(f.x)),sin(f.x*.9+1.4*sin(f.y)));
  q+=c*.035*uDens;q=ry(rx(q,.42),uSpin);q=q/length(q)*(1.+.018*sin(uT*.5+s1*6.28)+.03*(s2-.5)*step(.86,s1));
  float fr=q.z*.5+.5,rim=1.-abs(q.z);lum=mix(.2,.72,fr)+rim*rim*.5;sz=mix(.75,1.55,s2)*mix(.8,1.1,fr);
 }else{ // courants : un ruban de lignes qui se resserre au centre puis s'ouvre
  float k=a.x,t=fract(a.y+uT*.012*(.7+.6*s1));float o=1.-t;float w=.16*sin(uT*.23+k*2.)+.05*sin(uT*.4);
  vec2 A=vec2(-.93+.30*(k*.5+.5),-.12-.62*(k*.5+.5)),B=vec2(-.46+.1*k,.16-.30*k+w*.3),C=vec2(.12,-.02-.15*k+w*.4),D=vec2(.84-.05*k,.56-.17*k);
  vec2 x=o*o*o*A+3.*o*o*t*B+3.*o*t*t*C+t*t*t*D;float l=length(x);x*=min(1.,.985/max(l,.001));q=vec3(x,sqrt(max(0.,1.-dot(x,x))));
  lum=(.22+.78*sin(3.1416*pow(t,.62)))*mix(.5,1.05,1.-abs(k)*.6);sz=mix(.62,.95,s2)*(1.+.35*t);lum*=smoothstep(0.,.06,t)*smoothstep(1.,.93,t);}
 // toucher : les points s'écartent du doigt, une onde traverse la sphère
 vec2 dv=q.xy-uTouch.xy;float dd=length(dv),fr2=smoothstep(-.3,.5,q.z);q.xy+=dv/max(dd,.05)*uTouch.z*.24*exp(-dd*dd*5.)*fr2;q.xy+=uDrag*exp(-dd*dd*2.6)*.16*fr2;
 float wv=sin(dd*13.-uT*9.)*exp(-dd*1.9)*uWave;q*=1.+wv*.055;lum+=wv*.5;
 // réactions : convergence, dispersion, anneau orbital
 q*=mix(1.,.34+.5*s1,uConv);q+=normalize(q+vec3(s1-.5,s2-.5,.1))*uDisp*(s2*.34);
 if(uRing>.001&&s1>.74){float th=s2*6.2832+uRingT;vec3 rg=vec3(cos(th)*1.38,sin(th)*.30,sin(th)*1.2);rg=vec3(rg.x*.94-rg.y*.34,rg.x*.34+rg.y*.94,rg.z);q=mix(q,rg,uRing);lum=mix(lum,.95,uRing);}
 q*=uBr;vec2 c=uOrb.xy+vec2(q.x,-q.y)*uOrb.z*(1.+q.z*.035);
 // formation : tout part du point bleu du logo
 float fo=clamp(uForm*1.5-s1*.5,0.,1.);fo=fo*fo*(3.-2.*fo);vec2 e=uDot+vec2(cos(s2*40.),sin(s2*40.))*.012;c=mix(e,c,fo);c+=vec2(-(c.y-e.y),c.x-e.x)*sin(fo*3.1416)*.35;
 float asp=uR.y/uR.x;gl_Position=vec4(c.x*2.-1.,1.-c.y/asp*2.,0.,1.);
 float li=clamp(dot(normalize(vec3(q.xy,.35)),normalize(vec3(.62,.6,.4)))*.5+.5,0.,1.),bl=clamp(dot(normalize(q.xy+.0001),normalize(vec2(-.6,-.8)))*.5+.5,0.,1.);
 vec3 night=mix(mix(vec3(.50,.70,.90),vec3(.96,.985,1.),li*li),vec3(.30,.66,1.),bl*bl*.8*(1.-.7*step(.5,a.w)));vec3 day=mix(vec3(.05,.27,.70),vec3(.20,.50,.92),li);
 float al=lum*mix(.62,1.12,li)*mix(.5,1.,fo);vC=vec4(mix(night,day,uInkO),clamp(al,0.,1.));
 gl_PointSize=max(1.,sz*uD*mix(.72,1.,clamp(uOrb.z/.17,0.,1.))*1.32);}`;
const PF=`precision highp float;varying vec4 vC;uniform float uInkO;void main(){float d=length(gl_PointCoord-.5)*2.;float a=smoothstep(1.,.35,d)*vC.a;gl_FragColor=vec4(vC.rgb*a,a*mix(.55,1.,uInkO));}`;
const SV=`precision highp float;attribute vec4 a;uniform vec2 uR;uniform float uT,uD,uAmt,uTop;varying float o;void main(){float sp=.018+.02*a.z;float y=fract(a.y+uT*sp);float x=fract(a.x+sin(uT*.35+a.w*6.3)*.012+uT*.003);float asp=uR.y/uR.x;gl_Position=vec4(x*2.-1.,1.-(y*.74+uTop)/asp*2.,0.,1.);o=uAmt*smoothstep(0.,.12,y)*smoothstep(1.,.75,y)*(.25+.4*a.z);gl_PointSize=uD*(1.2+1.6*a.z);}`;
const SF=`precision highp float;varying float o;void main(){float a=smoothstep(1.,.2,length(gl_PointCoord-.5)*2.)*o;gl_FragColor=vec4(vec3(.93,.97,1.)*a,a);}`;
function prog(v,f){const pr=gl.createProgram();for(const[t,s]of[[gl.VERTEX_SHADER,v],[gl.FRAGMENT_SHADER,f]]){const o=gl.createShader(t);gl.shaderSource(o,s);gl.compileShader(o);if(!gl.getShaderParameter(o,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(o));gl.attachShader(pr,o)}
 gl.bindAttribLocation(pr,0,'a');gl.bindAttribLocation(pr,1,'b');gl.linkProgram(pr);if(!gl.getProgramParameter(pr,gl.LINK_STATUS))throw new Error('link '+gl.getProgramInfoLog(pr));const u={};const n=gl.getProgramParameter(pr,gl.ACTIVE_UNIFORMS);for(let i=0;i<n;i++){const k=gl.getActiveUniform(pr,i).name;u[k]=gl.getUniformLocation(pr,k)}return{p:pr,u}}
function texture(unit,src,w,h,fmt,rep){const t=gl.createTexture();gl.activeTexture(gl.TEXTURE0+unit);gl.bindTexture(gl.TEXTURE_2D,t);gl.pixelStorei(gl.UNPACK_ALIGNMENT,1);
 if(w)gl.texImage2D(gl.TEXTURE_2D,0,fmt,w,h,0,fmt,gl.UNSIGNED_BYTE,src);else gl.texImage2D(gl.TEXTURE_2D,0,gl.RGB,gl.RGB,gl.UNSIGNED_BYTE,src);
 const r=rep?gl.REPEAT:gl.CLAMP_TO_EDGE;gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_S,r);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_T,r);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.LINEAR);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MAG_FILTER,gl.LINEAR)}
function noise(){const n=256,o=new Float32Array(n*n);let amp=.5,tot=0;for(let f=4;f<=64;f*=2){const g=new Float32Array(f*f).map(Math.random);for(let y=0;y<n;y++)for(let x=0;x<n;x++){const fx=x/n*f,fy=y/n*f,ix=fx|0,iy=fy|0,a=smooth(0,1,fx-ix),b=smooth(0,1,fy-iy),X=(ix+1)%f,Y=(iy+1)%f;o[y*n+x]+=amp*mix(mix(g[iy*f+ix],g[iy*f+X],a),mix(g[Y*f+ix],g[Y*f+X],a),b)}tot+=amp;amp*=.55}
 let lo=9,hi=0;for(const v of o){if(v<lo)lo=v;if(v>hi)hi=v}const u=new Uint8Array(n*n);for(let i=0;i<u.length;i++)u[i]=(o[i]-lo)/(hi-lo)*255;return u}
function points(){const n=q().n,ln=Math.round(n*.4),fn=n-ln,A=new Float32Array(n*7),ord=[...Array(n).keys()];for(let i=n-1;i>0;i--){const j=Math.random()*(i+1)|0;[ord[i],ord[j]]=[ord[j],ord[i]]}
 const ga=Math.PI*(3-Math.sqrt(5)),L=20;for(let i=0;i<n;i++){const o=ord[i]*7;if(i<fn){const y=1-(i+.5)/fn*2,r=Math.sqrt(1-y*y),t=ga*i;const j=()=>(Math.random()-.5)*.055;A.set([Math.cos(t)*r+j(),y+j(),Math.sin(t)*r+j(),0],o)}else{const k=(i-fn)%L;A.set([k/(L-1)*2-1,Math.floor((i-fn)/L)/(ln/L)+(k%2)*.013,0,1],o)}A[o+4]=Math.random();A[o+5]=Math.random();A[o+6]=0}
 N=n;gl.bindBuffer(gl.ARRAY_BUFFER,buf);gl.bufferData(gl.ARRAY_BUFFER,A,gl.STATIC_DRAW)}
const img=s=>new Promise((r,j)=>{const i=new Image;i.onload=()=>r(i);i.onerror=j;i.src=s});
/* filet de sécurité : si la 3D fait tomber la page deux fois de suite avant d'avoir tenu 2 s, on démarre sans elle.
   Changer la fluidité dans les réglages lui redonne sa chance. */
const GLK='nox-gl',glN=()=>{try{return +localStorage.getItem(GLK)||0}catch(e){return 0}},glS=v=>{try{localStorage.setItem(GLK,v)}catch(e){}};
async function init(){if(glN()>=2){root.classList.add('nogl');return}glS(glN()+1);try{gl=cv.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:false,powerPreference:'default',preserveDrawingBuffer:!!window.NOX_TEST})}catch(e){}
 if(!gl){glS(0);root.classList.add('nogl');return}
 P.land=prog(VS,FS);P.orb=prog(PV,PF);P.snow=prog(SV,SF);tex.quad=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,tex.quad);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),gl.STATIC_DRAW);
 buf=gl.createBuffer();points();snowB=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,snowB);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(90*4).map(Math.random),gl.STATIC_DRAW);
 texture(6,noise(),256,256,gl.LUMINANCE,true);texture(7,new Uint8Array(S.ramp),64,3,gl.RGB);
 const im=await Promise.all(['minuit','horizon','aurore'].flatMap(k=>[img(S[k].rgb),img(S[k].m)]));im.forEach((x,i)=>texture(i,x));
 ready=1;resize();wake();root.classList.remove('nogl');root.classList.add('glok');setTimeout(()=>glS(0),900)}
document.addEventListener('visibilitychange',()=>{if(document.hidden)glS(0)});
function resize(){W=cv.clientWidth||innerWidth;H=cv.clientHeight||W*.95;const d=Math.min(window.devicePixelRatio||1,q().d);dpr=d;const w=Math.round(W*d),h=Math.round(H*d);if(cv.width!==w||cv.height!==h){cv.width=w;cv.height=h}wake()}

/* ——— État animé ——— */
const spr=(k,c)=>({x:0,v:0,t:0,k,c,step(dt){const n=Math.max(1,Math.ceil(dt/.008)),h=dt/n;for(let i=0;i<n;i++){this.v+=((this.t-this.x)*this.k-this.v*this.c)*h;this.x+=this.v*h}},rest(e){return Math.abs(this.t-this.x)<e&&Math.abs(this.v)<e*8}});
const o={x:spr(120,20),y:spr(120,20),r:spr(120,18),dock:spr(150,24),fade:spr(90,19),tx:0,ty:0,ts:spr(190,13),dx:spr(170,11),dy:spr(170,11),wave:0,form:RM.matches?1:0};
let cy=0,cyT=0,paper=0,paperT=0,comp='side',tabHome=true,scroll=0,top_=29,busyUntil=0,ev=null,tNow=0,last=0,lastDraw=0,raf=0,paused=false,spin=0,density=1,first=true,slow=0,hold=0,cbComp=()=>{},cbPaper=()=>{},shine=0;
const POS={side:[.766,.352,.174],center:[.5,.30,.128]};
function targetCycle(){return set.theme==='minuit'?0:set.theme==='horizon'?1:set.theme==='aurore'?2:cycle(Date.now())}
// la composition centrée n'appartient qu'à Horizon ; elle change hors interaction
const compFor=c=>c>.55&&c<1.45?'center':'side';
function env(force){cyT=targetCycle();const p=cyT>1.5?1:0;if(first||RM.matches){cy=cyT;paper=paperT=p;first=false}
 const quiet=force||Date.now()-hold>1200;if(quiet){if(p!==paperT){paperT=p}const c=compFor(cyT);if(c!==comp){comp=c;cbComp(c)}}else setTimeout(env,1300);wake()}
function place(){const b=POS[comp],T=top_/W-29/384,d=clamp(tabHome?smooth(0,1,scroll/(W*.46)):1,0,1);o.dock.t=d;o.x.t=b[0];o.y.t=b[1]+T;o.r.t=b[2];o.fade.t=tabHome?1-smooth(.12,.62,scroll/W):(paperT?.0:.3)}
function orbAt(){const d=o.dock.x,T=top_/W-29/384;return{x:mix(o.x.x,.51,d),y:mix(o.y.x,.1285+T,d),r:mix(o.r.x,.043,d)}}
const EV={gain:900,dep:650,inv:1400,goal:2000,near:900};
function event(k){if(!EV[k])return;ev={k,t:performance.now(),d:EV[k]};wake()}
function evNow(now){const u={conv:0,disp:0,ring:0,ringT:0,scale:1,wave:0,glow:0,shine:0};if(!ev)return u;const t=(now-ev.t)/ev.d;if(t>=1){ev=null;return u}const b=Math.sin(Math.PI*t);
 if(ev.k==='gain'){u.conv=t<.38?Math.sin(t/.38*Math.PI)*.62:0;u.scale=1+.08*(t<.3?0:Math.sin((t-.3)/.7*Math.PI));u.wave=t>.3?(1-t)*.9:0;u.glow=.6*b}
 else if(ev.k==='dep'){u.scale=1-.04*b;u.disp=.55*b*(1-t*.4)}
 else if(ev.k==='inv'){u.ring=smooth(0,.28,t)*(1-smooth(.68,1,t));u.ringT=t*7.5;u.glow=.25*b}
 else if(ev.k==='goal'){u.glow=.95*Math.sin(Math.PI*Math.min(1,t*1.05));u.wave=.8*b;u.scale=1+.03*b;u.shine=b}
 else if(ev.k==='near'){u.scale=1+.022*Math.sin(t*Math.PI*2)*(1-t);u.glow=.18*b}return u}
function moving(){return ev||o.form<1||Math.abs(cyT-cy)>.002||paper!==paperT||!o.x.rest(.0006)||!o.y.rest(.0006)||!o.r.rest(.0004)||!o.dock.rest(.002)||!o.fade.rest(.003)||!o.ts.rest(.004)||!o.dx.rest(.004)||!o.dy.rest(.004)||o.wave>.01||Date.now()<busyUntil}
function frame(now){raf=0;if(document.hidden||paused){last=0;return}raf=requestAnimationFrame(frame);const mv=moving(),step=1000/(mv?120:tabHome&&scroll<W*.5?q().f:Math.min(q().f,20));if(RM.matches&&!mv&&!dirty){cancelAnimationFrame(raf);raf=0;return}
 if(now-lastDraw<step-3)return;const dt=last?Math.min((now-last)/1000,.05):.016;
 // qualité adaptative : si le téléphone peine pendant une animation, on allège
 if(last&&now-last>(mv?30:step+24)&&now-last<1500){slow+=now-last>90?5:1;if(slow>40&&qDrop<3){qDrop++;slow=0;if(gl){points();resize()}}}else if(slow>0)slow-=.25;
 last=now;lastDraw=now;dirty=false;draw(dt,now)}
let dirty=true;function wake(){dirty=true;if(!raf&&!document.hidden&&!paused){last=0;raf=requestAnimationFrame(frame)}}
function draw(dt,now){tNow+=dt*(RM.matches?0:1);place();
 if(cy!==cyT){const s=dt/1.1;cy=Math.abs(cyT-cy)<=s*.02?cyT:cy+(cyT-cy)*(1-Math.exp(-dt*3.4));if(Math.abs(cyT-cy)<.002)cy=cyT}
 if(paper!==paperT){paper=clamp(paper+Math.sign(paperT-paper)*dt/.55,0,1);cbPaper(paperT)}
 for(const k of['x','y','r','dock','fade','ts','dx','dy'])o[k].step(dt);o.wave*=Math.exp(-dt*2.2);if(o.form<1)o.form=Math.min(1,o.form+dt/.62);
 for(const k of['sun','cloud','fog','rain','snow'])wx[k]+=(wxT[k]-wx[k])*(1-Math.exp(-dt*.9));
 paint(cy,paper*paper*(3-2*paper));if(!ready)return;
 const e=evNow(now),b=orbAt(),breath=RM.matches?1:1+.014*Math.sin(tNow*Math.PI*2/7.4)+.004*Math.sin(tNow*1.9);spin+=dt*.075;
 const w=[clamp(1-cy,0,1),cy<=1?cy:2-cy,clamp(cy-1,0,1)],pg=window.getComputedStyle?null:null,h=Math.min(cy,1),bgL=[0,1,2,3].map(i=>mix(mix(TOK.bg[0][i],TOK.bg[1][i],h),TOK.bg[2][i],paper)),bg=fromLab(bgL);
 const ink=clamp(paper*o.dock.x,0,1);
 gl.viewport(0,0,cv.width,cv.height);gl.disable(gl.BLEND);gl.clearColor(0,0,0,0);gl.clear(gl.COLOR_BUFFER_BIT);
 let p=P.land,u=p.u;gl.useProgram(p.p);gl.bindBuffer(gl.ARRAY_BUFFER,tex.quad);gl.enableVertexAttribArray(0);gl.disableVertexAttribArray(1);gl.vertexAttribPointer(0,2,gl.FLOAT,false,0,0);
 gl.uniform2f(u.uR,cv.width,cv.height);gl.uniform1f(u.uT,tNow);gl.uniform1f(u.uTop,top_/W-29/384);gl.uniform1f(u.uPar,clamp(scroll/(W*.6),0,1));gl.uniform1f(u.uPx,1/W);gl.uniform1f(u.uFade,clamp(o.fade.x,0,1));gl.uniform3f(u.uW,w[0],w[1],w[2]);gl.uniform3f(u.uPage,bg[0]/255,bg[1]/255,bg[2]/255);
 gl.uniform4f(u.uOrb,b.x,b.y,b.r*breath*e.scale,Math.min(1,o.form*1.2));gl.uniform1f(u.uGlow,(.74+e.glow)*mix(1,.45,o.dock.x));gl.uniform1f(u.uInkO,ink);gl.uniform1f(u.uShine,e.shine);gl.uniform4f(u.uWx,wx.cloud,wx.rain,wx.fog,wx.snow);gl.uniform1f(u.uSun,wx.sun);
 gl.uniform1i(u.tA,0);gl.uniform1i(u.tAm,1);gl.uniform1i(u.tB,2);gl.uniform1i(u.tBm,3);gl.uniform1i(u.tC,4);gl.uniform1i(u.tCm,5);gl.uniform1i(u.tN,6);gl.uniform1i(u.tR,7);
 gl.uniform2f(u.yA,S.minuit.y0,S.minuit.y1);gl.uniform2f(u.yB,S.horizon.y0,S.horizon.y1);gl.uniform2f(u.yC,S.aurore.y0,S.aurore.y1);gl.drawArrays(gl.TRIANGLES,0,3);
 gl.enable(gl.BLEND);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
 if(wx.snow>.02&&o.fade.x>.05){p=P.snow;u=p.u;gl.useProgram(p.p);gl.bindBuffer(gl.ARRAY_BUFFER,snowB);gl.vertexAttribPointer(0,4,gl.FLOAT,false,0,0);gl.uniform2f(u.uR,cv.width,cv.height);gl.uniform1f(u.uT,tNow);gl.uniform1f(u.uD,dpr);gl.uniform1f(u.uTop,top_/W-29/384);gl.uniform1f(u.uAmt,wx.snow*o.fade.x);gl.drawArrays(gl.POINTS,0,90)}
 p=P.orb;u=p.u;gl.useProgram(p.p);gl.bindBuffer(gl.ARRAY_BUFFER,buf);gl.enableVertexAttribArray(1);gl.vertexAttribPointer(0,4,gl.FLOAT,false,28,0);gl.vertexAttribPointer(1,3,gl.FLOAT,false,28,16);
 gl.uniform2f(u.uR,cv.width,cv.height);gl.uniform4f(u.uOrb,b.x,b.y,b.r,1);gl.uniform1f(u.uT,tNow);gl.uniform1f(u.uD,dpr);gl.uniform1f(u.uForm,o.form);gl.uniform1f(u.uInkO,ink);gl.uniform1f(u.uBr,breath*e.scale);gl.uniform1f(u.uConv,e.conv);gl.uniform1f(u.uDisp,e.disp);gl.uniform1f(u.uWave,o.wave+e.wave);gl.uniform1f(u.uRing,e.ring);gl.uniform1f(u.uRingT,e.ringT);gl.uniform1f(u.uSpin,spin);gl.uniform1f(u.uDens,density);
 gl.uniform3f(u.uTouch,o.tx,o.ty,o.ts.x);gl.uniform2f(u.uDrag,o.dx.x,o.dy.x);gl.uniform2f(u.uDot,.4687,.736);
 const cnt=Math.round(N*mix(1,.2,smooth(.55,1,o.dock.x)));gl.drawArrays(gl.POINTS,0,cnt)}
document.addEventListener('visibilitychange',()=>{if(!document.hidden){env();weather();wake()}});
cv.addEventListener('webglcontextlost',e=>{e.preventDefault();ready=0;root.classList.add('nogl')});cv.addEventListener('webglcontextrestored',()=>{init().catch(()=>{})});
addEventListener('resize',resize);setInterval(()=>{if(!document.hidden)env()},6e4);setInterval(()=>{if(!document.hidden)weather()},15*6e4);
window.NOX={set,save(){save()},start(opt){http=opt.http||http;cbComp=opt.comp||cbComp;cbPaper=opt.paper||cbPaper;env(true);cbComp(comp);cbPaper(paperT);o.x.x=POS[comp][0];o.y.x=POS[comp][1]+top_/W-29/384;o.r.x=POS[comp][2];o.fade.x=1;paint(cy,paper);init().catch(e=>{console.warn('NOX GL',e);glS(0);root.classList.add('nogl')});weather()},
 theme(t){set.theme=t;save();env(true)},quality(v){set.q=v;qDrop=0;save();if(gl&&ready){points();resize()}else{glS(0);init().catch(()=>{glS(0)})}},city(c){set.city=c;save();env(true);weather(true)},wx(v){set.wx=v;save();weather(true);wake()},cities,
 scroll(y){scroll=y;hold=Date.now();wake()},home(h){tabHome=h;wake()},inset(t){top_=t;resize()},pause(p){paused=p;if(!p)wake()},touch(x,y,on){o.tx=x;o.ty=y;o.ts.t=on?1:0;hold=Date.now();wake()},drag(vx,vy){o.dx.t=0;o.dy.t=0;o.dx.x=clamp(o.dx.x+vx,-1,1);o.dy.x=clamp(o.dy.x+vy,-1,1);o.wave=Math.min(1,o.wave+Math.hypot(vx,vy)*.5);wake()},nudge(a){o.wave=Math.min(.6,o.wave+a);wake()},
 event,orb:orbAt,density(d){density=d},hold(){hold=Date.now()},resize,get comp(){return comp},get paper(){return paperT},get cy(){return cy},get docked(){return o.dock.x>.5},get wx_(){return wxInfo?Object.assign({l:WXL[wxFrom(wxInfo.code,wxInfo.cc).k]},wxInfo):null},sun(){return sunTimes(Date.now(),set.city.lat,set.city.lon)},alt:()=>sunAlt(Date.now(),set.city.lat,set.city.lon),
 _dbg:{wx:w=>{Object.assign(wx,w);Object.assign(wxT,w);wake()},cycle:c=>{set.theme='x';cyT=cy=c;first=false;targetCycle=()=>c;paper=paperT=c>1.5?1:0;const k=compFor(c);if(k!==comp){comp=k;cbComp(k)}cbPaper(paperT);wake()},o,settle(){for(const k of['x','y','r','dock','fade']){place();o[k].x=o[k].t;o[k].v=0}o.form=1;wake()},stats:()=>({qDrop,N,dpr,ready})}};
})();
