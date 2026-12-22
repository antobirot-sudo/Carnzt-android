'use strict';
{
const SPRING=CSS.supports('transition-timing-function','linear(0,1)')?'linear(0,0.012,0.047 2.6%,0.183 5.4%,0.393 8.8%,0.616 12.4%,0.79 15.9%,0.913 19.4%,0.99 22.9%,1.033 26.5%,1.051 30.3%,1.052 34.5%,1.041 39.4%,1.022 46.2%,1.006 55%,0.998 66.6%,1)':'cubic-bezier(.25,1.15,.4,1)';
const OUT='cubic-bezier(.32,.72,0,1)';
document.documentElement.style.setProperty('--spring',SPRING);
const $=s=>document.querySelector(s),app=$('#app'),V=$('#view'),N=window.Native,NI=!!(N&&N.openIsland);
const MO=['Janvier','Février','Mars','Avril','Mai','Juin','Juillet','Août','Septembre','Octobre','Novembre','Décembre'],MS=['Jan','Fév','Mar','Avr','Mai','Juin','Juil','Août','Sep','Oct','Nov','Déc'],MD=['janv.','févr.','mars','avr.','mai','juin','juil.','août','sept.','oct.','nov.','déc.'];
const JOURS=['dimanche','lundi','mardi','mercredi','jeudi','vendredi','samedi'];
const NOW=new Date(),YEAR=NOW.getFullYear(),CUR=NOW.getMonth(),NM=CUR+1;
const TY={g:'Gain',d:'Dépense',i:'Invest.'},TYS={g:'Gain',d:'Dépense',i:'Investissement'},TYC={g:'var(--green)',d:'var(--pink)',i:'var(--blue)'};
const CAT={d:[['checkroom','Vêtements','#9CC9EE'],['devices','High-tech','#6FA6D8'],['bed','Chambre','#4F86BE'],['sports_soccer','Loisirs & sport','#84A0BC'],['restaurant','Nourriture & sorties','#5C93CC'],['school','Scolaire & divers','#6C8CAF'],['autorenew','Abonnements','#A9BFD4']],
g:[['language','Webario','#8FC7F2'],['nfc','Cartes NFC','#6AA3D6'],['sell','Vinted','#A9C3DB'],['redeem','Étrennes','#7D9CBD'],['child_care','Baby-sitting','#5A8FC6'],['more_horiz','Autre','#8FA7BF']],
i:[['auto_awesome','Outils IA','#8FC7F2'],['web','Sites','#6AA3D6'],['campaign','Publicité','#5A8FC6'],['inventory_2','Produit','#A9C3DB'],['recycling','Achat-revente','#7D9CBD'],['more_horiz','Autre','#8FA7BF']]};
const SHEET_URL='https://docs.google.com/spreadsheets/d/1WhPt6vHPgyQhQskpvwj0fp7YmK-6uUkIOGWZUFSjOg0/edit';
const SNAP=[['01/24','Pro','Gain',100,'1re partie vente'],['01/01','Perso','Dépense',11,'Livre école'],['01/26','Pro','Investissement',101.49,'Agents IA Hostinger'],['01/27','Pro','Gain',30,'Abonnement janvier Glaska + Pollo'],['01/28','Pro','Investissement',10.07,'Clé API OpenAI'],['01/31','Pro','Gain',150,'2e partie vente'],['02/02','Perso','Gain',10,'Étrennes'],['02/08','Perso','Dépense',7.4,'Kebab'],['02/12','Perso','Dépense',18,'Ballon de foot'],['02/16','Pro','Gain',110,'Fin resto mexicain'],['02/20','Pro','Gain',300,'Boulangerie'],['02/23','Perso','Gain',2,'Trouvé par terre'],['02/24','Pro','Gain',30,'Abonnement février Glaska + Pollo'],['03/01','Perso','Gain',10,'Étrennes'],['03/04','Perso','Dépense',2.99,'Cire'],['03/25','Pro','Investissement',17.38,'aura.build site'],['03/26','Pro','Gain',15,'Abonnement mars Pollo'],['03/27','Pro','Gain',15,'Abonnement mars Glaska'],['04/04','Perso','Gain',10,'Étrennes'],['04/16','Perso','Dépense',4.91,'McDo'],['04/21','Perso','Dépense',19.99,'Pantalon'],['04/24','Pro','Investissement',17.16,'aura.build site'],['04/27','Perso','Gain',29.35,'Vente Vinted'],['05/04','Pro','Gain',15,'Abonnement Pollo'],['05/09','Pro','Investissement',28.44,'Abonnement Notion'],['06/02','Pro','Investissement',21.5,'aura.build site'],['06/02','Perso','Gain',10,'Étrennes'],['06/06','Pro','Gain',45,'Abonnement Pollo + spa'],['07/12','Perso','Gain',10,'Étrennes'],['07/13','Pro','Investissement',21.78,'Abonnement Claude'],['07/14','Perso','Dépense',6,'Bar'],['07/16','Pro','Gain',60,'Abonnement spa + Pollo'],['07/23','Perso','Dépense',25.99,'Polo'],['08/05','Perso','Dépense',4.5,'Gaufre'],['08/07','Perso','Gain',10,'Étrennes'],['08/16','Perso','Investissement',12,'Brocante'],['08/21','Perso','Gain',72,'Baby-sitting'],['08/22','Perso','Dépense',5.99,'Abonnement LaLiga'],['09/01','Perso','Gain',10,'Étrennes'],['09/02','Perso','Dépense utile',81.31,'Ma chambre'],['09/02','Pro','Investissement',21.66,'Cartes NFC'],['09/04','Pro','Gain',30,'Abonnement Glaska'],['09/09','Pro','Investissement',64.92,'Cartes NFC'],['09/10','Pro','Gain',30,'Abonnement Pollo'],['09/13','Pro','Investissement',21.78,'Abonnement Claude'],['09/18','Pro','Gain',93,'Cartes NFC'],['09/19','Pro','Gain',19,'Cartes NFC'],['09/22','Pro','Gain',26,'Cartes NFC'],['09/22','Perso','Dépense',5.99,'Disney+'],['09/25','Pro','Gain',20,'Carte NFC · café-restaurant'],['09/26','Pro','Gain',20,'Cartes NFC · charcuterie'],['09/26','Pro','Gain',10,'Cartes NFC · charcuterie'],['09/26','Perso','Dépense utile',84.99,'AirPods'],['09/28','Pro','Investissement',22.99,'Higgsfield AI'],['10/01','Perso','Gain',10,'Étrennes'],['10/13','Pro','Investissement',21.78,'Abonnement Claude'],['10/26','Perso','Dépense utile',124.11,'Vêtements'],['11/08','Perso','Dépense',15,'Escalade avec amis'],['11/13','Pro','Investissement',21.78,'Abonnement Claude'],['11/27','Pro','Investissement',10,'Google Ads']];
const LS={get(k,d){try{const v=localStorage.getItem(k);return v==null?d:JSON.parse(v)}catch(e){return d}},set(k,v){try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}}};
const norm=s=>String(s||'').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g,'');
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const f=n=>PRIV?HID+' €':n.toLocaleString('fr-FR',{minimumFractionDigits:2,maximumFractionDigits:2})+' €',f0=n=>PRIV?HID+' €':Math.round(n).toLocaleString('fr-FR')+' €',sg=(n,z)=>(PRIV?'':n<0?'−':'+')+(z?f0:f)(Math.abs(n));
const fb=n=>{const s=f(n),i=s.lastIndexOf(',');return i<0?s:s.slice(0,i)+'<small>'+s.slice(i)+'</small>'};
const buzz=n=>{try{if(N&&N.buzz)N.buzz(n);else if(navigator.vibrate)navigator.vibrate(n)}catch(e){}};
const ms=(n,s,c)=>'<span class="ms'+(c?' '+c:'')+'"'+(s?' style="'+s+'"':'')+'>'+n+'</span>';
const uid=()=>'u'+Date.now().toString(36)+Math.random().toString(36).slice(2,7);
function infer(t,note,pro){const n=norm(note),has=(...w)=>w.some(x=>n.includes(x));
 if(t==='d'){if(has('vetement','pantalon','polo','pull','jean','chaussure','tshirt','t-shirt','veste'))return 0;if(has('airpod','ecouteur','telephone','iphone','high','tech','ordi','casque','chargeur'))return 1;if(has('chambre','deco','meuble'))return 2;if(has('foot','escalade','sport','ballon','salle','gym','loisir','cine'))return 3;if(has('kebab','mcdo','bar','gaufre','resto','burger','pizza','cafe','sortie','manger','courses'))return 4;if(has('abonnement','disney','netflix','spotify','laliga','laligua','prime'))return 6;return 5}
 if(t==='g'){if(has('etrenne'))return 3;if(has('vinted'))return 2;if(has('nfc'))return 1;if(has('baby'))return 4;return pro?0:5}
 if(has('claude','openai','open ai','chatgpt','higgs','api','agent ia',' ia'))return 0;if(has('hostinger','aura','site','domaine','hebergement'))return 1;if(has('ads','pub','meta','tiktok'))return 2;if(has('nfc','notion','produit','carte'))return 3;if(has('brocante','vinted','revente'))return 4;return 5}
const typeOf=s=>{const t=norm(s);return t.startsWith('gain')?'g':t.startsWith('inv')?'i':t.startsWith('dep')?'d':null};
const amt=s=>Math.abs(parseFloat(String(s).replace(/\s/g,'').replace(/[^0-9,.\-]/g,'').replace(',','.')));
/* données : ROWS = lignes du tableau (objets), PEND = opérations à envoyer */
const fromArr=(r,i,src)=>({date:String(r[0]||'').trim(),pp:String(r[1]||''),type:String(r[2]||''),montant:r[3],note:String(r[4]||''),cat:String(r[5]||''),idx:src==='srv'&&r[6]?Number(r[6]):null,uid:src==='srv'&&r[6]?'r'+r[6]:src+i});
let ROWS=LS.get('sa-rows2',null),PEND=LS.get('sa-ops',null),SYNC=LS.get('sa-sync',{url:'',key:'',at:0,v:1}),G=LS.get('sa-goals',{dep:30,inv:30,remb:3500});
if(!G.from){G.from={m:10,d:28};LS.set('sa-goals',G)}
if(!ROWS){const old=LS.get('sa-rows',null);ROWS=(old||SNAP).map((r,i)=>fromArr(r,i,old?'o':'s'));const op=LS.get('sa-pend',[]);PEND=[];op.forEach((p,i)=>{const u='p'+i;ROWS.push({date:p.date,pp:p.pp,type:p.type,montant:p.montant,note:p.note,cat:p.cat,idx:null,uid:u});PEND.push({action:'add',uid:u,row:p})});LS.set('sa-rows2',ROWS);LS.set('sa-ops',PEND)}
if(!PEND)PEND=[];
if(!SYNC.key){SYNC.key=Array.from({length:22},()=>'abcdefghijkmnpqrstuvwxyz23456789'[Math.floor(Math.random()*32)]).join('');LS.set('sa-sync',SYNC)}
const saveRows=()=>{LS.set('sa-rows2',ROWS);LS.set('sa-ops',PEND)};
let TX=[],TXA=[];
function build(){const out=[];ROWS.forEach((r,k)=>{const dp=r.date.split(/[\/\-.]/);const m=parseInt(dp[0],10)-1,d=parseInt(dp[1],10),t=typeOf(r.type),v=amt(r.montant);
 if(!t||!(v>0)||!(m>=0&&m<12)||!(d>=1&&d<=31))return;const pro=/pro/i.test(r.pp)?1:0,note=r.note.trim()||CAT[t][0][1];let c=CAT[t].findIndex(x=>norm(x[1])===norm(r.cat));if(c<0)c=infer(t,note,pro);
 out.push({m,d,pro,t,v:Math.round(v*100)/100,n:note.charAt(0).toUpperCase()+note.slice(1),c,k,ref:r,start:t==='g'&&/solde de d[ée]part/i.test(note)})});TXA=out.sort((a,b)=>a.m-b.m||a.d-b.d||a.k-b.k);rescope()}
/* périmètre global : tout, perso ou pro. Les données complètes restent dans TXA. */
function rescope(){const s=NOX.set.scope;TX=s==='pro'?TXA.filter(x=>x.pro):s==='perso'?TXA.filter(x=>!x.pro):TXA}
build();
let tab='home',selM=CUR,ft='all',fc=null,q='',pm='d',syncState=SYNC.url?'idle':'off';
const sum=(L,t)=>L.reduce((a,x)=>a+(t&&x.t!==t?0:x.v),0);
const stats=()=>statsOf(TX),statsA=()=>statsOf(TXA);
function statsOf(TX){const TG=TX.filter(x=>!x.start),st=sum(TX.filter(x=>x.start)),g=sum(TG,'g'),d=sum(TG,'d'),i=sum(TG,'i');const mon=Array.from({length:NM},(_,m)=>{const L=TG.filter(x=>x.m===m);return{g:sum(L,'g'),d:sum(L,'d'),i:sum(L,'i')}});mon.forEach(x=>x.r=x.g-x.d-x.i);
 let run=0;const ser=TX.map(x=>run+=x.t==='g'?x.v:-x.v);return{g,d,i,st,solde:st+g-d-i,mon,ser}}
/* toast avec annulation */
function toast(t,undo){const el=$('#toast');el.innerHTML='<span>'+esc(t)+'</span>'+(undo?'<button id="undo">Annuler</button>':'');el.classList.add('on');clearTimeout(toast.h);toast.h=setTimeout(()=>el.classList.remove('on'),undo?6500:2400);if(undo)$('#undo').onclick=()=>{el.classList.remove('on');undo()}}
/* réseau */
const CB={};let cbid=0;
window.__cb=(id,ok,text)=>{const c=CB[id];if(!c)return;delete CB[id];ok?c[0](text):c[1](new Error(text))};
function http(method,url,body){return new Promise((res,rej)=>{if(N&&N.request){const id='c'+(++cbid);CB[id]=[res,rej];N.request(id,method,url,body||'')}else fetch(url,method==='POST'?{method:'POST',body,headers:{'Content-Type':'text/plain;charset=utf-8'}}:{}).then(r=>r.text()).then(res,rej)})}
function setSync(s){syncState=s;document.querySelectorAll('.sbtn').forEach(el=>{el.className='circ sbtn '+(s==='ok'?'synced':s==='err'?'err':s==='busy'?'spin':'');el.innerHTML=ms(s==='ok'?'cloud_done':s==='err'||s==='off'?'cloud_off':'sync')})}
let fl=null;
function flush(){if(fl)return fl;fl=(async()=>{while(PEND.length){const p=PEND[0];const txt=await http('POST',SYNC.url,JSON.stringify(Object.assign({key:SYNC.key},p)));let j;try{j=JSON.parse(txt)}catch(e){throw new Error('réponse illisible')}
 if(j.ok){if(p.action==='add'&&j.idx){const r=ROWS.find(x=>x.uid===p.uid);if(r){r.idx=j.idx}}PEND.shift();saveRows();continue}
 if(/ligne/.test(j.error||'')){PEND.shift();saveRows();toast('Une modification n’a pas pu être appliquée : la ligne a changé dans le tableau.');continue}
 throw new Error(j.error||'refusé')}})().finally(()=>{fl=null});return fl}
async function pull(quiet){if(!SYNC.url){setSync('off');return false}setSync('busy');
 try{await flush();const txt=await http('GET',SYNC.url+(SYNC.url.includes('?')?'&':'?')+'key='+encodeURIComponent(SYNC.key)+'&t='+Date.now());const j=JSON.parse(txt);if(!j.rows)throw new Error(j.error||'réponse vide');
  ROWS=j.rows.map((r,i)=>fromArr(r,i,j.v>=2?'srv':'o'));SYNC.v=j.v||1;SYNC.at=Date.now();LS.set('sa-sync',SYNC);saveRows();build();setSync('ok');render(false);if(!quiet)toast(TXA.length+' lignes synchronisées');fixSolde();return true}
 catch(e){setSync('err');if(!quiet)toast('Synchro impossible : '+String(e.message||e).slice(0,60));return false}}
const canEdit=()=>!SYNC.url||SYNC.v>=2;
/* l'ajustement ne doit pas compter dans le mois en cours : on le range au 1er janvier (vérifié à chaque synchro jusqu'à ce que ce soit fait) */
function fixAdj(){if(!canEdit())return;const r=ROWS.find(x=>/ajustement/i.test(x.note)&&/courbe/i.test(x.note)&&String(x.date).trim()!=='01/01');if(!r)return;
 if(PEND.some(p=>(p.idx&&p.idx===r.idx)||p.uid===r.uid))return;editRow(r,{date:'01/01'})}
/* Correction ponctuelle (3 déc.) : le tableau de saisie ne contenait pas le solde de départ (109 € au 1er janvier, repris de la courbe « Suivi Graphique »),
   ni l'abonnement Claude du 10/08 ; plus 7,55 € d'écarts entre saisie et courbe. On ajoute ces lignes une seule fois, elles partent aussi dans le tableau. */
function fixSolde(){fixAdj();if(LS.get('sa-fix1',false)||!canEdit())return;LS.set('sa-fix1',true);
 if(ROWS.some(r=>/solde de d[ée]part/i.test(r.note))||Math.abs(statsA().solde-468.45)>0.01)return;
 [{date:'01/01',pp:'Perso',type:'Gain',montant:109,note:'Solde de départ',cat:''},
  {date:'08/10',pp:'Pro',type:'Investissement',montant:21.78,note:'abonnement claude',cat:''},
  {date:'01/01',pp:'Perso',type:'Gain',montant:7.55,note:'Ajustement écarts courbe',cat:''}].forEach(o=>addRow(o));
 toast('Solde corrigé : '+f(statsA().solde))}
function commit(q){saveRows();build();if(!q)render(false);if(SYNC.url)flush().then(()=>setSync('ok'),()=>setSync('err'))}
const pad=n=>String(n).padStart(2,'0');
function rowOut(r){return{date:r.date,pp:r.pp,type:r.type,montant:Number(amt(r.montant)),note:r.note,cat:r.cat}}
function addRow(o,quiet){const r=Object.assign({idx:null,uid:uid()},o);ROWS.push(r);if(SYNC.url)PEND.push({action:'add',uid:r.uid,row:rowOut(r)});commit(quiet);return r}
function editRow(r,o){const before=rowOut(r);Object.assign(r,o);if(SYNC.url){if(r.idx){const ex=PEND.find(p=>p.action==='update'&&p.idx===r.idx);if(ex)ex.row=rowOut(r);else PEND.push({action:'update',idx:r.idx,expect:{date:before.date,montant:before.montant},row:rowOut(r)})}else{const a=PEND.find(p=>p.action==='add'&&p.uid===r.uid);if(a)a.row=rowOut(r)}}commit()}
function delRow(r){if(!canEdit()){toast('Mets à jour le script (Synchronisation) pour supprimer depuis l’appli.');render(false);return}const pos=ROWS.indexOf(r);if(pos<0)return;const snapP=PEND.slice();ROWS.splice(pos,1);
 if(SYNC.url){if(r.idx){const up=PEND.find(p=>p.action==='update'&&p.idx===r.idx);const expect=up?up.expect:{date:r.date,montant:Number(amt(r.montant))};PEND=PEND.filter(p=>!(p.action==='update'&&p.idx===r.idx));PEND.push({action:'delete',idx:r.idx,expect})}else PEND=PEND.filter(p=>!(p.action==='add'&&p.uid===r.uid))}
 saveRows();build();render(false);buzz(12);
 const t=setTimeout(()=>{if(SYNC.url)flush().then(()=>setSync('ok'),()=>setSync('err'))},4700);
 toast('Mouvement supprimé',()=>{clearTimeout(t);ROWS.splice(pos,0,r);PEND=snapP;saveRows();build();render(false)})}
/* aperçus calculés */
function insights(S){const out=[];const key=n=>norm(n).replace(/janvier|fevrier|mars|avril|mai|juin|juillet|aout|septembre|octobre|novembre|decembre/g,'').replace(/[0-9]/g,'').replace(/\s+/g,' ').trim();
 const grp={};TX.forEach(x=>{const k=x.t+'|'+key(x.n);(grp[k]=grp[k]||[]).push(x)});
 Object.values(grp).forEach(L=>{const months=new Set(L.map(x=>x.m));if(months.size<3||L[0].t==='g'&&!/abonnement/.test(norm(L[0].n)))return;const v=L.map(x=>x.v).sort((a,b)=>a-b)[Math.floor(L.length/2)];out.push({ic:L[0].t==='g'?'autorenew':'repeat',bg:L[0].t==='g'?'var(--green)':'var(--orange)',t:(L[L.length-1].n.replace(/abonnement\s*/i,'')||L[0].n).replace(/^./,c=>c.toUpperCase()),s:L[0].t==='g'?'Revenu récurrent':'Abonnement repéré',v:f(v)+'/mois',q:key(L[0].n).replace('abonnement','').trim().split(' ')[0],w:v*(L[0].t==='g'?.5:1)})});
 out.sort((a,b)=>b.w-a.w);const rec=out.slice(0,3);
 const last3=[CUR-2,CUR-1,CUR].filter(m=>m>=0);let neg=0;for(let m=CUR;m>=0&&S.mon[m].r<0;m--)neg++;
 if(neg>=2)rec.unshift({ic:'trending_down',bg:'var(--red)',t:neg+'e mois négatif d’affilée',s:MO[CUR],v:sg(S.mon[CUR].r,1),go:'mois'});
 else if(S.mon[CUR].r>0)rec.unshift({ic:'trending_up',bg:'var(--green)',t:'Mois positif',s:MO[CUR],v:sg(S.mon[CUR].r,1),go:'mois'});
 rec.push({ic:'savings',bg:'var(--cyan)',t:'Taux d’épargne',s:'Part de tes gains gardée',v:(S.g?Math.round(S.solde/S.g*100):0)+' %',go:'postes'});
 const big=TX.filter(x=>x.t==='d').slice().sort((a,b)=>b.v-a.v)[0];if(big)rec.push({ic:'local_mall',bg:'var(--pink)',t:big.n,s:'Plus grosse dépense de l’année',v:f0(big.v),q:norm(big.n).split(' ')[0]});
 return rec}
const doy=(m,d)=>Math.round((Date.UTC(YEAR,m,d)-Date.UTC(YEAR,0,1))/864e5),TODAY=doy(CUR,NOW.getDate());
const dlab=x=>{const t=new Date(Date.UTC(YEAR,0,1+x));return t.getUTCDate()+' '+MD[t.getUTCMonth()]};
function series(from){let run=0;const P=[];TX.forEach(x=>{const dx=doy(x.m,x.d),dv=x.t==='g'?x.v:-x.v;if(dx<from){run+=dv;return}if(!P.length)P.push({x:from,v:run});run+=dv;P.push({x:dx,v:run,t:x})});if(!P.length)P.push({x:from,v:run});P.push({x:Math.max(TODAY,P[P.length-1].x),v:run,today:1});return P}
function cgeo(P,zero){const x0=P[0].x,span=Math.max(P[P.length-1].x-x0,1),vs=P.map(p=>p.v);const hi=Math.max(...vs),lo=zero?Math.min(0,...vs):Math.min(...vs);
 const X=x=>(x-x0)/span*100,Y=v=>(1-(v-lo)/(hi-lo||1))*90+5;const d=P.map((p,i)=>(i?'L':'M')+X(p.x).toFixed(2)+' '+Y(p.v).toFixed(2)).join(' ');
 const at=fr=>{const tx=x0+fr*span;let j=0;for(let i=0;i<P.length;i++){if(P[i].x<=tx+1e-6)j=i;else break}return j};return{P,X,Y,d,x0,span,hi,lo,at}}
const plab=p=>p.today?'Aujourd’hui':p.t?p.t.d+' '+MD[p.t.m]+' · '+p.t.n:dlab(p.x);
const rembGain=()=>TXA.filter(x=>x.t==='g'&&!x.start&&(x.m>G.from.m||(x.m===G.from.m&&x.d>=G.from.d))).reduce((a,x)=>a+x.v,0);
function ago(){if(!SYNC.url)return 'Copie locale, pas encore reliée à ton tableau.';if(!SYNC.at)return 'Pas encore synchronisé.';const m=Math.round((Date.now()-SYNC.at)/60000);return 'Synchronisé '+(m<1?'à l’instant':m<60?'il y a '+m+' min':'il y a '+Math.round(m/60)+' h')+(PEND.length?' · '+PEND.length+' en attente':'')+'.'}
function head(t,eb,btn){return '<div class="lt"><div style="flex:1"><div class="eb">'+eb+'</div><h1>'+t+'</h1></div>'+(btn||'')+'</div>'}
const sbtn='<button class="circ sbtn" data-act="sync" aria-label="Synchronisation"></button>';
function row(x,sw){const c=CAT[x.t][x.c];const cell='<div class="cell" data-k="'+x.k+'"><div class="ico" style="'+icoS(c[2])+'">'+ms(c[0])+'</div><div style="flex:1;min-width:0"><div class="ttl">'+esc(x.n)+'</div><div class="sub">'+c[1]+' · '+x.d+' '+MD[x.m]+(x.pro?' · Pro':'')+'</div></div><div class="val'+(x.t==='g'?' g':'')+'">'+(x.t==='g'?'+':'−')+f(x.v)+'</div></div>';
 return sw?'<div class="sw" data-k="'+x.k+'"><button class="del" data-del="'+x.k+'">'+ms('delete')+'Supprimer</button>'+cell+'</div>':cell}
const recent=()=>TX.slice().reverse();
/* données des widgets Android : toujours le vrai total, jamais le périmètre filtré */
let lastW='';function pushWidget(){if(!N)return;const p=PRIV;PRIV=false;const S=statsA(),R=goals(),cm=S.mon[CUR];const w=JSON.stringify({solde:f(S.solde),priv:p,mois:MO[CUR],res:sg(cm.r,1),wg:NOX.set.wg||'i',goals:R.map(r=>({id:r.id,n:r.n,cur:f0(r.cur),max:f0(r.max),p:r.p,cap:!!r.cap}))});if(w!==lastW&&N.widget){lastW=w;N.widget(w)}PRIV=p;if(N.islandState)N.islandState(JSON.stringify({solde:f0(S.solde),prog:R[0].p}))}
/* ═════ NOX · interface ═════ */
const NX=NOX.set,sv=()=>NOX.save(),EU='€';
let PRIV=!!NX.priv;
const HID='••••';
/* ——— mouvement ——— */
const RMO=matchMedia('(prefers-reduced-motion:reduce)').matches;
const EASE='cubic-bezier(.22,1,.36,1)',LIQ='cubic-bezier(.32,.72,0,1)';
const ss=t=>{t=Math.max(0,Math.min(1,t));return t*t*(3-2*t)};
/* sélecteur élastique : le bord avant part d'abord, le bord arrière suit (230 / 65 / 225 ms), et repart toujours de la forme visible */
function segGo(sg,i,now){const th=sg.querySelector('i'),n=sg.querySelectorAll('button').length;let s=sg._s;const TL=i/n*100,TR=(i+1)/n*100;
 const put=()=>{th.style.clipPath='inset(0 '+(100-s.r)+'% 0 '+s.l+'% round 999px)'};
 if(!s||now||RMO){s=sg._s={l:TL,r:TR,id:0};put()}else if(Math.abs(s.l-TL)>.1||Math.abs(s.r-TR)>.1){const l0=s.l,r0=s.r,right=TL+TR>=l0+r0,t0=performance.now(),id=++s.id;
  (function st(){if(id!==s.id)return;const t=performance.now()-t0,a=ss(t/230),b=ss((t-65)/225);s.l=l0+(TL-l0)*(right?b:a);s.r=r0+(TR-r0)*(right?a:b);put();if(t<290)requestAnimationFrame(st)})()}
 sg.querySelectorAll('button').forEach((b,j)=>b.classList.toggle('on',j===i))}
function segHTML(id,opts,val){return '<div class="seg" data-seg="'+id+'" data-i="'+opts.findIndex(o=>o[0]===val)+'" style="grid-template-columns:repeat('+opts.length+',1fr)"><i></i>'+opts.map(o=>'<button data-v="'+o[0]+'">'+o[1]+'</button>').join('')+'</div>'}
const segInit=r=>r.querySelectorAll('.seg').forEach(s=>{if(!s._s)segGo(s,+s.dataset.i,true)});
new MutationObserver(m=>{for(const x of m)for(const n of x.addedNodes)if(n.nodeType===1){if(n.classList.contains('seg'))segGo(n,+n.dataset.i,true);else segInit(n)}}).observe(app,{childList:true,subtree:true});
/* compteur à chiffres : seuls les chiffres différents bougent ; vers le haut pour une hausse, vers le bas pour une baisse */
function odo(el,val,o){if(!el)return;o=o||{};const fmt=o.f||f,txt=PRIV&&!o.raw?HID+' '+EU:fmt(val),old=el._v,up=o.dir!=null?o.dir:(old==null||val>=old?1:-1);el._v=val;if(el._t===txt)return;const prev=el._t;el._t=txt;el.setAttribute('aria-label',txt);
 const cut=o.small===false?-1:txt.indexOf(','),P=s=>{const m=s.indexOf(','),b=m<0?s.search(/[^\d\s]*$/):m;return[...s].map((c,i)=>[c,i-(b<0?s.length:b)])};
 const was={};if(prev)P(prev).forEach(([c,k])=>was[k]=c);const dur=RMO||o.now?0:o.dur||420;
 let h='',i=0;for(const[c,k]of P(txt)){const sm=cut>=0&&i>=cut;if(i===cut)h+='<span class="sm">';const isD=/\d/.test(c),ch=dur&&prev&&isD&&/\d/.test(was[k]||'')&&was[k]!==c;
  h+=isD?'<span class="od'+(dur&&prev&&!ch&&was[k]===undefined?' nw':'')+'"'+(ch?' data-o="'+was[k]+'"':'')+'>'+c+'</span>':/\s/.test(c)?'<span class="gp0"> </span>':c;i++}
 el.innerHTML='<span aria-hidden="true">'+h+(cut>=0?'</span>':'')+'</span>';
 el.querySelectorAll('.od[data-o]').forEach((d,j)=>{const n=d.textContent,w=d.dataset.o;d.innerHTML='<b>'+n+'</b><b class="ou">'+w+'</b>';const[a,b]=d.children,op={duration:dur+j*18,easing:EASE,fill:'both'};
  a.animate([{transform:'translate3d(0,'+up*100+'%,0)',opacity:.2},{transform:'none',opacity:1}],op);b.animate([{transform:'none',opacity:1},{transform:'translate3d(0,'+-up*100+'%,0)',opacity:0}],op).finished.then(()=>{if(d.isConnected)d.textContent=n},()=>{})})}
/* transitions partagées : on mesure, on change, on anime depuis l'ancienne place */
function flip(els,change,dur){const A=els().map(e=>[e.dataset.f||e.id||e.dataset.k,e.getBoundingClientRect()]);const M=new Map(A);change();if(RMO)return;els().forEach(e=>{const a=M.get(e.dataset.f||e.id||e.dataset.k),b=e.getBoundingClientRect();if(!a){e.animate([{opacity:0,transform:'translate3d(0,8px,0)'},{opacity:1,transform:'none'}],{duration:260,easing:EASE});return}
  const dx=a.left-b.left,dy=a.top-b.top;if(Math.abs(dx)<1&&Math.abs(dy)<1)return;e.animate([{transform:'translate3d('+dx+'px,'+dy+'px,0)'},{transform:'none'}],{duration:dur||380,easing:LIQ})})}

/* ——— graphique du solde ——— */
let PAL={};const pal=()=>{const c=getComputedStyle(document.documentElement);PAL={};['acc','ink','ink2','ink3','sep','bg','r1','r2','card2'].forEach(k=>PAL[k]=c.getPropertyValue('--'+k).trim());PAL.a=k=>PAL[k].replace(/[\d.]+\)$/,'')};
const alpha=(c,a)=>c.replace(/,\s*[\d.]+\)$/,','+a+')');
const NS=180,charts=new Set;
class Chart{constructor(cv,o){this.c=cv;this.o=o||{};this.x=cv.getContext('2d');this.k=1;charts.add(this);cv.style.touchAction='pan-y';this.wire()}
 size(){const w=this.c.clientWidth,h=this.c.clientHeight,d=Math.min(devicePixelRatio||1,2.6);if(!w)return false;if(this.c.width!==Math.round(w*d)||this.c.height!==Math.round(h*d)){this.c.width=Math.round(w*d);this.c.height=Math.round(h*d)}this.W=w;this.H=h;this.d=d;return true}
 // rééchantillonnage commun : la courbe visible glisse vers la nouvelle ; les valeurs lues restent toujours celles des données
 samp(M){const a=new Float32Array(NS),P=M.P;let j=0;for(let i=0;i<NS;i++){const x=M.x0+i/(NS-1)*M.span;while(j<P.length-2&&P[j+1].x<x)j++;const p=P[j],q=P[Math.min(j+1,P.length-1)];a[i]=M.Y(q.x>p.x?p.v+(q.v-p.v)*Math.max(0,Math.min(1,(x-p.x)/(q.x-p.x))):q.v)}return a}
 set(M,cmp,anim){const nw=this.samp(M),nc=cmp?this.samp(cmp):null;const same=this.M&&this.M.d===M.d&&!!cmp===!!this.cmp;this.from=this.cur||null;this.fromC=this.curC||null;this.to=nw;this.toC=nc;this.M=M;this.cmp=cmp;if(!this.from||!anim||RMO||same){this.k=1;this.cur=nw;this.curC=nc;this.draw();return}
  const t0=performance.now(),id=this.id=(this.id||0)+1;this.k=0;const st=()=>{if(id!==this.id||!this.c.isConnected)return;const t=Math.min(1,(performance.now()-t0)/460),e=1-Math.pow(1-t,3.4);this.k=t;this.cur=this.to.map((v,i)=>this.from[i]+(v-this.from[i])*e);this.curC=this.toC?this.toC.map((v,i)=>{const s=this.fromC?this.fromC[i]:this.from[i];return s+(v-s)*e}):null;this.draw();if(t<1)requestAnimationFrame(st)};st()}
 px(x){return this.pl+x/100*(this.W-this.pl-this.pr)}py(y){return this.pt+y/100*(this.H-this.pt-this.pb)}
 draw(){if(!this.M||!this.size())return;const x=this.x,W=this.W,H=this.H,M=this.M;this.pl=2;this.pr=12;this.pt=12;this.pb=this.o.big?26:30;x.setTransform(this.d,0,0,this.d,0,0);x.clearRect(0,0,W,H);const base=H-this.pb+(this.o.big?0:4);
  const pts=this.k>=1?M.P.filter((p,i)=>!M.P[i+1]||M.P[i+1].x!==p.x).map(p=>[this.px(M.X(p.x)),this.py(M.Y(p.v))]):Array.from(this.cur,(v,i)=>[this.px(i/(NS-1)*100),this.py(v)]);
  const line=()=>{x.beginPath();pts.forEach((p,i)=>i?x.lineTo(p[0],p[1]):x.moveTo(p[0],p[1]))};const last=pts[pts.length-1];
  // remplissage : dégradé léger + trame de micro-points
  x.save();line();x.lineTo(last[0],base);x.lineTo(pts[0][0],base);x.closePath();const g=x.createLinearGradient(0,this.pt,0,base);g.addColorStop(0,alpha(PAL.acc,.17));g.addColorStop(1,alpha(PAL.acc,0));x.fillStyle=g;x.fill();x.clip();
  const st=3.7;for(let y=base-1;y>this.pt;y-=st){x.fillStyle=alpha(PAL.acc,(.05+.55*Math.pow(1-(y-this.pt)/(base-this.pt),.9)).toFixed(3));x.beginPath();for(let q=this.pl+1;q<last[0];q+=st)x.rect(q,y,1.15,1.15);x.fill()}x.restore();
  // repères de mois, axes discrets
  x.font='500 11.5px Inter';x.textAlign='center';let lx=-99;(this.o.ticks?this.o.ticks(M):[]).forEach(t=>{const X=this.px(M.X(t[0]));if(X<4||X-lx<34)return;lx=X;const j=M.at((t[0]-M.x0)/M.span),y=this.yAt(X,pts);x.strokeStyle=alpha(PAL.ink,.38);x.lineWidth=1;x.setLineDash([3,3.5]);x.beginPath();x.moveTo(X,y+3);x.lineTo(X,base);x.stroke();x.setLineDash([]);x.fillStyle=PAL.ink2;x.fillText(t[1],Math.max(x.measureText(t[1]).width/2+1,Math.min(W-14,X)),H-7)});
  if(this.o.big){const sd=v=>{const k=M.P.find(p=>p.v===v),r=k&&this.px(M.X(k.x))>W/2;x.textAlign=r?'left':'right';return r?2:W-2};x.fillStyle=PAL.ink2;x.font='500 11px Inter';x.fillText(f0(M.hi),sd(M.hi),this.py(M.Y(M.hi))-4<9?9:this.py(M.Y(M.hi))-4);x.fillText(f0(M.lo),sd(M.lo),Math.min(base-3,this.py(M.Y(M.lo))+13))}
  if(this.curC){x.save();x.setLineDash([2,5]);x.lineCap='round';x.strokeStyle=PAL.ink3;x.lineWidth=1.6;x.beginPath();this.curC.forEach((v,i)=>{const X=this.px(i/(NS-1)*100),Y=this.py(v);i?x.lineTo(X,Y):x.moveTo(X,Y)});x.stroke();x.restore()}
  x.lineJoin='round';x.lineCap='round';line();x.strokeStyle=alpha(PAL.acc,.2);x.lineWidth=6;x.stroke();line();x.strokeStyle=PAL.acc;x.lineWidth=2.1;x.stroke();
  let b=last;if(this.s!=null){const X=this.s;b=[X,this.yAt(X,pts)];x.strokeStyle=alpha(PAL.ink,.55);x.lineWidth=1;x.beginPath();x.moveTo(X,this.pt-8);x.lineTo(X,base);x.stroke()}
  this.ball(b[0],b[1],this.s!=null?8.5:5.5);this.b=b}
 yAt(X,pts){for(let i=1;i<pts.length;i++)if(pts[i][0]>=X){const p=pts[i-1],q=pts[i];return q[0]===p[0]?q[1]:p[1]+(q[1]-p[1])*(X-p[0])/(q[0]-p[0])}return pts[pts.length-1][1]}
 ball(X,Y,r){const x=this.x,pap=NOX.paper;x.fillStyle=alpha(PAL.acc,.2);x.beginPath();x.arc(X,Y,r+5.5,0,7);x.fill();const g=x.createRadialGradient(X-r*.35,Y-r*.45,r*.1,X,Y,r);if(pap){g.addColorStop(0,'#fff');g.addColorStop(.6,'#fff');g.addColorStop(1,'#DCE9FB')}else{g.addColorStop(0,'#fff');g.addColorStop(.55,'#EAF5FD');g.addColorStop(1,alpha(PAL.acc,1))}x.fillStyle=g;x.beginPath();x.arc(X,Y,r,0,7);x.fill();if(pap){x.lineWidth=2;x.strokeStyle=PAL.acc;x.stroke()}}
 wire(){const c=this.c;let on=false,x0=0,y0=0,h=0,cur=-1;const go=e=>{on=true;NOX.hold();try{c.setPointerCapture(e.pointerId)}catch(_){}at(e)},at=e=>{const r=c.getBoundingClientRect(),X=Math.max(this.pl,Math.min(this.W-this.pr,e.clientX-r.left)),j=this.M.at((X-this.pl)/(this.W-this.pl-this.pr));const day=Math.round(this.M.x0+(X-this.pl)/(this.W-this.pl-this.pr)*this.M.span);NOX.nudge(Math.min(.06,Math.abs(X-(this.s==null?X:this.s))*.004));this.s=X;this.draw();if(j!==cur){cur=j;buzz(3)}this.o.move(this.M.P[j],day,X,this.b[1])};
  const end=()=>{clearTimeout(h);if(!on)return;on=false;cur=-1;scrub.t=Date.now();const s0=this.s,t0=performance.now(),X1=this.px(100);const st=()=>{if(on||!c.isConnected)return;const t=Math.min(1,(performance.now()-t0)/320),e=1-Math.pow(1-t,3);this.s=s0+(X1-s0)*e;if(t>=1)this.s=null;this.draw();if(t<1)requestAnimationFrame(st)};st();this.o.end()};
  c.addEventListener('pointerdown',e=>{x0=e.clientX;y0=e.clientY;clearTimeout(h);h=setTimeout(()=>go(e),this.o.big?60:150)});c.addEventListener('pointermove',e=>{if(on){at(e);return}const dx=Math.abs(e.clientX-x0),dy=Math.abs(e.clientY-y0);if(e.pressure===0&&e.pointerType==='mouse')return;if(dx>7&&dx>dy*1.3){clearTimeout(h);go(e)}else if(dy>9)clearTimeout(h)});
  ['pointerup','pointercancel'].forEach(t=>c.addEventListener(t,end))}
 off(){charts.delete(this)}}
const scrub={t:0};
window.NOXP=()=>{pal();charts.forEach(c=>{if(!c.c.isConnected)charts.delete(c);else c.draw()})};
const ticks=M=>{const o=[];for(let m=0;m<12;m++){const x=doy(m,1);if(x>=M.x0&&x<=M.x0+M.span)o.push([x,MS[m]+(MS[m].length>3?'':'.')])}if(o.length<2){o.length=0;for(let k=0;k<4;k++){const x=Math.round(M.x0+M.span*(k+.12)/4);o.push([x,dlab(x)])}}return o};
const RGD={'1':30,'3':91,'6':182,'a':null},RGL={'1':'sur 30 jours','3':'sur 3 mois','6':'sur 6 mois','a':'depuis le 1er janvier'};
const rFrom=rg=>RGD[rg]==null?0:Math.max(0,TODAY-RGD[rg]);

/* ——— échéances : repérées dans l'historique, ou ajoutées à la main ——— */
let SUB=LS.get('nox-subs',{}),PLAN=LS.get('nox-plan',[]),RES=LS.get('nox-res',[]);
const recKey=n=>norm(n).replace(/janvier|fevrier|mars|avril|mai|juin|juillet|aout|septembre|octobre|novembre|decembre/g,'').replace(/[0-9]/g,'').replace(/\s+/g,' ').trim();
const D0=()=>{const d=new Date();d.setHours(0,0,0,0);return d};
const addM=(d,n,day)=>{const e=new Date(d.getFullYear(),d.getMonth()+n,1),k=day||d.getDate();e.setDate(Math.min(k,new Date(e.getFullYear(),e.getMonth()+1,0).getDate()));return e};
const dfmt=d=>d.getDate()+' '+MD[d.getMonth()],dkey=d=>d.getFullYear()+'-'+pad(d.getMonth()+1)+'-'+pad(d.getDate());
const clean=n=>{const s=n.replace(/abonnement\s*/i,'').replace(new RegExp('\\b('+MO.join('|')+')\\b','ig'),'').replace(/\s+/g,' ').trim()||n;return s.charAt(0).toUpperCase()+s.slice(1)};
function recurring(){const g={};TXA.forEach(x=>{if(x.start||x.t==='g'&&!/abonnement/.test(norm(x.n)))return;(g[x.t+'|'+recKey(x.n)]=g[x.t+'|'+recKey(x.n)]||[]).push(x)});const out=[],t0=D0();
 for(const k in g){const L=g[k],ms_=new Set(L.map(x=>x.m)),ab=/abonnement|claude|spotify|netflix|disney|hostinger|prime/.test(norm(L[0].n)),st=SUB[k]||{};if(st.st==='no')continue;if(ms_.size<(ab?2:3)&&st.st!=='ok')continue;
  const l=L[L.length-1],vs=L.slice(-3).map(x=>x.v).sort((a,b)=>a-b),last=new Date(YEAR,l.m,l.d);let nx=addM(last,1,l.d);const late=(t0-nx)/864e5;if(late>24&&st.st!=='ok')continue;while(nx<t0)nx=addM(nx,1,l.d);
  out.push({k,n:clean(l.n),t:l.t,v:st.v||vs[vs.length>>1],day:l.d,next:nx,ok:st.st==='ok',pro:l.pro,cnt:L.length,ref:l})}
 PLAN.filter(p=>p.day).forEach(p=>{let nx=new Date(t0.getFullYear(),t0.getMonth(),1);nx=addM(nx,0,p.day);if(nx<t0)nx=addM(nx,1,p.day);out.push({k:'p'+p.id,id:p.id,n:p.n,t:p.t,v:p.v,day:p.day,next:nx,ok:true,man:true,pro:p.pro})});
 return out.sort((a,b)=>a.next-b.next)}
/* toutes les échéances jusqu'à n jours */
function upcoming(n,all){const t0=D0(),end=new Date(+t0+n*864e5),o=[];recurring().forEach(r=>{if(!r.ok&&!all)return;for(let d=r.next;d<=end;d=addM(d,1,r.day))o.push(Object.assign({},r,{d}))});PLAN.filter(p=>p.date).forEach(p=>{const d=new Date(p.date+'T00:00');if(d>=t0&&d<=end)o.push({k:'p'+p.id,id:p.id,n:p.n,t:p.t,v:p.v,d,ok:true,man:true})});return o.sort((a,b)=>a.d-b.d)}
const inScope=x=>NX.scope==='pro'?x.pro:NX.scope==='perso'?!x.pro:true;
function reserved(){const m=RES.reduce((a,x)=>a+x.v,0);let due=0;if(NX.due!==false){const e=new Date();const n=new Date(e.getFullYear(),e.getMonth()+1,0).getDate()-e.getDate();due=upcoming(n,true).filter(x=>x.t!=='g').reduce((a,x)=>a+x.v,0)}return{m,due,tot:Math.round((m+due)*100)/100}}
const GK={d:['Dépenses','r1'],i:['Investi','r2'],r:['Remboursé','r3']};
function goals(){const S=statsA(),R=rembGain(),a=S.g*G.dep/100,b=S.g*G.inv/100;return[{id:'d',n:'Dépenses',cur:S.d,max:a,p:a?S.d/a:0,cap:true},{id:'i',n:'Investi',cur:S.i,max:b,p:b?S.i/b:0},{id:'r',n:'Remboursé',cur:R,max:G.remb,p:G.remb?R/G.remb:0}]}
const pct=p=>Math.floor(p*100+1e-9)+' %';

/* ——— accueil ——— */
let RG0='3',HC=null,ringSel=null;const rp={};
const icoS=c=>'background:color-mix(in srgb,'+c+' var(--icb),transparent);color:color-mix(in srgb,'+c+' var(--icm),var(--ink))';
function home(){return '<div class="st home"><div class="hero2"><div id="orb" role="button" aria-label="Résumé rapide"></div><div class="bal" id="bal"><div class="ballb" id="ballb" data-f="a">Solde actuel</div><div class="num solde" id="solde" data-f="b"></div><button class="var" id="var" data-act="range" data-f="c"></button></div></div>'+
 '<section class="panel"><canvas id="hc"></canvas><div class="capsule" id="hcap"></div>'+
 '<div class="trio3"><button data-go="mouv" data-ft="g"><small>Gains</small><b class="num" id="tg"></b></button><button data-go="mouv" data-ft="d"><small>Dépenses</small><b class="num" id="td"></b></button><button data-go="mouv" data-ft="i"><small>Investi</small><b class="num" id="ti"></b></button></div>'+
 '<button class="ptitle" data-act="rings"><span class="num">Objectifs '+YEAR+'</span>'+ms('chevron_right','','chev')+'</button><div class="goals"><div class="gring" id="gring"></div><div class="gleg" id="gleg"></div></div>'+
 '<button class="next" id="next" data-act="next"></button></section><div id="hrest"></div></div>'}
function ringBuild(el,size,R){const c=size/2,sw=size*.077;el.innerHTML='<svg width="'+size+'" height="'+size+'" viewBox="0 0 '+size+' '+size+'">'+R.map((r,j)=>{const rad=c-sw/2-1-j*(sw+size*.036),C=2*Math.PI*rad;return '<g data-r="'+r.id+'"><circle cx="'+c+'" cy="'+c+'" r="'+rad+'" fill="none" stroke="var(--fill)" stroke-width="'+sw+'"/><circle class="arc2" cx="'+c+'" cy="'+c+'" r="'+rad+'" fill="none" stroke="var(--'+GK[r.id][1]+')" stroke-width="'+sw+'" stroke-linecap="round" stroke-dasharray="'+C+'" transform="rotate(-90 '+c+' '+c+')" data-c="'+C+'"/><circle class="over" cx="'+c+'" cy="'+c+'" r="'+rad+'" fill="none" stroke="var(--ink)" stroke-opacity=".55" stroke-width="'+sw*.26+'" stroke-linecap="round" stroke-dasharray="'+C+'" stroke-dashoffset="'+C+'" transform="rotate(-90 '+c+' '+c+')" data-c="'+C+'"/><circle cx="'+c+'" cy="'+c+'" r="'+rad+'" fill="none" stroke="transparent" stroke-width="'+(sw+size*.036)+'"/></g>'}).join('')+'</svg><div class="gc0"><b class="num"></b><small></small></div>'}
function ringSet(el,R,anim){R.forEach(r=>{const g=el.querySelector('[data-r="'+r.id+'"]'),a=g.querySelector('.arc2'),v=g.querySelector('.over'),C=+a.dataset.c,from=rp[r.id]==null?0:rp[r.id],off=p=>C*(1-Math.max(.004,Math.min(p,1)));a.style.strokeDashoffset=off(r.p);v.style.strokeDashoffset=C*(1-Math.min(Math.max(r.p-1,0),1));v.style.display=r.p>1?'':'none';if(anim&&!RMO&&Math.abs(from-r.p)>.0005)a.animate([{strokeDashoffset:off(from)},{strokeDashoffset:off(r.p)}],{duration:1000,easing:EASE})})}
function ringPick(el,leg,id){const R=goals(),s=R.find(r=>r.id===id);el.querySelectorAll('[data-r]').forEach(g=>{const on=g.dataset.r===id;g.style.opacity=id&&!on?.26:1;g.querySelector('.arc2').style.strokeWidth=on?(+g.querySelector('.arc2').getAttribute('stroke-width')*1.22):''});if(leg)leg.querySelectorAll('[data-r]').forEach(b=>b.classList.toggle('dim',!!id&&b.dataset.r!==id));
 const c=el.querySelector('.gc0');if(s){odo(c.firstChild,s.cur,{f:f0,small:false});c.lastChild.textContent=(s.cap?'plafond ':'sur ')+f0(s.max)}c.classList.toggle('on',!!s)}
function paintHome(first){if(!$('#solde'))return;const S=stats(),A=statsA(),sc=NX.scope||'all',R=goals();
 $('#ballb').textContent=sc==='all'?'Solde actuel':sc==='pro'?'Résultat Pro':'Résultat Perso';odo($('#solde'),S.solde,{now:first});fitBal();
 const M=cgeo(series(rFrom(RG0)),false),dv=M.P[M.P.length-1].v-M.P[0].v,lab=RGL[RG0];
 $('#var').innerHTML='<span>'+sg(dv,true)+' '+lab+'</span>'+ms('unfold_more');
 if(!HC||!HC.c.isConnected){HC=new Chart($('#hc'),{ticks,move:(p,day,X,Y)=>{odo($('#solde'),p.v,{now:true});$('#ballb').textContent=p.x===day&&p.t?p.t.n:'Solde au '+dlab(day);const c=$('#hcap');c.textContent=dlab(day);c.classList.add('on');const w=c.offsetWidth;c.style.transform='translate3d('+Math.max(4,Math.min(HC.W-w-4,X-w/2))+'px,'+Math.max(-8,Y-44)+'px,0)'},end:()=>{$('#hcap').classList.remove('on');$('#ballb').textContent=sc==='all'?'Solde actuel':sc==='pro'?'Résultat Pro':'Résultat Perso';odo($('#solde'),stats().solde,{dur:320})}})}
 HC.set(M,null,!first);
 odo($('#tg'),S.g,{f:f0,small:false,now:first});odo($('#td'),S.d,{f:f0,small:false,now:first});odo($('#ti'),S.i,{f:f0,small:false,now:first});
 const gr=$('#gring');if(!gr.firstChild){ringBuild(gr,Math.round(Math.min(app.clientWidth,430)*.295),R);$('#gleg').innerHTML=R.map(r=>'<button data-r="'+r.id+'"><i style="background:var(--'+GK[r.id][1]+')"></i><span>'+r.n+'<small></small></span><b class="num"></b></button>').join('')}
 ringSet(gr,R,true);R.forEach(r=>{const b=$('#gleg [data-r="'+r.id+'"]');odo(b.querySelector('b'),Math.floor(r.p*100+1e-9),{f:n=>n+' %',small:false,raw:true,now:first});b.querySelector('small').textContent=r.cap?(r.p>1?'plafond dépassé':'du plafond'):r.id==='i'?'de l’objectif':'depuis le '+G.from.d+' '+MD[G.from.m];rp[r.id]=r.p});if(ringSel)ringPick(gr,$('#gleg'),ringSel);
 const up=upcoming(45,true).filter(x=>x.t!=='g'&&inScope(x))[0];$('#next').innerHTML='<span class="num">À venir</span><i></i>'+(up?'<span class="nx">'+esc(up.n)+' · '+dfmt(up.d)+(up.ok?'':' <em>?</em>')+'</span><b class="num">−'+f(up.v)+'</b>':'<span class="nx">Aucune échéance prévue</span>');
 $('#hrest').innerHTML=rest(S);NOX.density(1+Math.max(-.25,Math.min(.25,A.solde/4000)))}
function fitBal(){const b=$('#solde');if(!b)return;b.style.fontSize='';const max=NOX.comp==='center'?app.clientWidth-44:app.clientWidth*.535,w=b.firstChild?b.firstChild.getBoundingClientRect().width:0;if(w>max)b.style.fontSize=(parseFloat(getComputedStyle(b).fontSize)*max/w)+'px'}
function rest(S){const cm=S.mon[CUR],ins=insights(S);
 return '<div class="sh2"><span>'+MO[CUR]+'</span><button data-go="mois" data-m="'+CUR+'">Détails</button></div>'+
 ((cm.g+cm.d+cm.i)===0?'<div class="grp"><div class="cell plain" data-go="mois" data-m="'+Math.max(CUR-1,0)+'"><div class="ico" style="'+icoS('var(--r3)')+'">'+ms('wb_twilight')+'</div><div style="flex:1"><div class="ttl">Rien encore ce mois-ci</div><div class="sub">'+(CUR>0?MO[CUR-1]+' s’est fini à '+sg(S.mon[CUR-1].r):'Le mois commence')+'</div></div>'+ms('chevron_right','','chev')+'</div></div>':
 '<div class="grp"><div class="cell plain mres" data-go="mois" data-m="'+CUR+'"><div style="flex:1"><div class="sub" style="margin:0">Résultat du mois</div><div class="num" style="font-size:27px">'+sg(cm.r)+'</div></div><div class="m3">'+[['Gains',cm.g],['Dépenses',cm.d],['Investi',cm.i]].map(k=>'<div><small>'+k[0]+'</small><b>'+f0(k[1])+'</b></div>').join('')+'</div></div></div>')+
 '<div class="sh2"><span>Outils</span></div><div class="tools">'+[['account_balance_wallet','Disponible','avail'],['event_repeat','Échéances','subs'],['insights','Prévisions','fc'],['calendar_month','Calendrier','cal'],['summarize','Bilan du mois','rep'],['tune','Réglages','set']].map(t=>'<button data-act="'+t[2]+'">'+ms(t[0])+'<span>'+t[1]+'</span></button>').join('')+'</div>'+
 '<div class="sh2"><span>À retenir</span></div><div class="grp">'+ins.map(x=>'<div class="cell" '+(x.go?'data-go="'+x.go+'"':'data-q="'+esc(x.q||'')+'"')+'><div class="ico" style="'+icoS(x.bg)+'">'+ms(x.ic)+'</div><div style="flex:1;min-width:0"><div class="ttl">'+esc(x.t)+'</div><div class="sub">'+esc(x.s||'')+'</div></div><span class="dim">'+x.v+'</span>'+ms('chevron_right','','chev')+'</div>').join('')+'</div>'+
 '<div class="sh2"><span>Récent</span><button data-go="mouv">Tout voir</button></div><div class="grp">'+recent().slice(0,4).map(x=>row(x,false)).join('')+'</div><div class="foot" id="ago">'+ago()+'</div>'}

/* ——— mois ——— */
let mcmp='n';
function mois(){return '<div class="st">'+head(MO[selM],'',sbtn)+'<div class="grp mcard"><div class="mtop"><span id="mlab">Résultat</span><b class="num" id="mres"></b></div><div class="mbars" id="mbars"></div><div class="m3 wide" id="m3">'+[['Gains','gain'],['Dépenses','dep'],['Investi','inv']].map(k=>'<div><small><i style="background:var(--'+k[1]+')"></i>'+k[0]+'</small><b class="num"></b><em></em></div>').join('')+'</div></div>'+
 '<div style="margin-top:12px">'+segHTML('mc',[['n','Seul'],['p','Mois d’avant'],['a','Moyenne '+YEAR]],mcmp)+'</div><button class="btn sec" data-act="rep" style="margin-top:12px">'+ms('summarize','font-size:20px;margin-right:8px')+'Bilan du mois</button><div id="mlist2"></div></div>'}
function monthInit(){const S=stats(),mx=Math.max(...S.mon.map(x=>Math.max(x.g,x.d+x.i)),1),w=$('#mbars');
 w.innerHTML='<div class="lens" id="lens"></div>'+MS.map((n,i)=>{const m=S.mon[i]||{g:0,d:0,i:0},h=v=>(v/mx*46).toFixed(2)+'%';return '<div class="mb'+(i>CUR?' fut':'')+'" data-i="'+i+'"><div class="u"><i style="height:'+Math.max(m.g/mx*100,m.g?2:0).toFixed(1)+'%;background:var(--gain)"></i></div><div class="d"><i style="height:'+(m.d/mx*100).toFixed(1)+'%;background:var(--dep)"></i><i style="height:'+(m.i/mx*100).toFixed(1)+'%;background:var(--inv)"></i></div><span>'+n.slice(0,3)+'</span></div>'}).join('');
 const L=$('#lens');let on=false,x0=0;const cw=()=>w.clientWidth/12,put=(x,an)=>{L.style.transition=an?'transform .38s '+SPRING:'none';L.style.transform='translate3d('+x+'px,0,0)'};L.style.width=cw()+'px';put(selM*cw());
 const at=e=>{const r=w.getBoundingClientRect();const x=Math.max(0,Math.min(w.clientWidth-cw(),e.clientX-r.left-cw()/2)),i=Math.min(CUR,Math.round(x/cw()));put(Math.min(x,(CUR+.25)*cw()));if(i!==selM){selM=i;buzz(4);monthPaint(true,true)}};
 w.addEventListener('pointerdown',e=>{on=true;x0=e.clientX;w._mv=false;try{w.setPointerCapture(e.pointerId)}catch(_){}L.classList.add('on')});w.addEventListener('pointermove',e=>{if(on&&(w._mv||Math.abs(e.clientX-x0)>6)){w._mv=true;at(e)}});
 const end=e=>{if(!on)return;on=false;L.classList.remove('on');if(!w._mv&&e.type==='pointerup')at(e);put(selM*cw(),true);monthPaint(true)};w.addEventListener('pointerup',end);w.addEventListener('pointercancel',end);monthPaint(false)}
function monthPaint(an,lite){const S=stats(),m=S.mon[selM],tot=S.mon.reduce((a,x)=>a+x.r,0),n=S.mon.length;V.querySelector('.lt h1').textContent=MO[selM];V.querySelector('.lt .eb').textContent=YEAR+' · '+sg(tot,1);odo($('#mres'),m.r,{f:x=>sg(x),now:!an,small:false});
 const ref=mcmp==='p'?S.mon[selM-1]:mcmp==='a'?{g:S.g/n,d:S.d/n,i:S.i/n,r:tot/n}:null,nm=mcmp==='p'?(selM?MO[selM-1].toLowerCase():''):'la moyenne';
 $('#mlab').textContent=ref?'Résultat · '+sg(m.r-ref.r,1)+' vs '+nm:mcmp==='p'?'Résultat · pas de mois avant':'Résultat';
 ['g','d','i'].forEach((k,j)=>{const b=$('#m3').children[j];odo(b.children[1],m[k],{f:f0,small:false,now:!an});b.children[2].textContent=ref?sg(m[k]-ref[k],1):''});
 $('#mbars').querySelectorAll('.mb').forEach(b=>b.classList.toggle('on',+b.dataset.i===selM));if(lite)return;
 const L=TX.filter(x=>x.m===selM).reverse(),l=$('#mlist2');l.innerHTML='<div class="sh2"><span>'+L.length+' mouvement'+(L.length>1?'s':'')+'</span></div><div class="grp">'+(L.length?L.map(x=>row(x,true)).join(''):'<div class="empty">Aucun mouvement ce mois-là</div>')+'</div>';if(an&&!RMO)l.animate([{opacity:.2,transform:'translate3d(0,8px,0)'},{opacity:1,transform:'none'}],{duration:260,easing:EASE})}

/* ——— activité ——— */
function mouvList(){const qq=norm(q).trim();const L=recent().filter(x=>(ft==='all'||x.t===ft)&&(fc==null||(x.t===fc[0]&&x.c===fc[1]))&&(!qq||norm(x.n+' '+CAT[x.t][x.c][1]+' '+MO[x.m]).includes(qq)||String(x.v).replace('.',',').startsWith(qq)));
 let html='',cm=-1,buf=[];const flushG=()=>{if(buf.length){const s=buf.reduce((a,x)=>a+(x.t==='g'?x.v:-x.v),0);html+='<div class="sh2"><span>'+MO[cm]+'</span><span style="text-transform:none">'+sg(s)+'</span></div><div class="grp">'+buf.map(x=>row(x,true)).join('')+'</div>'}buf=[]};
 L.forEach(x=>{if(x.m!==cm){flushG();cm=x.m}buf.push(x)});flushG();return {html:html||'<div class="grp" style="margin-top:16px"><div class="empty">Aucun résultat'+(qq?' pour « '+esc(q)+' »':'')+'</div></div>',n:L.length}}
const nmv=n=>n+' mouvement'+(n>1?'s':'');
function mouvPaint(an){const go=()=>{const r=mouvList();$('#mlist').innerHTML=r.html;V.querySelector('.lt .eb').textContent=nmv(r.n)};an?flip(()=>[...V.querySelectorAll('#mlist .sw')].filter(e=>{const t=e.getBoundingClientRect().top;return t>-80&&t<innerHeight+80}).slice(0,24),go,360):go()}
function mouv(){const r=mouvList();return '<div class="st">'+head('Activité',nmv(r.n),sbtn)+'<div class="search'+(q?' has':'')+'">'+ms('search')+'<input id="q" type="search" placeholder="Nom, catégorie, mois, montant" value="'+esc(q)+'" autocomplete="off"><button class="x" data-act="clearq" aria-label="Effacer">'+ms('cancel','','fill1')+'</button></div>'+
 (fc?'<div style="margin-top:10px"><button class="chip on" data-act="clearfc">'+ms(CAT[fc[0]][fc[1]][0])+CAT[fc[0]][fc[1]][1]+' '+ms('close')+'</button></div>':'')+
 '<div style="margin-top:12px">'+segHTML('ft',[['all','Tout'],['g','Gains'],['d','Dépenses'],['i','Investi']],ft)+'</div><div style="margin-top:8px">'+segHTML('fp',[['all','Perso + Pro'],['perso','Perso'],['pro','Pro']],NX.scope||'all')+'</div><div id="mlist">'+r.html+'</div></div>'}
/* appui long sur une ligne */
let CTX=null;function ctxOpen(cell){const x=TXA.find(t=>t.k==cell.dataset.k);if(!x)return;buzz(16);const r=cell.getBoundingClientRect(),a=app.getBoundingClientRect(),el=$('#ctx');CTX=x;const ed=canEdit();
 el.innerHTML='<div class="ctxs"></div><div class="ctxc" style="left:'+(r.left-a.left)+'px;top:'+(r.top-a.top)+'px;width:'+r.width+'px;height:'+r.height+'px">'+cell.outerHTML+'</div><div class="ctxm">'+[['edit','Modifier'],['content_copy','Refaire aujourd’hui'],...(ed?[['swap_horiz','Passer en '+(x.pro?'Perso':'Pro')],['delete','Supprimer']]:[])].map((k,i)=>'<button data-x="'+k[0]+'">'+k[1]+ms(k[0])+'</button>').join('')+'</div>';
 const m=el.querySelector('.ctxm'),h=48*(ed?4:2)+12,below=r.bottom-a.top+h+110<app.clientHeight;m.style.left=(r.left-a.left+8)+'px';m.style.top=(below?r.bottom-a.top+10:r.top-a.top-h-10)+'px';m.style.transformOrigin=below?'24px 0':'24px 100%';el.classList.add('on');
 if(!RMO){m.animate([{transform:'scale(.6)',opacity:0},{transform:'none',opacity:1}],{duration:360,easing:SPRING});el.querySelector('.ctxc').animate([{transform:'none'},{transform:'scale(1.02)'}],{duration:220,fill:'forwards',easing:EASE})}}
const ctxClose=()=>{const e=$('#ctx');if(!e.classList.contains('on'))return;e.classList.remove('on');setTimeout(()=>{if(!e.classList.contains('on'))e.innerHTML=''},220)};
let ctxD=false;$('#ctx').addEventListener('pointerdown',()=>ctxD=true);$('#ctx').addEventListener('click',e=>{if(!ctxD)return;ctxD=false;const b=e.target.closest('[data-x]'),x=CTX;ctxClose();if(!b||!x)return;const k=b.dataset.x;if(k==='edit')openDetail(x);else if(k==='delete')delRow(x.ref);else if(k==='swap_horiz'){editRow(x.ref,{pp:x.pro?'Perso':'Pro'});toast('Déplacé en '+(x.pro?'Perso':'Pro'))}else openForm(x.t,{v:x.v,c:x.c,pro:x.pro,note:x.n})});
let lpT=0,lpX=0,lpY=0;V.addEventListener('pointerdown',e=>{clearTimeout(lpT);const c=e.target.closest('.cell[data-k]');if(!c)return;lpX=e.clientX;lpY=e.clientY;lpT=setTimeout(()=>{swiped=true;setTimeout(()=>swiped=false,700);sw0=null;ctxOpen(c)},430)});
V.addEventListener('pointermove',e=>{if(Math.hypot(e.clientX-lpX,e.clientY-lpY)>8)clearTimeout(lpT)});['pointerup','pointercancel','scroll'].forEach(t=>V.addEventListener(t,()=>clearTimeout(lpT)));

/* ——— catégories ——— */
let csel=null,DA=null;const DR=78,DW=17;
const cdata=()=>{const C=CAT[pm],D=C.map((_,i)=>sum(TX.filter(x=>x.t===pm&&x.c===i))),tot=D.reduce((a,x)=>a+x,0);return{C,tot,o:D.map((v,i)=>[v,i]).filter(x=>x[0]>0).sort((a,b)=>b[0]-a[0])}};
const shade=(j,n)=>'color-mix(in oklab,var(--r1) '+Math.round(100-j/Math.max(n-1,1)*100)+'%,var(--r3))';
function postes(){return '<div class="st">'+head('Catégories',YEAR+'',sbtn)+'<div style="margin-top:12px">'+segHTML('pm',[['d','Dépenses'],['i','Investi'],['g','Gains']],pm)+'</div><div class="grp dcard"><div class="donut2"><svg id="dsvg" width="196" height="196" viewBox="0 0 196 196"></svg><div class="dc"><small id="dl"></small><b class="num" id="dt"></b><em id="dp"></em></div></div><div id="clist"></div></div></div>'}
function catPaint(an){const{C,tot,o}=cdata(),n=o.length,sv_=$('#dsvg'),Cc=2*Math.PI*DR;let acc=0;const tgt=o.map(x=>{const s=[acc,acc+x[0]/tot];acc=s[1];return s});const from=DA||[];
 if(sv_.childElementCount<=n||sv_._n!==n){sv_._n=n;sv_.innerHTML='<circle cx="98" cy="98" r="'+DR+'" fill="none" stroke="var(--fill)" stroke-width="'+DW+'"/>'+o.map((_,j)=>'<circle class="sgm" data-s="'+j+'" cx="98" cy="98" r="'+DR+'" fill="none" stroke-width="'+DW+'" transform="rotate(-90 98 98)" stroke-dasharray="0 999"/>').join('')}
 const els=[...sv_.querySelectorAll('.sgm')];els.forEach((e,j)=>e.style.stroke=shade(j,n));const id=catPaint.id=(catPaint.id||0)+1,t0=performance.now();const put=k=>{DA=tgt.map((t,j)=>{const f0_=from[j]||[1,1];return[f0_[0]+(t[0]-f0_[0])*k,f0_[1]+(t[1]-f0_[1])*k]});els.forEach((e,j)=>{const a=DA[j],len=Math.max((a[1]-a[0])*Cc-(n>1?3:0),.01);e.setAttribute('stroke-dasharray',len.toFixed(2)+' '+(Cc+9).toFixed(2));e.setAttribute('stroke-dashoffset',(-a[0]*Cc).toFixed(2))})};
 if(an&&!RMO)(function st(){if(id!==catPaint.id||!sv_.isConnected)return;const t=Math.min(1,(performance.now()-t0)/480);put(1-Math.pow(1-t,3.2));if(t<1)requestAnimationFrame(st)})();else put(1);
 $('#clist').innerHTML=n?o.map((x,j)=>'<div class="cell" data-cs="'+j+'"><div class="ico" style="'+icoS(shade(j,n))+'">'+ms(C[x[1]][0])+'</div><div style="flex:1;min-width:0"><div class="ttl">'+C[x[1]][1]+'</div><div class="sub">'+Math.round(x[0]/tot*100)+' % · '+nmv(TX.filter(t=>t.t===pm&&t.c===x[1]).length)+'</div></div><span class="val">'+f(x[0])+'</span><button class="chevb" data-fc="'+pm+','+x[1]+'" aria-label="Voir les mouvements">'+ms('chevron_right','','chev')+'</button></div>').join(''):'<div class="empty">Rien pour l’instant</div>';
 if(csel!=null&&csel>=n)csel=null;catSel(csel,an)}
function catSel(j,an){csel=j;const{C,tot,o}=cdata(),x=j==null?null:o[j];$('#dl').textContent=x?C[x[1]][1]:{d:'Dépenses',i:'Investi',g:'Gains'}[pm];odo($('#dt'),x?x[0]:tot,{f:f0,small:false,now:!an});$('#dp').textContent=x?Math.round(x[0]/tot*100)+' %':'en '+YEAR;V.querySelectorAll('.sgm').forEach((e,k)=>{e.style.strokeWidth=k===j?DW+7:DW;e.style.opacity=j!=null&&k!==j?.35:1});V.querySelectorAll('[data-cs]').forEach((e,k)=>e.classList.toggle('hl',k===j))}

/* ——— pages ——— */
const VIEWS={home,mois,mouv,postes},SCR={};
function after(an){if(tab==='home')paintHome(true);else if(tab==='mois')monthInit();else if(tab==='postes'){if(an)DA=null;catPaint(an)}setSync(syncState);pushWidget();chrome()}
function render(an){if(!an&&tab==='home'&&$('#solde')){paintHome(false);setSync(syncState);pushWidget();return}
 if(!an&&tab==='mouv'&&$('#mlist')&&!render.full){mouvPaint(false);setSync(syncState);pushWidget();return}render.full=false;
 const y=V.scrollTop;if(tab!=='home')HC=null;V.innerHTML=VIEWS[tab]();V.scrollTop=an?(SCR[tab]||0):y;after(an);
 if(an&&!RMO&&V.firstElementChild)V.firstElementChild.animate([{opacity:0,transform:navDir?'translate3d('+navDir*22+'px,0,0)':'translate3d(0,8px,0)'},{opacity:1,transform:'none'}],{duration:280,easing:EASE});navDir=0}
let barsL=null;function chrome(){const y=V.scrollTop,h=tab==='home';NOX.home(h);NOX.scroll(h?y:0);const dk=!h||y>app.clientWidth*.3,l=NOX.paper&&(dk||SH.classList.contains('on'));app.classList.toggle('dk',dk);app.classList.toggle('sc',y>8);if(l!==barsL){barsL=l;if(N&&N.bars)N.bars(!!l)}}
V.addEventListener('scroll',()=>{SCR[tab]=V.scrollTop;chrome()},{passive:true});
let qT;V.addEventListener('input',e=>{if(e.target.id==='q'){q=e.target.value;e.target.parentNode.classList.toggle('has',!!q);clearTimeout(qT);qT=setTimeout(()=>mouvPaint(true),70)}});
function setScope(v){NX.scope=v;sv();rescope();const l=$('#scl');l.textContent={all:'Tout',perso:'Perso',pro:'Pro'}[v];if(tab==='home')paintHome(false);else if(tab==='mouv')mouvPaint(true);else if(tab==='mois'){monthInit()}else catPaint(true)}
V.addEventListener('click',e=>{if(swiped){swiped=false;return}const d=e.target.closest('[data-del],[data-seg] button,[data-act],[data-go],[data-q],[data-fc],[data-cs],[data-s],[data-r],[data-k]');if(!d){if(tab==='postes'&&csel!=null)catSel(null,true);return}const k=d.dataset;
 if(k.del!==undefined){const x=TXA.find(t=>t.k==k.del);if(x)delRow(x.ref);return}
 const s2=d.closest('[data-seg]');if(s2){const id=s2.dataset.seg,v=k.v;segGo(s2,[...s2.querySelectorAll('button')].indexOf(d));buzz(5);if(id==='ft'){ft=v;mouvPaint(true)}else if(id==='fp')setScope(v);else if(id==='pm'){pm=v;csel=null;catPaint(true)}else if(id==='mc'){mcmp=v;monthPaint(true,true)}return}
 if(k.act){const A={range(){const o=['3','6','a','1'];RG0=o[(o.indexOf(RG0)+1)%4];buzz(6);paintHome(false)},rings:openRings,next:openSubs,sync:openSync,goals:openGoals,avail:openAvail,subs:openSubs,fc:openForecast,cal:openCal,rep:()=>openReport(tab==='mois'?selM:CUR),set:openSet,clearq(){q='';render.full=true;render(false)},clearfc(){fc=null;render.full=true;render(false)}};if(A[k.act])A[k.act]();return}
 if(k.r){ringSel=ringSel===k.r?null:k.r;buzz(6);ringPick($('#gring'),$('#gleg'),ringSel);return}
 if(k.q!==undefined){q=k.q;fc=null;ft='all';SCR.mouv=0;go('mouv');return}
 if(k.fc){const p=k.fc.split(',');fc=[p[0],+p[1]];q='';ft='all';SCR.mouv=0;go('mouv');return}
 if(k.cs!==undefined||k.s!==undefined){const j=+(k.cs!==undefined?k.cs:k.s);buzz(6);catSel(csel===j?null:j,true);return}
 if(k.go){if(k.m!==undefined)selM=+k.m;if(k.go==='mouv'){q='';fc=null;ft=k.ft||'all';SCR.mouv=0}go(k.go);return}
 if(k.k!==undefined){const x=TXA.find(t=>t.k==k.k);if(x)openDetail(x)}});
V.addEventListener('click',e=>{if(e.target.id==='hc'&&Date.now()-scrub.t>450)openSolde()});

/* ——— en-tête : périmètre et confidentialité ——— */
$('#scb').addEventListener('click',()=>{const m=$('#scm'),on=m.classList.toggle('on');buzz(5);if(on)m.querySelectorAll('button').forEach(b=>b.classList.toggle('on',b.dataset.v===(NX.scope||'all')))});
$('#scm').addEventListener('click',e=>{const b=e.target.closest('button');if(!b)return;$('#scm').classList.remove('on');setScope(b.dataset.v)});
document.addEventListener('pointerdown',e=>{if(!e.target.closest('#scm,#scb'))$('#scm').classList.remove('on')},true);
$('#brand').addEventListener('click',()=>{if(tab!=='home')go('home');else if(V.scrollTop>10)V.scrollTo({top:0,behavior:RMO?'auto':'smooth'});else openSet()});
/* les montants se défont en particules, puis restent masqués */
function dust(rects,out){if(RMO||!rects.length)return;const c=$('#fx'),x=c.getContext('2d'),W=app.clientWidth,H=app.clientHeight,d=Math.min(devicePixelRatio||1,2);c.width=W*d;c.height=H*d;c.style.display='block';x.scale(d,d);const P=[];const per=Math.max(10,Math.min(70,620/rects.length));rects.forEach(r=>{for(let i=0;i<per;i++)P.push([r.left+Math.random()*r.width,r.top+r.height*(.2+Math.random()*.6),(Math.random()-.5)*46,(Math.random()-.8)*38,Math.random(),r.c])});const t0=performance.now();
 (function st(){const t=(performance.now()-t0)/620;x.clearRect(0,0,W,H);if(t>=1){c.style.display='none';return}const k=out?t:1-t,e=k*(2-k);for(const p of P){x.globalAlpha=Math.max(0,Math.min(1,(1-k)*(.5+p[4]*.7)));x.fillStyle=p[5];x.fillRect(p[0]+p[2]*e,p[1]+p[3]*e,1.1+p[4],1.1+p[4])}requestAnimationFrame(st)})()}
function moneyRects(){const o=[],a=app.getBoundingClientRect(),w=document.createTreeWalker(app,NodeFilter.SHOW_TEXT);let n;const seen=new Set;while(n=w.nextNode()){if(!/€/.test(n.data))continue;let e=n.parentElement;const b=e.closest('.num,.val,.dim,.gv,b')||e;if(seen.has(b))continue;seen.add(b);const r=b.getBoundingClientRect();if(r.width&&r.bottom>0&&r.top<innerHeight)o.push({left:r.left-a.left,top:r.top-a.top,width:r.width,height:r.height,c:getComputedStyle(b).color})}return o}
function setPriv(v){const R=v?moneyRects():null;PRIV=v;NX.priv=v;sv();if(R)dust(R,true);const e=$('#eye');e.innerHTML=ms(v?'visibility_off':'visibility');e.setAttribute('aria-pressed',v);buzz(8);render.full=true;if(tab==='home')paintHome(false);else render(false);if(HC&&tab==='home')HC.draw();if(!v)dust(moneyRects(),false);if(SH.classList.contains('on'))closeSheet()}
$('#eye').addEventListener('click',()=>setPriv(!PRIV));

/* ——— la sphère : toucher, résumé, menu ——— */
let ob=null;const orbXY=e=>{const b=NOX.orb(),W=app.clientWidth,a=app.getBoundingClientRect();return[((e.clientX-a.left)/W-b.x)/b.r,-((e.clientY-a.top)/W-b.y)/b.r]};
V.addEventListener('pointerdown',e=>{if(e.target.id!=='orb')return;const[x,y]=orbXY(e);ob={x:e.clientX,y:e.clientY,px:x,py:y,t:Date.now(),mv:false};NOX.touch(x,y,true);ob.h=setTimeout(()=>{if(ob&&!ob.mv){ob.long=true;buzz(18);radial()}},430)});
V.addEventListener('pointermove',e=>{if(!ob)return;const[x,y]=orbXY(e);if(Math.hypot(e.clientX-ob.x,e.clientY-ob.y)>9){ob.mv=true;clearTimeout(ob.h)}NOX.touch(x,y,true);NOX.drag((x-ob.px)*1.6,(y-ob.py)*1.6);ob.px=x;ob.py=y});
const obEnd=e=>{if(!ob)return;const o=ob;ob=null;clearTimeout(o.h);NOX.touch(o.px,o.py,false);if(e.type==='pointerup'&&!o.mv&&!o.long)quick()};V.addEventListener('pointerup',obEnd);V.addEventListener('pointercancel',obEnd);
$('#orbd').addEventListener('click',()=>quick());
function quick(){const S=statsA(),R=reserved(),up=upcoming(60,true).filter(x=>x.t!=='g')[0],cm=S.mon[CUR],g=goals(),el=$('#cap'),b=NOX.orb(),W=app.clientWidth;NOX.nudge(.35);buzz(8);
 el.innerHTML='<div class="cs"></div><div class="cb"><div class="cr"><span>Disponible</span><b class="num">'+f(S.solde-R.tot)+'</b></div>'+(R.tot?'<div class="cn2">'+f0(S.solde)+' de solde, '+f0(R.tot)+' réservés</div>':'')+'<div class="cr"><span>'+MO[CUR]+'</span><b class="num">'+sg(cm.r)+'</b></div><div class="cr"><span>Prochaine échéance</span><b>'+(up?esc(up.n)+' · '+dfmt(up.d):'aucune')+'</b></div><div class="cg">'+g.map(r=>'<div><small>'+r.n+(r.cap?' (plafond)':'')+'</small><div class="pb"><i style="width:'+Math.min(100,r.p*100)+'%;background:var(--'+GK[r.id][1]+')"></i></div><em>'+pct(r.p)+'</em></div>').join('')+'</div></div>';
 const c=el.querySelector('.cb'),oy=(b.y+b.r)*W;c.style.top=Math.max(NOX.docked?b.y*W+34:oy+12,60)+'px';el.classList.add('on');if(!RMO){const r=c.getBoundingClientRect(),a=app.getBoundingClientRect();c.style.transformOrigin=(b.x*W-(r.left-a.left))+'px '+(-10)+'px';c.animate([{transform:'scale(.24,.12)',opacity:0,borderRadius:'60px'},{opacity:1,offset:.35},{transform:'none',opacity:1}],{duration:480,easing:SPRING})}}
function radial(){const el=$('#cap'),b=NOX.orb(),W=app.clientWidth,side=NOX.comp==='side',cx=b.x*W,cy_=b.y*W,R=b.r*W+(side?52:58),A=side?[74,111,148,185,221]:[0,45,90,135,180],I=[['remove','Dépense','d'],['add','Gain','g'],['trending_up','Investir','i'],['donut_large','Objectifs','o'],['insights','Prévisions','p']];
 el.innerHTML='<div class="cs dk2"></div>'+I.map((k,i)=>{const a=A[i]*Math.PI/180,x=Math.max(38,Math.min(W-38,cx+Math.cos(a)*R)),y=cy_+Math.sin(a)*R;return '<button class="rb" data-rb="'+k[2]+'" style="left:'+(x-27)+'px;top:'+(y-27)+'px" data-dx="'+(cx-x)+'" data-dy="'+(cy_-y)+'"><i>'+ms(k[0])+'</i><span>'+k[1]+'</span></button>'}).join('');el.classList.add('on');
 if(!RMO)el.querySelectorAll('.rb').forEach((b2,i)=>b2.animate([{transform:'translate3d('+b2.dataset.dx+'px,'+b2.dataset.dy+'px,0) scale(.2)',opacity:0},{transform:'none',opacity:1}],{duration:460,delay:i*32,easing:SPRING,fill:'backwards'}))}
const capClose=()=>{const e=$('#cap');if(!e.classList.contains('on'))return false;capD=false;e.classList.remove('on');if(!RMO)e.querySelectorAll('.rb').forEach((b,i)=>b.animate([{transform:'none',opacity:1},{transform:'translate3d('+b.dataset.dx*.8+'px,'+b.dataset.dy*.8+'px,0) scale(.3)',opacity:0}],{duration:200,delay:i*12,fill:'forwards',easing:LIQ}));setTimeout(()=>{if(!e.classList.contains('on'))e.innerHTML=''},290);return true};
/* le relâcher qui suit l'ouverture ne doit pas refermer : il faut un nouvel appui sur la couche */
let capD=false;$('#cap').addEventListener('pointerdown',()=>capD=true);
$('#cap').addEventListener('click',e=>{if(!capD)return;capD=false;const b=e.target.closest('[data-rb]');if(b){const k=b.dataset.rb;capClose();if(k==='o')openRings();else if(k==='p')openForecast();else openForm(k,null,b);return}if(e.target.closest('.cs')||e.target.closest('.cb'))capClose()});

/* ——— formulaire : naît du bouton +, y retourne ——— */
const FM=$('#form');let fo=null,am='',ty='d',ci=4,pro_=0,fday=null,busyF=false,fAnim=null;
const frect=()=>{const a=app.getBoundingClientRect(),p=(fo&&fo.src&&fo.src.isConnected?fo.src:$('#plus')).getBoundingClientRect(),r=FM.getBoundingClientRect();return'inset('+Math.max(0,p.top-r.top).toFixed(1)+'px '+Math.max(0,r.right-p.right).toFixed(1)+'px '+Math.max(0,r.bottom-p.bottom).toFixed(1)+'px '+Math.max(0,p.left-r.left).toFixed(1)+'px round 33px)'};
function fmorph(open,dur,ease){const from=getComputedStyle(FM).clipPath,to=open?'inset(0px 0px 0px 0px round 34px)':frect();if(fAnim)fAnim.cancel();FM.style.clipPath=to;fAnim=FM.animate([{clipPath:from&&from!=='none'?from:frect()},{clipPath:to}],{duration:RMO?1:dur,easing:ease});return fAnim.finished}
const today0=()=>YEAR+'-'+pad(NOW.getMonth()+1)+'-'+pad(NOW.getDate());
const dayLab=()=>{const n=(D0()-new Date(fday+'T00:00'))/864e5;return n===0?'Aujourd’hui':n===1?'Hier':n===2?'Avant-hier':dfmt(new Date(fday+'T00:00'))};
function formHTML(){return '<div class="fh"><button data-f0="x" aria-label="Fermer">'+ms('close')+'</button><div class="fpp">'+segHTML('fpp',[['0','Perso'],['1','Pro']],String(pro_))+'</div></div>'+segHTML('fty',[['d','Dépense'],['g','Gain'],['i','Investir']],ty)+'<div class="fam" id="fam"><span class="num" id="famt"></span><span class="num eu0">€</span></div><div class="fcats" id="fcats"></div>'+
 '<div class="fex"><label class="fdate">'+ms('calendar_today')+'<span id="fdl"></span><input type="date" id="fdi" min="'+YEAR+'-01-01" max="'+today0()+'"></label><input id="fnote" placeholder="Note (facultatif)" maxlength="60" enterkeyhint="done" autocomplete="off"></div>'+
 '<div class="fkeys">'+['1','2','3','4','5','6','7','8','9',',','0','⌫'].map(k=>'<button data-n="'+k+'" aria-label="'+(k==='⌫'?'Effacer':k)+'">'+(k==='⌫'?ms('backspace'):k)+'</button>').join('')+'</div><button class="fok" id="fok"><span>Enregistrer</span><svg viewBox="0 0 24 24"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg></button>'}
function fcats(an){const c=$('#fcats');c.innerHTML=CAT[ty].map((k,i)=>'<button data-c="'+i+'" class="'+(i===ci?'on':'')+'">'+ms(k[0])+'<span>'+k[1]+'</span></button>').join('');if(an&&!RMO)[...c.children].forEach((b,i)=>b.animate([{opacity:0,transform:'translate3d(14px,0,0)'},{opacity:1,transform:'none'}],{duration:240,delay:i*22,easing:EASE,fill:'backwards'}));const o=c.querySelector('.on');if(o)c.scrollLeft=Math.max(0,o.offsetLeft-90)}
function famt(pop){const a=$('#famt');$('#fam').classList.toggle('zero',!am);a.innerHTML=am?[...am].map((c,i)=>'<span class="'+(pop&&i===am.length-1?'pop':'')+'">'+c+'</span>').join(''):'0'}
function openForm(t,pre,src){if(fo||busyF)return;if(SH.classList.contains('on'))closeSheet();ty=t||'d';ci=pre?pre.c:ty==='d'?4:0;pro_=pre?pre.pro:NX.scope==='pro'?1:NX.scope==='perso'?0:ty==='d'?0:1;am=pre?String(pre.v).replace('.',','):'';fday=today0();fo={src:null};
 FM.innerHTML='<div class="fin">'+formHTML()+'</div>';segInit(FM);FM.classList.add('on');app.classList.add('fopen');famt(false);fcats(false);$('#fdl').textContent=dayLab();$('#fdi').value=fday;if(pre&&pre.note)$('#fnote').value=pre.note;buzz(10);NOX.pause(false);
 FM.style.clipPath=frect();fmorph(true,520,SPRING.startsWith('linear')?LIQ:LIQ);const kids=[...FM.firstChild.children];if(!RMO)kids.forEach((k,i)=>k.animate([{opacity:0,transform:'translate3d(0,16px,0)'},{opacity:1,transform:'none'}],{duration:300,delay:110+i*26,easing:EASE,fill:'backwards'}))}
function closeForm(){if(!fo||fo.out)return;fo.out=true;document.activeElement&&document.activeElement.blur();app.classList.remove('fopen');const fi=FM.firstChild;if(!RMO)fi.animate([{opacity:1},{opacity:0}],{duration:150,fill:'forwards'});return fmorph(false,380,LIQ).then(()=>{FM.classList.remove('on');FM.innerHTML='';fo=null},()=>{})}
function fshake(){buzz(30);const a=$('#fam');if(!RMO)a.animate([0,-7,6,-4,3,0].map(x=>({transform:'translate3d('+x+'px,0,0)'})),{duration:320})}
function fkey(k){if(busyF)return;buzz(5);if(k==='⌫'){am=am.slice(0,-1);famt(false);return}if(k===','){if(am.includes(',')||!am)return fshake()}else if(am.includes(',')&&am.split(',')[1].length>=2)return fshake();if(am.length>=8)return fshake();am=(am==='0'&&k!==','?'':am)+k;famt(true)}
function fsave(){if(busyF||!fo||fo.out)return;const v=Math.round(parseFloat((am||'0').replace(',','.'))*100)/100;if(!(v>0))return fshake();busyF=true;const c=CAT[ty][ci],note=$('#fnote').value.trim(),d=fday.split('-'),t=ty,b0=goals(),s0=statsA().solde;
 const r=addRow({date:d[1]+'/'+d[2],pp:pro_?'Pro':'Perso',type:TYS[t],montant:v,note:note||c[1],cat:c[1]},true);buzz(18);$('#fok').classList.add('done');
 setTimeout(()=>{Promise.resolve(closeForm()).then(()=>{busyF=false});if(N&&N.pill)N.pill(JSON.stringify({type:t,cat:ci,text:PRIV?(t==='g'?'Gain ajouté':'Ajouté'):(t==='g'?'+':'−')+f(v),old:s0,new:statsA().solde,priv:PRIV}));setTimeout(()=>{render(false);react(t,b0);toast((t==='g'?'Gain':t==='i'?'Investissement':'Dépense')+' enregistré'+(t==='d'?'e':''),()=>undoAdd(r))},240)},RMO?0:360)}
/* une seule réaction à la fois : objectif atteint > plafond proche > opération */
function react(t,b0){const a=goals(),was=id=>b0.find(x=>x.id===id).p,is=id=>a.find(x=>x.id===id);let k={g:'gain',d:'dep',i:'inv'}[t],msg='';
 if(t==='i'&&was('i')<1&&is('i').p>=1){k='goal';msg='Objectif d’investissement atteint'}else if(t==='g'&&was('r')<1&&is('r').p>=1){k='goal';msg='Remboursement terminé'}
 else if(t==='d'){const c=is('d');if(c.p>=.9){k='near';msg=c.p>=1?'Plafond dépassé de '+f0(c.cur-c.max):'Il reste '+f0(c.max-c.cur)+' avant ton plafond'}}
 if(tab!=='home'||V.scrollTop<app.clientWidth*.5)setTimeout(()=>NOX.event(k),N&&N.pill?420:60);if(msg){const el=$('#note');el.textContent=msg;setTimeout(()=>el.classList.add('on'),700);setTimeout(()=>el.classList.remove('on'),4200)}}
function undoAdd(r){const p=ROWS.indexOf(r);if(p<0)return;if(SYNC.url){if(r.idx)PEND.push({action:'delete',idx:r.idx,expect:{date:r.date,montant:Number(amt(r.montant))}});else PEND=PEND.filter(x=>!(x.action==='add'&&x.uid===r.uid))}
 if(fl&&!r.idx&&SYNC.url){fl.then(()=>{if(r.idx){PEND.push({action:'delete',idx:r.idx,expect:{date:r.date,montant:Number(amt(r.montant))}});saveRows();flush().then(()=>setSync('ok'),()=>setSync('err'))}},()=>{})}ROWS.splice(p,1);commit();toast('Ajout annulé')}
FM.addEventListener('click',e=>{const b=e.target.closest('button');if(!b)return;const d=b.dataset;if(d.f0)closeForm();else if(d.n)fkey(d.n);else if(b.id==='fok')fsave();else if(d.c!==undefined){ci=+d.c;buzz(6);$('#fcats').querySelectorAll('button').forEach((x,i)=>x.classList.toggle('on',i===ci))}
 else{const s=b.closest('.seg');if(!s)return;segGo(s,[...s.querySelectorAll('button')].indexOf(b));buzz(6);if(s.dataset.seg==='fpp')pro_=+d.v;else if(ty!==d.v){ty=d.v;ci=ty==='d'?4:0;pro_=NX.scope&&NX.scope!=='all'?pro_:ty==='d'?0:1;segGo(FM.querySelector('[data-seg=fpp]'),pro_);fcats(true)}}});
FM.addEventListener('change',e=>{if(e.target.id==='fdi'&&e.target.value){fday=e.target.value;$('#fdl').textContent=dayLab()}});FM.addEventListener('focusin',e=>{if(e.target.id==='fnote')FM.classList.add('typing')});FM.addEventListener('focusout',()=>FM.classList.remove('typing'));
FM.addEventListener('keydown',e=>{if(e.key==='Enter'){e.preventDefault();e.target.blur()}});$('#fscr').addEventListener('click',()=>closeForm());
$('#plus').addEventListener('click',()=>{fo?closeForm():openForm('d')});

/* glisser une ligne pour supprimer */
let sw0=null,swiped=false;
V.addEventListener('pointerdown',e=>{const s=e.target.closest('.sw');if(!s)return;V.querySelectorAll('.sw.open').forEach(o=>{if(o!==s){o.classList.remove('open');o.querySelector('.cell').style.transform='';o.querySelector('.del').style.width=''}});sw0={s,x:e.clientX,y:e.clientY,dx:0,on:false,arm:false,w:s.offsetWidth,base:s.classList.contains('open')?-86:0}});
V.addEventListener('pointermove',e=>{if(!sw0)return;const dx=e.clientX-sw0.x,dy=e.clientY-sw0.y;if(!sw0.on){if(Math.abs(dx)>8&&Math.abs(dx)>Math.abs(dy)*1.2){sw0.on=true;sw0.s.classList.add('drag');try{V.setPointerCapture(e.pointerId)}catch(_){}}else if(Math.abs(dy)>10){sw0=null;return}else return}
 let x=sw0.base+dx;if(x>0)x=x/4;sw0.dx=x;const s=sw0.s;s.querySelector('.cell').style.transform='translate3d('+x+'px,0,0)';s.querySelector('.del').style.width=Math.max(86,-x)+'px';
 const arm=x<-sw0.w*.48;if(arm!==sw0.arm){sw0.arm=arm;s.classList.toggle('arm',arm);buzz(arm?14:5)}});
const swEnd=()=>{if(!sw0)return;const s=sw0.s,c=s.querySelector('.cell'),d=s.querySelector('.del');s.classList.remove('drag');if(sw0.on){swiped=true;setTimeout(()=>swiped=false,60);
 if(sw0.arm){c.style.transform='translate3d(-100%,0,0)';d.style.width='100%';const x=TXA.find(t=>t.k==s.dataset.k);
  setTimeout(()=>{s.style.height=s.offsetHeight+'px';s.style.transition='height .26s cubic-bezier(.32,.72,0,1),opacity .26s';requestAnimationFrame(()=>{s.style.height='0px';s.style.opacity='0'});setTimeout(()=>{if(x)delRow(x.ref)},260)},200)}
 else if(sw0.dx<-44){c.style.transform='translate3d(-86px,0,0)';d.style.width='';s.classList.add('open');buzz(6)}else{c.style.transform='';d.style.width='';s.classList.remove('open','arm')}}sw0=null};
V.addEventListener('pointerup',swEnd);V.addEventListener('pointercancel',swEnd);
/* tirer pour synchroniser */
let py=null;V.addEventListener('touchstart',e=>{py=V.scrollTop<=0?e.touches[0].clientY:null},{passive:true});
V.addEventListener('touchend',e=>{if(py!=null&&e.changedTouches[0].clientY-py>110&&SYNC.url){buzz(8);pull(false)}py=null},{passive:true});
/* dock */
const TABS=[['home','Résumé','<rect class="du" x="3.5" y="3.5" width="7.5" height="9" rx="2.6"/><rect x="13" y="3.5" width="7.5" height="5.5" rx="2.4"/><rect class="du" x="13" y="11.5" width="7.5" height="9" rx="2.6"/><rect x="3.5" y="15" width="7.5" height="5.5" rx="2.4"/>'],
 ['mois','Mois','<rect x="3.8" y="12" width="4.4" height="8.5" rx="2.2"/><rect class="du" x="9.8" y="3.5" width="4.4" height="17" rx="2.2"/><rect x="15.8" y="8" width="4.4" height="12.5" rx="2.2"/>'],
 ['mouv','Activité','<path class="du" d="M6.5 3.5h11A2 2 0 0 1 19.5 5.5v15l-2.4-1.4-2.5 1.4-2.6-1.4-2.6 1.4-2.5-1.4-2.4 1.4v-15a2 2 0 0 1 2-2z"/><path d="M8.6 8.5h6.8M8.6 12h6.8M8.6 15.5h4"/>'],
 ['postes','Catégories','<circle cx="12" cy="12" r="8.5"/><path class="du" d="M12 3.5a8.5 8.5 0 0 1 8.5 8.5H12z"/>']];
const bar=$('#bar'),blob=$('#blob');bar.insertAdjacentHTML('beforeend',TABS.map(t=>'<button class="tab" data-t="'+t[0]+'"><svg viewBox="0 0 24 24">'+t[2]+'</svg><span>'+t[1]+'</span></button>').join(''));
const TI=t=>TABS.findIndex(x=>x[0]===t);
let bx=0,navDir=0,barDrag=0;
function place(animate,s0){const b=bar.querySelector('[data-t="'+tab+'"]');bar.querySelectorAll('.tab').forEach(x=>x.classList.toggle('on',x===b));const x=b.offsetLeft-6;blob.style.width=b.offsetWidth+'px';
 if(animate&&blob.animate){blob.getAnimations().forEach(a=>a.cancel());const mid=(bx+x)/2;
  blob.animate(s0?[{transform:'translate3d('+bx+'px,0,0) scale('+s0+')'},{transform:'translate3d('+x+'px,0,0) scale(1,1)'}]:[{transform:'translate3d('+bx+'px,0,0) scale(1,1)'},{transform:'translate3d('+mid+'px,0,0) scale(1.14,.9)',offset:.4},{transform:'translate3d('+x+'px,0,0) scale(1,1)'}],{duration:s0?560:520,easing:SPRING})}
 blob.style.transform='translate3d('+x+'px,0,0)';bx=x}
function go(t,s0){if(t===tab&&!s0){render(false);V.scrollTo({top:0,behavior:'smooth'});return}navDir=Math.sign(TI(t)-TI(tab));const same=t===tab;tab=t;buzz(6);place(true,s0);if(!same)requestAnimationFrame(()=>{render(true)})}
bar.addEventListener('click',e=>{if(Date.now()-barDrag<350)return;const b=e.target.closest('.tab');if(!b)return;go(b.dataset.t)});
// glisser le doigt sur la barre : la loupe de verre suit le doigt et se pose sur l'onglet le plus proche
const tabAt=cx=>{let best=null,d=1e9;bar.querySelectorAll('.tab').forEach(b=>{const r=b.getBoundingClientRect(),m=Math.abs(cx-(r.left+r.width/2));if(m<d){d=m;best=b.dataset.t}});return best};
let bd=null;
bar.addEventListener('pointerdown',e=>{bd={x0:e.clientX,id:e.pointerId,r:bar.getBoundingClientRect(),on:false,cur:tab,lx:e.clientX,lt:performance.now(),v:0,sx:1.14,sy:1.1}});
bar.addEventListener('pointermove',e=>{if(!bd)return;if(!bd.on){if(Math.abs(e.clientX-bd.x0)<7)return;bd.on=true;try{bar.setPointerCapture(bd.id)}catch(_){}bar.classList.add('drag');blob.getAnimations().forEach(a=>a.cancel());buzz(4)}
 const bw=blob.offsetWidth,inner=bd.r.width-12;let x=e.clientX-bd.r.left-6-bw/2;const lo=-6,hi=inner-bw+6;if(x<lo)x=lo-(lo-x)*.25;if(x>hi)x=hi+(x-hi)*.25;
 const now=performance.now(),v=(e.clientX-bd.lx)/Math.max(now-bd.lt,8);bd.v=bd.v*.6+v*.4;bd.lx=e.clientX;bd.lt=now;const st=Math.min(Math.abs(bd.v)*.09,.16);bd.sx=1.14+st;bd.sy=1.1-st*.7;
 blob.style.transform='translate3d('+x.toFixed(1)+'px,0,0) scale('+bd.sx.toFixed(3)+','+bd.sy.toFixed(3)+')';bx=x;
 const t=tabAt(e.clientX);if(t!==bd.cur){bd.cur=t;buzz(3)}bar.querySelectorAll('.tab').forEach(b=>b.classList.toggle('hov',b.dataset.t===t))});
const bEnd=()=>{if(!bd)return;const d=bd;bd=null;if(!d.on)return;barDrag=Date.now();bar.classList.remove('drag');bar.querySelectorAll('.tab.hov').forEach(b=>b.classList.remove('hov'));
 go(d.cur,d.sx.toFixed(3)+','+d.sy.toFixed(3))};
bar.addEventListener('pointerup',bEnd);bar.addEventListener('pointercancel',bEnd);
/* Liquid Glass : vraie réfraction (carte de déplacement calculée pour chaque forme) */
const LG={ok:CSS.supports('backdrop-filter','url(#a)')||CSS.supports('-webkit-backdrop-filter','url(#a)'),k:{}};
// profil de verre « squircle » : la pente de la surface (donc la déviation de la lumière) est forte au ras du bord et s'éteint vite vers le centre
const lgSlope=x=>{x=Math.max(x,.04);return Math.pow(1-Math.pow(1-x,4),-.75)*Math.pow(1-x,3)},LGS0=lgSlope(.04);
function lgMap(w,h,r,bz,mag){const q=Math.min(2,window.devicePixelRatio||1),W=Math.max(2,Math.round(w*q)),H=Math.max(2,Math.round(h*q)),cv=document.createElement('canvas');cv.width=W;cv.height=H;const cx=cv.getContext('2d'),im=cx.createImageData(W,H),d=im.data;r=Math.min(r*q,W/2,H/2);bz*=q;
 for(let j=0;j<H;j++)for(let i=0;i<W;i++){const px=i+.5-W/2,py=j+.5-H/2,qx=Math.abs(px)-(W/2-r),qy=Math.abs(py)-(H/2-r),ox=Math.max(qx,0),oy=Math.max(qy,0),sd=Math.hypot(ox,oy)+Math.min(Math.max(qx,qy),0)-r,ins=-sd;
  let nx,ny;if(qx>0&&qy>0){const l=Math.hypot(ox,oy)||1;nx=ox/l;ny=oy/l}else if(qx>qy){nx=1;ny=0}else{nx=0;ny=1}nx*=px<0?-1:1;ny*=py<0?-1:1;
  let dx=0,dy=0;if(ins>=0){if(ins<bz){const m=lgSlope(ins/bz)/LGS0;dx=-nx*m;dy=-ny*m}if(mag){dx-=px/(W/2)*mag;dy-=py/(H/2)*mag}}
  const o=(j*W+i)*4;d[o]=Math.max(0,Math.min(255,128+dx*127));d[o+1]=Math.max(0,Math.min(255,128+dy*127));d[o+2]=128;d[o+3]=255}
 cx.putImageData(im,0,0);return cv.toDataURL()}
// trois passes de déviation légèrement différentes pour R, V et B : la dispersion colorée du vrai verre sur les bords
function lgFilter(id,w,h,r,bz,sc,mag){const key=[w|0,h|0,r,bz,sc,mag].join();if(LG.k[id]===key)return;LG.k[id]=key;let f=document.getElementById(id);
 const W=w|0,H=h|0,dm=(s,res)=>'<feDisplacementMap in="SourceGraphic" in2="m" scale="'+s+'" xChannelSelector="R" yChannelSelector="G" result="'+res+'"/>',cm=(i,res,v)=>'<feColorMatrix in="'+i+'" type="matrix" values="'+v+'" result="'+res+'"/>';
 const html='<filter id="'+id+'" x="0" y="0" width="'+W+'" height="'+H+'" filterUnits="userSpaceOnUse" primitiveUnits="userSpaceOnUse" color-interpolation-filters="sRGB"><feImage href="'+lgMap(w,h,r,bz,mag)+'" x="0" y="0" width="'+W+'" height="'+H+'" preserveAspectRatio="none" result="m"/>'+
  dm(sc,'dr')+cm('dr','cr','1 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 1 0')+dm(sc*.9,'dg')+cm('dg','cg','0 0 0 0 0 0 1 0 0 0 0 0 0 0 0 0 0 0 1 0')+dm(sc*.8,'db')+cm('db','cb','0 0 0 0 0 0 0 0 0 0 0 0 1 0 0 0 0 0 1 0')+
  '<feBlend in="cr" in2="cg" mode="screen" result="rg"/><feBlend in="rg" in2="cb" mode="screen"/></filter>';
 if(f)f.outerHTML=html;else LG.defs.insertAdjacentHTML('beforeend',html)}
// la lumière suit l'inclinaison du téléphone : les reflets du verre bougent comme sur iPhone
let lgA=0,lgT=0;window.addEventListener('deviceorientation',e=>{if(e.gamma==null)return;const a=Math.max(-40,Math.min(40,e.gamma*1.4+(e.beta!=null?(e.beta-45)*.4:0)));if(Math.abs(a-lgA)<2.5)return;lgA=a;if(!lgT)lgT=requestAnimationFrame(()=>{lgT=0;document.documentElement.style.setProperty('--la',lgA.toFixed(1)+'deg')})},{passive:true});
function lgSync(){if(!LG.ok)return;const b=bar.getBoundingClientRect(),t=bar.querySelector('.tab'),p=$('#plus');if(!b.width||!t)return;
 lgFilter('lgf-bar',b.width,b.height,b.height/2,22,44,0);lgFilter('lgf-plus',p.offsetWidth,p.offsetHeight,p.offsetWidth/2,24,40,.08);
 document.documentElement.classList.add('lg')}
if(LG.ok){document.body.insertAdjacentHTML('beforeend','<svg width="0" height="0" style="position:absolute;width:0;height:0;overflow:hidden" aria-hidden="true"><defs id="lgdefs"></defs></svg>');LG.defs=$('#lgdefs');
 requestAnimationFrame(()=>requestAnimationFrame(lgSync));if(window.ResizeObserver)new ResizeObserver(()=>lgSync()).observe(bar)}
// bulle : le bouton gonfle sous le doigt comme une goutte de verre
['#plus'].forEach(s=>{const el=$(s);if(!el)return;const on=()=>el.classList.add('press'),off=()=>el.classList.remove('press');el.addEventListener('pointerdown',on);['pointerup','pointercancel','pointerleave'].forEach(t=>el.addEventListener(t,off))});
bar.addEventListener('pointerdown',()=>bar.classList.add('touch'));['pointerup','pointercancel'].forEach(t=>bar.addEventListener(t,()=>bar.classList.remove('touch')));
/* feuille du bas générique */
const SH=$('#sheet'),PAN=SH.querySelector('.pan');
function openSheet(title,body,right,mount){PAN.querySelector('.hrow').innerHTML='<button data-sh="close">Fermer</button><b>'+title+'</b>'+(right||'<span style="width:52px"></span>');{const o=PAN.querySelector('.bd'),n=o.cloneNode(false);n.innerHTML=body;o.replaceWith(n)}PAN.style.transform='';SH.classList.add('on');buzz(6);if(mount)mount(PAN);chrome()}
function closeSheet(){SH.classList.remove('on');chrome();PAN.style.transform='';document.activeElement&&document.activeElement.blur&&document.activeElement.blur()}
SH.querySelector('.scr').addEventListener('click',closeSheet);
PAN.addEventListener('click',e=>{if(e.target.closest('[data-sh="close"]'))closeSheet()});
let dg=null;const HD=PAN.querySelector('.hd');
HD.addEventListener('pointerdown',e=>{if(e.target.closest('button'))return;dg={y:e.clientY,dy:0};PAN.style.transition='none';HD.setPointerCapture(e.pointerId)});
HD.addEventListener('pointermove',e=>{if(!dg)return;dg.dy=Math.max(0,e.clientY-dg.y);PAN.style.transform='translate3d(0,'+dg.dy+'px,0)'});
const dgEnd=()=>{if(!dg)return;PAN.style.transition='';if(dg.dy>110)closeSheet();else PAN.style.transform='';dg=null};HD.addEventListener('pointerup',dgEnd);HD.addEventListener('pointercancel',dgEnd);
function fcell(label,inner,cls){return '<div class="cell plain'+(cls?' '+cls:'')+'" style="min-height:48px"><span style="font-size:16px">'+label+'</span><div style="flex:1;display:flex;justify-content:flex-end;align-items:center">'+inner+'</div></div>'}
/* détail et modification d'un mouvement */
function openDetail(x){const r=x.ref;let t=x.t,c=x.c,pro=x.pro;const editable=canEdit();
 const isoDate=pad(x.m+1)+'-'+pad(x.d);
 const chipsHTML=()=>CAT[t].map((cc,i)=>'<button class="chip'+(i===c?' on':'')+'" data-c="'+i+'" >'+ms(cc[0])+cc[1]+'</button>').join('');
 const body='<div style="text-align:center;padding:6px 0 14px"><div class="ico" id="dico" style="width:56px;height:56px;border-radius:50%;margin:0 auto;'+icoS(CAT[t][c][2])+'">'+ms(CAT[t][c][0],'font-size:30px')+'</div><div id="dbig" style="font:500 40px Bodoni;margin-top:10px;color:'+(t==='g'?'var(--green)':'var(--ink)')+'">'+(t==='g'?'+':'−')+f(x.v)+'</div><div class="sub" style="font-size:14px">'+x.d+' '+MD[x.m]+' '+YEAR+(x.pro?' · Pro':' · Perso')+'</div></div>'+
 (editable?'':'<div class="grp" style="padding:12px 14px;font-size:14px;color:var(--ink2);margin-bottom:14px">Pour modifier depuis l’appli, mets à jour le script (Synchronisation → Copier le script, puis Déployer → Gérer les déploiements → Nouvelle version).</div>')+
 '<div class="grp">'+fcell('Montant','<input class="fld" id="dv" inputmode="decimal" value="'+String(x.v).replace('.',',')+'"'+(editable?'':' disabled')+'><span style="color:var(--ink2);margin-left:4px">€</span>')+
 fcell('Note','<input class="fld" id="dn" value="'+esc(x.n)+'" placeholder="Note"'+(editable?'':' disabled')+'>')+
 fcell('Date','<input class="fld" id="dd" type="date" value="'+YEAR+'-'+isoDate+'"'+(editable?'':' disabled')+'>')+'</div>'+
 '<div class="sh2"><span>Type</span></div>'+segHTML('dt',[['d','Dépense'],['g','Gain'],['i','Invest.']],t)+
 '<div style="margin-top:8px">'+segHTML('dp',[['0','Perso'],['1','Pro']],String(pro))+'</div>'+
 '<div class="sh2"><span>Catégorie</span></div><div class="grp"><div class="chips" id="dchips">'+chipsHTML()+'</div></div>'+
 (editable?'<button class="btn pri" id="dsave">Enregistrer</button><button class="btn dng" id="ddel">Supprimer le mouvement</button>':'');
 openSheet('Mouvement',body,'',P=>{
  const refresh=()=>{P.querySelector('#dchips').innerHTML=chipsHTML();const cc=CAT[t][c],ic=P.querySelector('#dico');ic.innerHTML=ms(cc[0],'font-size:30px')};
  P.querySelectorAll('[data-seg]').forEach(sgm=>sgm.addEventListener('click',e=>{if(!editable)return;const b=e.target.closest('button');if(!b)return;segGo(sgm,[...sgm.querySelectorAll('button')].indexOf(b));buzz(5);
   if(sgm.dataset.seg==='dt'){if(t!==b.dataset.v){t=b.dataset.v;c=0;refresh()}}else pro=+b.dataset.v}));
  P.querySelector('#dchips').addEventListener('click',e=>{if(!editable)return;const b=e.target.closest('[data-c]');if(!b)return;c=+b.dataset.c;buzz(5);refresh()});
  const sv=P.querySelector('#dsave');if(sv)sv.onclick=()=>{const v=amt(P.querySelector('#dv').value);if(!(v>0)){P.querySelector('#dv').focus();toast('Montant invalide');return}
   const dv=P.querySelector('#dd').value.split('-');const date=dv.length===3?dv[1]+'/'+dv[2]:r.date;
   const changedDate=date!==pad(x.m+1)+'/'+pad(x.d);
   editRow(r,{montant:v,note:P.querySelector('#dn').value.trim()||CAT[t][c][1],type:TYS[t],pp:pro?'Pro':'Perso',cat:CAT[t][c][1],date:changedDate?date:r.date});closeSheet();toast('Modifié')};
  const dl=P.querySelector('#ddel');if(dl)dl.onclick=()=>{closeSheet();setTimeout(()=>delRow(r),250)}})}
/* détail des objectifs (anneaux) */
function mbars(vals,col,caps){const n=vals.length,mx=Math.max(...vals,...(caps||[0]),1),step=300/n,bw=Math.min(16,step*.55);let h='<line x1="0" x2="300" y1="76.5" y2="76.5" style="stroke:var(--sep)"/>';
 vals.forEach((v,i)=>{const x=i*step+(step-bw)/2,hh=v/mx*68;h+='<rect x="'+x.toFixed(1)+'" y="'+(76-hh).toFixed(1)+'" width="'+bw.toFixed(1)+'" height="'+Math.max(hh,1).toFixed(1)+'" rx="3" style="fill:'+col+'" opacity="'+(i===n-1?1:.5)+'"/>';
  if(caps){const cy=76-caps[i]/mx*68;h+='<line x1="'+(x-3).toFixed(1)+'" x2="'+(x+bw+3).toFixed(1)+'" y1="'+cy.toFixed(1)+'" y2="'+cy.toFixed(1)+'" style="stroke:var(--ink)" stroke-width="1.6" stroke-linecap="round" opacity=".5"/>'}
  h+='<text x="'+(i*step+step/2).toFixed(1)+'" y="92" text-anchor="middle" font-size="9" font-family="Inter" font-weight="600" style="fill:'+(i===n-1?'var(--ink)':'var(--ink3)')+'">'+MS[i].charAt(0)+'</text>'});
 return '<svg viewBox="0 0 300 96" style="width:100%;height:auto;display:block;margin-top:14px">'+h+'</svg>'}
function gcard(col,k,cur,max,p,lines,extra){return '<div class="grp gc"><div style="display:flex;justify-content:space-between;align-items:center"><span class="gk" style="color:'+col+'">'+k+'</span><span class="gp" style="background:color-mix(in srgb,'+col+' 15%,transparent);color:'+col+'">'+pct(p)+'</span></div>'+
 '<div class="gv">'+f0(cur)+' <span>sur '+f0(max)+'</span></div><div class="pbar"><i style="width:0;background:'+col+'" data-w="'+Math.min(p,1)*100+'"></i></div>'+lines.map(l=>'<div class="gn">'+l+'</div>').join('')+(extra||'')+'</div>'}
function openRings(){const S=statsA(),RG=rembGain(),depMax=S.g*G.dep/100,invObj=S.g*G.inv/100,cm=S.mon[CUR];
 const R=[{c:'var(--r1)',p:depMax?S.d/depMax:0},{c:'var(--r2)',p:invObj?S.i/invObj:0},{c:'var(--r3)',p:G.remb?RG/G.remb:0}];
 const capM=cm.g*G.dep/100,needG=S.d/(G.dep/100)-S.g;
 const full=[CUR-3,CUR-2,CUR-1].filter(m=>m>=0),avg=full.length?full.reduce((a,m)=>a+S.mon[m].g,0)/full.length:0,rest=Math.max(G.remb-RG,0);
 let proj='';if(rest<=0)proj='Objectif atteint.';else if(avg>0){const n=Math.ceil(rest/avg),d=new Date(YEAR,CUR+n,1);proj='À ton rythme actuel ('+f0(avg)+' de gains par mois en moyenne sur '+full.length+' mois), tu y serais vers <b>'+MO[d.getMonth()].toLowerCase()+' '+d.getFullYear()+'</b>. C’est une estimation : elle bouge avec chaque gain.'}
 const since=TXA.filter(x=>x.t==='g'&&(x.m>G.from.m||(x.m===G.from.m&&x.d>=G.from.d))).reverse();
 const ti=S.mon.map(m=>m.i),topI=CAT.i.map((c,i)=>[sum(TXA.filter(x=>x.t==='i'&&x.c===i)),c[1]]).sort((a,b)=>b[0]-a[0])[0];
 const body='<div class="rhead"><div class="gbig" id="gb"></div><div class="rleg" id="gbl">'+goals().map(x=>'<button data-r="'+x.id+'"><b>'+pct(x.p)+'</b><small>'+x.n+(x.cap?' · plafond':'')+'</small></button>').join('')+'</div></div>'+
 gcard('var(--r1)','Dépenses',S.d,depMax,R[0].p,[
  S.d>depMax?'Tu dépasses la limite de <b>'+f0(S.d-depMax)+'</b>. Tes dépenses font '+Math.round(S.d/S.g*100)+' % de ce que tu as gagné.':'Il te reste <b>'+f0(depMax-S.d)+'</b> avant la limite de '+G.dep+' % de tes gains.',
  S.d>depMax?'Pour repasser sous '+G.dep+' %, il faudrait gagner encore <b>'+f0(needG)+'</b> sans rien dépenser.':'',
  'Ce mois-ci : '+f0(cm.d)+' dépensés pour '+f0(capM)+' autorisés.'].filter(Boolean),
  mbars(S.mon.map(m=>m.d),'var(--r1)',S.mon.map(m=>m.g*G.dep/100))+'<div class="gl">Barres : dépenses du mois · trait : '+G.dep+' % des gains du mois</div>')+
 gcard('var(--r2)','Investissements',S.i,invObj,R[1].p,[
  S.i>=invObj?'Objectif dépassé de <b>'+f0(S.i-invObj)+'</b>. Tu investis '+Math.round(S.i/S.g*100)+' % de tes gains.':'Il te manque <b>'+f0(invObj-S.i)+'</b> pour atteindre '+G.inv+' % de tes gains.',
  topI&&topI[0]>0?'Premier poste : '+topI[1]+' ('+f0(topI[0])+').':''].filter(Boolean),
  mbars(ti,'var(--r2)')+'<div class="gl">Investi chaque mois</div>')+
 gcard('var(--r3)','Remboursement',RG,G.remb,R[2].p,[
  'Compté depuis le '+G.from.d+' '+MD[G.from.m]+' · reste <b>'+f0(rest)+'</b>.',proj,rest>0?'Pour finir en 6 mois : environ '+f0(rest/6)+' de gains par mois.':''].filter(Boolean),
  '<div class="sh2" style="margin:18px 0 6px"><span>Gains comptés</span></div>'+(since.length?since.map(x=>row(x,false)).join(''):'<div class="gn" style="margin-top:0">Aucun gain depuis le '+G.from.d+' '+MD[G.from.m]+'. Le prochain comptera ici.</div>'))+
 '<button class="btn sec" id="rgo">Modifier les objectifs</button>';
 openSheet('Objectifs '+YEAR,body,'',P=>{const gb=P.querySelector('#gb'),GR=goals();ringBuild(gb,196,GR);{const o=Object.assign({},rp);for(const k in rp)delete rp[k];ringSet(gb,GR,true);Object.assign(rp,o)}let pk=null;P.querySelector('.rhead').onclick=e=>{const b=e.target.closest('[data-r]');if(!b)return;pk=pk===b.dataset.r?null:b.dataset.r;buzz(6);ringPick(gb,P.querySelector('#gbl'),pk)};requestAnimationFrame(()=>requestAnimationFrame(()=>P.querySelectorAll('.pbar i').forEach((b,j)=>{b.style.transitionDelay=(.2+j*.08)+'s';b.style.width=b.dataset.w+'%'})));
  P.querySelector('#rgo').onclick=()=>openGoals();
  P.querySelector('.bd').addEventListener('click',e=>{const k=e.target.closest('[data-k]');if(k){const x=TXA.find(t=>t.k==k.dataset.k);if(x)openDetail(x)}})})}
/* réglages : objectifs */
function openGoals(){const body='<div class="grp">'+
 fcell('<span style="color:var(--r1);font-weight:600">Dépenses max</span>','<div class="stepper" data-g="dep"><button data-d="-5">−</button><span>'+G.dep+' %</span><button data-d="5">+</button></div>')+
 fcell('<span style="color:var(--r2);font-weight:600">Investissements</span>','<div class="stepper" data-g="inv"><button data-d="-5">−</button><span>'+G.inv+' %</span><button data-d="5">+</button></div>')+
 fcell('<span style="color:var(--r3);font-weight:600">Remboursement</span>','<input class="fld" id="gremb" inputmode="numeric" value="'+G.remb+'"><span style="color:var(--ink2);margin-left:4px">€</span>')+fcell('Compté depuis','<span class="dim" id="gfrom">le '+G.from.d+' '+MD[G.from.m]+'</span>')+'</div>'+
 '<button class="btn sec" id="greset">Repartir de zéro aujourd’hui</button>'+
 '<div class="foot">Dépenses et investissements se comptent en pourcentage de tout ce que tu as gagné cette année. Le remboursement compte seulement ce que tu gagnes à partir de la date de départ.</div>';
 openSheet('Objectifs',body,'<button data-sh="close" style="font-weight:600">OK</button>',P=>{
  P.querySelectorAll('.stepper').forEach(s=>s.addEventListener('click',e=>{const b=e.target.closest('button');if(!b)return;const k=s.dataset.g;G[k]=Math.min(100,Math.max(5,G[k]+(+b.dataset.d)));s.querySelector('span').textContent=G[k]+' %';LS.set('sa-goals',G);buzz(5);render(false)}));
  P.querySelector('#greset').onclick=()=>{const d=new Date();G.from={m:d.getMonth(),d:d.getDate()};LS.set('sa-goals',G);P.querySelector('#gfrom').textContent='le '+G.from.d+' '+MD[G.from.m];buzz(12);render(false);toast('Compteur remis à zéro')};
  P.querySelector('#gremb').addEventListener('input',e=>{const v=parseInt(e.target.value.replace(/\D/g,''),10);if(v>0){G.remb=v;LS.set('sa-goals',G);render(false)}})})}
/* réglages : synchronisation */
const SCRIPT=k=>"// Suivi Argent v2 : lien entre le tableau et l'appli\nconst CLE = '"+k+"';\nconst ONGLET = 'Suivi argent (action quotidienne)';\n\nfunction doGet(e) {\n  if ((e.parameter.key || '') !== CLE) return json({ error: 'clé refusée' });\n  const v = feuille().getDataRange().getDisplayValues();\n  const rows = [];\n  for (let i = 1; i < v.length; i++) if (v[i][0] && v[i][3]) rows.push(v[i].slice(0, 6).concat([i + 1]));\n  return json({ v: 2, rows: rows });\n}\n\nfunction doPost(e) {\n  const b = JSON.parse(e.postData.contents);\n  if (b.key !== CLE) return json({ error: 'clé refusée' });\n  const sh = feuille(), lock = LockService.getScriptLock();\n  lock.waitLock(10000);\n  try {\n    const r = b.row;\n    const ligne = r ? [\"'\" + r.date, r.pp, r.type, Number(r.montant), r.note, r.cat || ''] : null;\n    if (b.action === 'add' || !b.action) { sh.appendRow(ligne); return json({ ok: true, idx: sh.getLastRow() }); }\n    const i = Number(b.idx);\n    if (!(i > 1)) return json({ error: 'ligne inconnue' });\n    const cur = sh.getRange(i, 1, 1, 6).getDisplayValues()[0];\n    if (b.expect && (cur[0] !== b.expect.date || Math.abs(nombre(cur[3]) - Number(b.expect.montant)) > 0.005)) return json({ error: 'ligne modifiée dans le tableau' });\n    if (b.action === 'update') { sh.getRange(i, 1, 1, 6).setValues([ligne]); return json({ ok: true }); }\n    if (b.action === 'delete') { sh.getRange(i, 1, 1, 6).clearContent(); return json({ ok: true }); }\n    return json({ error: 'action inconnue' });\n  } finally { lock.releaseLock(); }\n}\n\nfunction feuille() { return SpreadsheetApp.getActive().getSheetByName(ONGLET); }\nfunction nombre(s) { return Math.abs(parseFloat(String(s).replace(/\\s/g, '').replace(/[^0-9,.\\-]/g, '').replace(',', '.'))) || 0; }\nfunction json(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }\n";
function openSync(){const needUp=SYNC.url&&SYNC.v<2;
 const body=(needUp?'<div class="grp" style="padding:12px 14px;font-size:14px;line-height:1.45;margin-bottom:14px"><b style="color:var(--orange)">Nouvelle version du script.</b> Copie-le, colle-le à la place de l’ancien dans Apps Script, puis Déployer → Gérer les déploiements → crayon → Version : nouvelle version → Déployer. L’URL ne change pas.</div>':'')+
 '<div class="grp"><div class="cell plain"><div class="sq" style="background:'+(syncState==='ok'?'var(--green)':SYNC.url?'var(--orange)':'var(--ink3)')+'">'+ms(SYNC.url?'cloud_done':'cloud_off')+'</div><div style="flex:1"><div class="ttl">'+(SYNC.url?'Tableau connecté':'Pas encore connecté')+'</div><div class="sub" id="sst">'+ago()+'</div></div></div></div>'+
 '<div class="sh2"><span>Connexion</span></div><div class="grp">'+
 '<button class="cell" id="scopy" style="width:100%;text-align:left"><div class="sq" style="background:var(--blue)">'+ms('content_copy')+'</div><div class="ttl" style="flex:1">1. Copier le script</div>'+ms('chevron_right','','chev')+'</button>'+
 '<button class="cell" id="sopen" style="width:100%;text-align:left"><div class="sq" style="background:var(--green)">'+ms('table_chart')+'</div><div class="ttl" style="flex:1">2. Ouvrir mon tableau</div>'+ms('chevron_right','','chev')+'</button></div>'+
 '<div class="foot">Dans le tableau : Extensions → Apps Script, colle le script, enregistre. Puis Déployer → Nouveau déploiement → Application web, exécuter en tant que moi, accès : tout le monde. Copie l’URL.</div>'+
 '<div class="sh2"><span>3. URL de l’application web</span></div><div class="grp"><div class="cell plain"><input class="fld" id="surl" type="url" inputmode="url" autocomplete="off" style="text-align:left" placeholder="https://script.google.com/macros/s/…/exec" value="'+esc(SYNC.url||'')+'"></div></div>'+
 '<button class="btn pri" id="ssave">Tester et enregistrer</button>'+(SYNC.url?'<button class="btn sec" id="spull">Synchroniser maintenant</button><button class="btn dng" id="sclear">Déconnecter</button>':'');
 openSheet('Synchronisation',body,'',P=>{
  P.querySelector('#scopy').onclick=()=>{const t=SCRIPT(SYNC.key);if(N&&N.copy){N.copy(t);toast('Script copié')}else if(navigator.clipboard)navigator.clipboard.writeText(t).then(()=>toast('Script copié'),()=>toast('Copie impossible'))};
  P.querySelector('#sopen').onclick=()=>{if(N&&N.open)N.open(SHEET_URL);else location.href=SHEET_URL};
  P.querySelector('#ssave').onclick=async()=>{const u=P.querySelector('#surl').value.trim();if(!/^https:\/\/script\.google(usercontent)?\.com\//.test(u)){P.querySelector('#sst').textContent='Colle l’URL qui commence par https://script.google.com/macros/s/…';return}
   const wasLocal=!SYNC.url;SYNC.url=u;LS.set('sa-sync',SYNC);if(wasLocal){PEND=[];saveRows()}P.querySelector('#sst').textContent='Test en cours…';const ok=await pull(true);P.querySelector('#sst').textContent=ok?'Connecté : '+TXA.length+' lignes lues.':'Échec. Vérifie l’accès « Tout le monde », puis réessaie.';if(ok){toast('Tableau connecté'+(SYNC.v<2?' (script à mettre à jour)':''));setTimeout(closeSheet,700)}};
  const sp=P.querySelector('#spull');if(sp)sp.onclick=()=>{closeSheet();pull(false)};
  const sc=P.querySelector('#sclear');if(sc)sc.onclick=()=>{SYNC.url='';SYNC.at=0;SYNC.v=1;LS.set('sa-sync',SYNC);PEND=[];saveRows();setSync('off');closeSheet();render(false);toast('Déconnecté')}})}

/* ═════ NOX · feuilles et outils ═════ */
const cap1=s=>s.charAt(0).toUpperCase()+s.slice(1);
/* solde détaillé : quatre périodes, comparaison en pointillés */
function openSolde(){let rg='a',cmp=false,ch=null;
 const prev=()=>{if(RGD[rg]==null)return null;const L=RGD[rg],f1=TODAY-L,f0_=f1-L;if(f0_<0)return null;let run=0;const P=[];TX.forEach(x=>{const dx=doy(x.m,x.d),dv=x.t==='g'?x.v:-x.v;if(dx<f0_){run+=dv;return}if(dx>=f1)return;if(!P.length)P.push({x:f0_+L,v:run});run+=dv;P.push({x:dx+L,v:run})});if(!P.length)P.push({x:f1,v:run});P.push({x:TODAY,v:run});return P};
 const paint_=(P,an)=>{const from=rFrom(rg),S_=series(from),pv=cmp?prev():null,zero=rg==='a';let M=cgeo(S_,zero),C=null;if(pv){const all=S_.concat(pv),hi=Math.max(...all.map(p=>p.v)),lo=Math.min(...all.map(p=>p.v));const Y=v=>(1-(v-lo)/(hi-lo||1))*90+5;M=Object.assign({},M,{Y,hi,lo});M.d+='c';C=Object.assign({},cgeo(pv,false),{P:pv,Y,x0:M.x0,span:M.span})}
  const v1=S_[S_.length-1].v,dl=v1-S_[0].v;odo(P.querySelector('#sdv'),v1,{now:!an});P.querySelector('#sdd').innerHTML='<b>'+sg(dl)+'</b> '+RGL[rg];
  if(!ch)ch=new Chart(P.querySelector('#sdc'),{big:true,ticks,move:(p,day,X,Y)=>{odo(P.querySelector('#sdv'),p.v,{now:true});P.querySelector('#sdd').textContent=(p.x===day?plab(p):dlab(day));const c=P.querySelector('.capsule');c.textContent=dlab(day);c.classList.add('on');c.style.transform='translate3d('+Math.max(2,Math.min(ch.W-c.offsetWidth-2,X-c.offsetWidth/2))+'px,'+Math.max(-10,Y-44)+'px,0)'},end:()=>{P.querySelector('.capsule').classList.remove('on');odo(P.querySelector('#sdv'),v1,{dur:320});P.querySelector('#sdd').innerHTML='<b>'+sg(dl)+'</b> '+RGL[rg]}});
  ch.set(M,C,an);const cb=P.querySelector('#scmp'),can=RGD[rg]!=null&&TODAY-2*RGD[rg]>=0;cb.classList.toggle('on',cmp&&can);cb.disabled=!can;cb.lastChild.textContent=can?'Comparer à la période d’avant':'Comparaison : pas assez d’historique';P.querySelector('#sdr').innerHTML=info(from,S_)};
 const info=(from,P)=>{const L=TX.filter(x=>doy(x.m,x.d)>=from),hiP=P.reduce((a,p)=>p.v>a.v?p:a,P[0]),loP=P.reduce((a,p)=>p.v<a.v?p:a,P[0]),dt=p=>p.t?p.t.d+' '+MD[p.t.m]:p.today?'aujourd’hui':dlab(p.x),top=L.slice().sort((a,b)=>b.v-a.v).slice(0,4),m0=new Date(Date.UTC(YEAR,0,1+from)).getUTCMonth(),S=stats();let run=0;const ends=[];for(let m=0;m<=CUR;m++){TX.forEach(x=>{if(x.m===m)run+=x.t==='g'?x.v:-x.v});if(m>=m0)ends.push([m,run])}
  return '<div class="g2"><div class="tile"><small>Plus haut</small><b class="num">'+f0(hiP.v)+'</b><span>'+dt(hiP)+'</span></div><div class="tile"><small>Plus bas</small><b class="num">'+f0(loP.v)+'</b><span>'+dt(loP)+'</span></div><div class="tile"><small>Entrées</small><b class="num">+'+f0(sum(L,'g'))+'</b><span>'+L.filter(x=>x.t==='g').length+' gains</span></div><div class="tile"><small>Sorties</small><b class="num">−'+f0(sum(L,'d')+sum(L,'i'))+'</b><span>dépenses et invest.</span></div></div>'+
  (top.length?'<div class="sh2"><span>Plus gros mouvements</span></div><div class="grp">'+top.map(x=>row(x,false)).join('')+'</div>':'')+'<div class="sh2"><span>Solde en fin de mois</span></div><div class="grp">'+ends.slice().reverse().map(e=>'<div class="cell" data-gm="'+e[0]+'"><div style="flex:1"><div class="ttl">'+MO[e[0]]+(e[0]===CUR?' (en cours)':'')+'</div><div class="sub">'+sg(S.mon[e[0]].r)+' sur le mois</div></div><span class="val">'+f(e[1])+'</span>'+ms('chevron_right','','chev')+'</div>').join('')+'</div>'};
 openSheet('Solde',segHTML('sr',[['1','1 mois'],['3','3 mois'],['6','6 mois'],['a','Année']],rg)+'<div class="sdh"><div class="num sdv" id="sdv"></div><div class="sdd" id="sdd"></div></div><div class="grp sdg"><canvas id="sdc"></canvas><div class="capsule"></div></div><button class="cmpb" id="scmp"><i></i><span></span></button><div id="sdr"></div>','',P=>{requestAnimationFrame(()=>paint_(P,false));
  P.querySelector('[data-seg="sr"]').addEventListener('click',e=>{const b=e.target.closest('button');if(!b||b.dataset.v===rg)return;const s=b.parentNode;segGo(s,[...s.querySelectorAll('button')].indexOf(b));buzz(5);rg=b.dataset.v;paint_(P,true)});P.querySelector('#scmp').onclick=()=>{cmp=!cmp;buzz(5);paint_(P,true)};
  P.querySelector('.bd').onclick=e=>{const k=e.target.closest('[data-k]'),gm=e.target.closest('[data-gm]');if(k){const x=TXA.find(t=>t.k==k.dataset.k);if(x)openDetail(x)}else if(gm){closeSheet();selM=+gm.dataset.gm;setTimeout(()=>go('mois'),200)}}})}

/* solde disponible : solde réel moins ce qui est réservé */
function openAvail(){const draw=P=>{const S=statsA(),R=reserved();P.querySelector('.bd').innerHTML='<div class="rhead2"><small>Disponible</small><div class="num sdv">'+fb(S.solde-R.tot)+'</div><span>'+f(S.solde)+' de solde réel − '+f(R.tot)+' réservés</span></div>'+
 '<div class="sh2"><span>Argent mis de côté</span></div><div class="grp">'+(RES.length?RES.map((r,i)=>'<div class="cell plain"><div style="flex:1"><div class="ttl">'+esc(r.n)+'</div></div><span class="val">'+f(r.v)+'</span><button class="chevb" data-rx="'+i+'" aria-label="Retirer">'+ms('close','','chev')+'</button></div>').join(''):'<div class="empty">Rien de réservé</div>')+'</div>'+
 '<div class="grp addr"><input class="fld" id="rn" placeholder="Nom (vacances…)" maxlength="30" style="text-align:left"><input class="fld" id="rv" inputmode="decimal" placeholder="0 €"><button class="addb" id="radd" aria-label="Ajouter">'+ms('add')+'</button></div>'+
 '<div class="grp" style="margin-top:14px">'+tog('due','Réserver les échéances du mois',R.due?f(R.due)+' d’ici la fin du mois':'Aucune d’ici la fin du mois',NX.due!==false)+'</div><div class="foot">Réserver ne déplace pas d’argent et ne change rien dans ton tableau : c’est un calcul d’affichage.</div>'};
 openSheet('Solde disponible','','',P=>{draw(P);const bd=P.querySelector('.bd');bd.onclick=e=>{const x=e.target.closest('[data-rx]');if(x){RES.splice(+x.dataset.rx,1);LS.set('nox-res',RES);buzz(8);draw(P)}else if(e.target.closest('#radd')){const n=bd.querySelector('#rn').value.trim(),v=amt(bd.querySelector('#rv').value);if(!(v>0)){toast('Montant invalide');return}RES.push({n:n||'Réserve',v:Math.round(v*100)/100});LS.set('nox-res',RES);buzz(10);draw(P)}else if(e.target.closest('[data-tg]')){NX.due=NX.due===false;sv();buzz(6);draw(P)}}})}
const tog=(id,t,s,on)=>'<button class="cell plain tgl'+(on?' on':'')+'" data-tg="'+id+'" role="switch" aria-checked="'+!!on+'"><div style="flex:1;text-align:left"><div class="ttl">'+t+'</div>'+(s?'<div class="sub" style="white-space:normal">'+s+'</div>':'')+'</div><i class="sw_"></i></button>';

/* échéances et abonnements */
function openSubs(){const draw=P=>{const L=recurring(),ok=L.filter(x=>x.ok),q_=L.filter(x=>!x.ok),out=L.filter(x=>x.t!=='g'),m=out.reduce((a,x)=>a+x.v,0),once=PLAN.filter(p=>p.date&&p.date>=dkey(D0())).sort((a,b)=>a.date<b.date?-1:1);
 const line=(x,b)=>'<div class="cell plain"><div class="ico" style="'+icoS(x.t==='g'?'var(--gain)':'var(--r3)')+'">'+ms(x.t==='g'?'south_west':'autorenew')+'</div><div style="flex:1;min-width:0"><div class="ttl">'+esc(x.n)+'</div><div class="sub">'+(x.next?'prochaine : '+dfmt(x.next):dfmt(new Date(x.date+'T00:00')))+(x.man?'':x.cnt?' · vu '+x.cnt+' fois':'')+'</div></div><span class="val">'+(x.t==='g'?'+':'−')+f(x.v)+'</span>'+b+'</div>';
 P.querySelector('.bd').innerHTML='<div class="g2" style="margin-top:4px"><div class="tile"><small>Par mois</small><b class="num">'+f0(m)+'</b><span>sorties régulières</span></div><div class="tile"><small>Par an</small><b class="num">'+f0(m*12)+'</b><span>au même rythme</span></div></div>'+
 (q_.length?'<div class="sh2"><span>Repérés, à confirmer</span></div><div class="grp">'+q_.map(x=>line(x,'')+'<div class="yn"><button data-no="'+esc(x.k)+'">Pas récurrent</button><button class="y" data-ok="'+esc(x.k)+'">Confirmer</button></div>').join('')+'</div>':'')+
 '<div class="sh2"><span>Confirmés</span></div><div class="grp">'+(ok.length?ok.map(x=>line(x,'<button class="chevb" data-rm="'+esc(x.k)+'" aria-label="Retirer">'+ms('close','','chev')+'</button>')).join(''):'<div class="empty">Aucun pour l’instant</div>')+'</div>'+
 (once.length?'<div class="sh2"><span>Prévues une fois</span></div><div class="grp">'+once.map(x=>line(x,'<button class="chevb" data-rm="p'+x.id+'" aria-label="Retirer">'+ms('close','','chev')+'</button>')).join('')+'</div>':'')+
 '<div class="sh2"><span>Ajouter</span></div>'+segHTML('pt',[['d','Dépense'],['g','Gain']],'d')+'<div style="margin-top:8px">'+segHTML('pr',[['m','Chaque mois'],['o','Une fois']],'m')+'</div><div class="grp addr" style="margin-top:8px"><input class="fld" id="pn" placeholder="Nom" maxlength="30" style="text-align:left"><input class="fld" id="pv" inputmode="decimal" placeholder="0 €"></div><div class="grp addr" style="margin-top:8px"><input class="fld" type="date" id="pd" value="'+dkey(D0())+'" style="text-align:left"><button class="addb" id="padd" aria-label="Ajouter">'+ms('add')+'</button></div>'+
 (N&&N.remind?'<div class="grp" style="margin-top:14px">'+tog('rem','Me rappeler la veille','Une notification à 18 h, la veille de chaque échéance confirmée',NX.rem)+'</div>':'')};
 openSheet('Échéances','','',P=>{draw(P);const bd=P.querySelector('.bd');let pt='d',pr='m';const done=()=>{LS.set('nox-subs',SUB);LS.set('nox-plan',PLAN);reminders();buzz(8);draw(P);pt='d';pr='m';if(tab==='home')paintHome(false)};
  bd.onclick=e=>{const b=e.target.closest('button');if(!b)return;const d=b.dataset;if(d.ok){SUB[d.ok]={st:'ok'};done()}else if(d.no){SUB[d.no]={st:'no'};done()}else if(d.rm){if(d.rm[0]==='p'&&PLAN.some(p=>'p'+p.id===d.rm))PLAN=PLAN.filter(p=>'p'+p.id!==d.rm);else SUB[d.rm]={st:'no'};done()}
   else if(d.tg==='rem'){NX.rem=!NX.rem;sv();if(NX.rem&&N.askNotif)N.askNotif();reminders();buzz(6);draw(P)}else if(b.id==='padd'){const n=bd.querySelector('#pn').value.trim(),v=amt(bd.querySelector('#pv').value),dt=bd.querySelector('#pd').value;if(!n||!(v>0)||!dt){toast('Il manque le nom, le montant ou la date');return}PLAN.push(Object.assign({id:uid(),n,t:pt,v:Math.round(v*100)/100,pro:NX.scope==='pro'?1:0},pr==='m'?{day:+dt.slice(8)}:{date:dt}));done()}
   else{const s=b.closest('.seg');if(s){segGo(s,[...s.querySelectorAll('button')].indexOf(b));buzz(5);if(s.dataset.seg==='pt')pt=d.v;else pr=d.v}}}})}
function reminders(){if(!(N&&N.remind))return;const L=NX.rem?upcoming(62).filter(x=>x.t!=='g').map(x=>{const t=new Date(x.d);t.setDate(t.getDate()-1);t.setHours(18,0,0,0);return{at:+t,t:x.n+' demain',s:(PRIV?'Échéance prévue':'−'+f(x.v))+' le '+dfmt(x.d)}}).filter(x=>x.at>Date.now()).slice(0,24):[];N.remind(JSON.stringify(L))}

/* prévisions : toujours présentées comme des estimations */
let SCN=Object.assign({hab:true,cut:0,plus:0},LS.get('nox-scn',{}));
function forecast(n,o){const t0=D0(),S=statsA(),rec=new Set(recurring().map(r=>r.ref&&r.ref.k)),keys=new Set(recurring().filter(r=>!r.man).map(r=>r.k)),win=Math.min(90,Math.max(30,TODAY)),L=TXA.filter(x=>x.t!=='g'&&!x.start&&doy(x.m,x.d)>TODAY-win&&!keys.has(x.t+'|'+recKey(x.n)));
 const day=o.hab?sum(L)/win*(1+o.cut/100):0,U=upcoming(n,true),P=[{x:0,v:S.solde}];let v=S.solde,ui=0,inn=0,out=0;for(let i=1;i<=n;i++){const d=new Date(+t0+i*864e5+36e5*3);v-=day;out+=day;const g=o.plus/30.4;v+=g;inn+=g;while(ui<U.length&&U[ui].d<=d){const u=U[ui++];v+=u.t==='g'?u.v:-u.v;u.t==='g'?inn+=u.v:out+=u.v}P.push({x:i,v})}return{P,v,inn,out,day,U}}
function openForecast(){let hz=30,ch=null;const draw=(P,an)=>{const F=forecast(hz,SCN),B=forecast(hz,{hab:SCN.hab,cut:0,plus:0}),chg=SCN.cut||SCN.plus,all=F.P.concat(chg?B.P:[]),hi=Math.max(...all.map(p=>p.v)),lo=Math.min(...all.map(p=>p.v)),Y=v=>(1-(v-lo)/(hi-lo||1))*86+7,mk=p=>Object.assign(cgeo(p,false),{Y,hi,lo});const M=mk(F.P);M.d+=hz;
  odo(P.querySelector('#fv'),F.v,{now:!an});P.querySelector('#fs').textContent='dans '+hz+' jours, si tout suit son cours';if(!ch){ch=new Chart(P.querySelector('#fch'),{big:true,ticks:M=>{const o=[];for(let k=0;k<4;k++){const x=Math.round(hz*(k+.1)/4);o.push([x,x?dfmt(new Date(+D0()+x*864e5)):'auj.'])}return o},move:(p,day)=>{odo(P.querySelector('#fv'),F0.P[Math.min(day,F0.P.length-1)].v,{now:true});P.querySelector('#fs').textContent='estimé au '+dfmt(new Date(+D0()+day*864e5))},end:()=>draw(P,true)})}F0=F;ch.set(M,chg?mk(B.P):null,an);
  P.querySelector('#fi').innerHTML='<div class="g2"><div class="tile"><small>Entrées prévues</small><b class="num">+'+f0(F.inn)+'</b><span>gains réguliers et scénario</span></div><div class="tile"><small>Sorties prévues</small><b class="num">−'+f0(F.out)+'</b><span>'+(SCN.hab?f(F.day)+' par jour d’habitude':'échéances seulement')+'</span></div></div>'+
   (F.U.length?'<div class="sh2"><span>Prévu d’ici là</span></div><div class="grp">'+F.U.slice(0,8).map(u=>'<div class="cell plain"><div style="flex:1"><div class="ttl">'+esc(u.n)+'</div><div class="sub">'+dfmt(u.d)+(u.ok?'':' · à confirmer')+'</div></div><span class="val">'+(u.t==='g'?'+':'−')+f(u.v)+'</span></div>').join('')+'</div>':'');
  P.querySelector('#sc1').textContent=(SCN.cut>0?'+':'')+SCN.cut+' %';P.querySelector('#sc2').textContent=PRIV?HID:'+'+SCN.plus+' €/mois'};let F0=null;
 openSheet('Prévisions',segHTML('fh',[['7','7 jours'],['30','30 jours'],['90','90 jours']],'30')+'<div class="sdh"><span class="est">Estimation</span><div class="num sdv" id="fv"></div><div class="sdd" id="fs"></div></div><div class="grp sdg"><canvas id="fch"></canvas></div>'+
 '<div class="sh2"><span>Scénario</span><button id="s0">Remettre à zéro</button></div><div class="grp">'+tog('hab','Compter mes dépenses habituelles','Moyenne des 90 derniers jours, hors échéances',SCN.hab)+'<div class="cell plain sl"><div class="ttl">Dépenses</div><input type="range" id="r1" min="-50" max="50" step="5" value="'+SCN.cut+'"><b id="sc1"></b></div><div class="cell plain sl"><div class="ttl">Gains en plus</div><input type="range" id="r2" min="0" max="500" step="10" value="'+SCN.plus+'"><b id="sc2"></b></div></div><div id="fi"></div><div class="foot">Calcul à partir de ton solde réel. Les gains irréguliers ne sont pas devinés : ajoute-les dans Échéances ou dans le scénario.</div>','',P=>{requestAnimationFrame(()=>draw(P,false));const bd=P.querySelector('.bd'),sav=()=>LS.set('nox-scn',SCN);
  bd.onclick=e=>{const b=e.target.closest('button');if(!b)return;if(b.dataset.tg){SCN.hab=!SCN.hab;b.classList.toggle('on',SCN.hab);b.setAttribute('aria-checked',SCN.hab);sav();buzz(5);draw(P,true)}else if(b.id==='s0'){SCN={hab:true,cut:0,plus:0};sav();P.querySelector('#r1').value=0;P.querySelector('#r2').value=0;P.querySelector('[data-tg]').classList.add('on');draw(P,true)}else{const s=b.closest('.seg');if(s){segGo(s,[...s.querySelectorAll('button')].indexOf(b));buzz(5);hz=+b.dataset.v;draw(P,true)}}};
  P.querySelector('#r1').oninput=e=>{SCN.cut=+e.target.value;sav();draw(P,false)};P.querySelector('#r2').oninput=e=>{SCN.plus=+e.target.value;sav();draw(P,false)}})}

/* calendrier financier */
function openCal(){let y=NOW.getFullYear(),m=NOW.getMonth(),sel=NOW.getDate();const draw=P=>{const first=(new Date(y,m,1).getDay()+6)%7,n=new Date(y,m+1,0).getDate(),past=y===YEAR,by={},t0=D0();if(past)TX.forEach(x=>{if(x.m===m)(by[x.d]=by[x.d]||{t:[],u:[]}).t.push(x)});const far=Math.ceil((new Date(y,m,n)-t0)/864e5);if(far>=0)upcoming(far,true).forEach(u=>{if(u.d.getMonth()===m&&u.d.getFullYear()===y&&inScope(u))(by[u.d.getDate()]=by[u.d.getDate()]||{t:[],u:[]}).u.push(u)});
  let h='';for(let i=0;i<first;i++)h+='<i></i>';for(let d=1;d<=n;d++){const b=by[d],s=b?b.t.reduce((a,x)=>a+(x.t==='g'?x.v:-x.v),0):0;h+='<button data-d="'+d+'" class="'+(d===sel?'on':'')+(y===NOW.getFullYear()&&m===NOW.getMonth()&&d===NOW.getDate()?' td':'')+'"><b>'+d+'</b><span>'+(b&&b.t.length?'<i class="'+(s>=0?'g':'d')+'"></i>':'')+(b&&b.u.length?'<i class="u"></i>':'')+'</span></button>'}
  const b=by[sel];P.querySelector('.bd').innerHTML='<div class="calh"><button data-mv="-1" aria-label="Mois précédent">'+ms('chevron_left')+'</button><b class="num">'+MO[m]+' '+y+'</b><button data-mv="1" aria-label="Mois suivant">'+ms('chevron_right')+'</button></div><div class="grp cal"><div class="cald">'+['L','M','M','J','V','S','D'].map(x=>'<small>'+x+'</small>').join('')+'</div><div class="calg">'+h+'</div></div><div class="call"><span><i class="g"></i>jour positif</span><span><i class="d"></i>jour de sortie</span><span><i class="u"></i>échéance</span></div>'+
  '<div class="sh2"><span>'+sel+' '+MO[m].toLowerCase()+'</span></div><div class="grp">'+(b?b.t.map(x=>row(x,false)).join('')+b.u.map(u=>'<div class="cell plain"><div class="ico" style="'+icoS('var(--r3)')+'">'+ms('event')+'</div><div style="flex:1"><div class="ttl">'+esc(u.n)+'</div><div class="sub">Échéance prévue'+(u.ok?'':' · à confirmer')+'</div></div><span class="val">'+(u.t==='g'?'+':'−')+f(u.v)+'</span></div>').join(''):'<div class="empty">Rien ce jour-là</div>')+'</div>'};
 openSheet('Calendrier','','',P=>{draw(P);P.querySelector('.bd').onclick=e=>{const b=e.target.closest('[data-d],[data-mv],[data-k]');if(!b)return;if(b.dataset.k){const x=TXA.find(t=>t.k==b.dataset.k);if(x)openDetail(x);return}buzz(5);if(b.dataset.mv){const d=new Date(y,m+ +b.dataset.mv,1);if(d<new Date(YEAR,0,1)||d>addM(D0(),6,1))return;y=d.getFullYear();m=d.getMonth();sel=y===NOW.getFullYear()&&m===NOW.getMonth()?NOW.getDate():1}else sel=+b.dataset.d;draw(P);const g=P.querySelector('.calg');if(b.dataset.mv&&!RMO)g.animate([{opacity:0,transform:'translate3d('+b.dataset.mv*26+'px,0,0)'},{opacity:1,transform:'none'}],{duration:280,easing:EASE})}})}

/* bilan mensuel */
function openReport(m0){let m=m0;const draw=P=>{const S=stats(),x=S.mon[m],p=S.mon[m-1],T=TX.filter(t=>t.m===m&&!t.start),cats=['d','i','g'].map(t=>CAT[t].map((c,i)=>[sum(T.filter(q=>q.t===t&&q.c===i)),c,t]).filter(c=>c[0]>0).sort((a,b)=>b[0]-a[0])).flat().sort((a,b)=>b[0]-a[0]).slice(0,4),d=k=>p?'<em>'+sg(x[k]-p[k],1)+' vs '+MO[m-1].toLowerCase()+'</em>':'',bal=(()=>{let r=0;TX.forEach(t=>{if(t.m<=m)r+=t.t==='g'?t.v:-t.v});return r})();
  P.querySelector('.bd').innerHTML='<div class="calh"><button data-mv="-1" '+(m?'':'disabled')+' aria-label="Mois précédent">'+ms('chevron_left')+'</button><b class="num">'+MO[m]+'</b><button data-mv="1" '+(m<CUR?'':'disabled')+' aria-label="Mois suivant">'+ms('chevron_right')+'</button></div><div class="rhead2"><small>Résultat</small><div class="num sdv">'+sg(x.r)+'</div><span>'+(p?(x.r>=p.r?'Mieux':'Moins')+' que '+MO[m-1].toLowerCase()+' de '+f0(Math.abs(x.r-p.r)):'Premier mois de l’année')+(m===CUR?' · mois en cours':'')+'</span></div>'+
  '<div class="g2"><div class="tile"><small>Revenus</small><b class="num">'+f0(x.g)+'</b>'+d('g')+'</div><div class="tile"><small>Dépenses</small><b class="num">'+f0(x.d)+'</b>'+d('d')+'</div><div class="tile"><small>Investissements</small><b class="num">'+f0(x.i)+'</b>'+d('i')+'</div><div class="tile"><small>Solde fin de mois</small><b class="num">'+f0(bal)+'</b><em>'+(NX.scope&&NX.scope!=='all'?'périmètre '+cap1(NX.scope):'tout compris')+'</em></div></div>'+
  (cats.length?'<div class="sh2"><span>Où est passé l’argent</span></div><div class="grp">'+cats.map(c=>'<div class="cell plain"><div class="ico" style="'+icoS('var(--r2)')+'">'+ms(c[1][0])+'</div><div style="flex:1;min-width:0"><div class="ttl">'+c[1][1]+'</div><div class="pb"><i style="width:'+c[0]/cats[0][0]*100+'%;background:var(--r2)"></i></div></div><span class="val">'+(c[2]==='g'?'+':'−')+f(c[0])+'</span></div>').join('')+'</div>':'')+
  '<div class="sh2"><span>Objectifs '+YEAR+', à ce jour</span></div><div class="grp">'+goals().map(g=>'<div class="cell plain"><div style="flex:1"><div class="ttl">'+g.n+'</div><div class="sub">'+f0(g.cur)+(g.cap?' sur un plafond de ':' sur ')+f0(g.max)+'</div></div><b class="num" style="font-size:20px">'+pct(g.p)+'</b></div>').join('')+'</div>'};
 openSheet('Bilan mensuel','','',P=>{draw(P);P.querySelector('.bd').onclick=e=>{const b=e.target.closest('[data-mv]');if(!b||b.disabled)return;m=Math.max(0,Math.min(CUR,m+ +b.dataset.mv));buzz(5);draw(P);if(!RMO)P.querySelector('.bd').animate([{opacity:.3,transform:'translate3d('+b.dataset.mv*20+'px,0,0)'},{opacity:1,transform:'none'}],{duration:260,easing:EASE})}})}

/* réglages */
const mini=k=>{const S=NOX_SCENES[k],g={minuit:['#030B14','#0A2234','#02080F'],horizon:['#04172F','#2C69A8','#02132A'],aurore:['#061B36','#6B97C2','#F6F9FD']}[k],c=k==='horizon';return '<div class="mini '+k+'" style="background:linear-gradient('+g[0]+','+g[1]+' 52%,'+g[2]+' 66%)"><div class="mm" style="-webkit-mask-image:linear-gradient(transparent,#000 34%,#000 74%,transparent);background-image:url('+S.rgb+')"></div><div class="ms_ '+(c?'c':'')+'"></div><div class="mn num'+(c?' c':'')+'">'+NOXN+'</div><div class="mp"></div></div>'};const NOXN='Nox';
function openSet(){const draw=P=>{const w=NOX.wx_,s=NOX.sun(),h=d=>d?pad(d.getHours())+':'+pad(d.getMinutes()):'—',mo={0:'Minuit',1:'Horizon',2:'Aurore'}[Math.round(NOX.cy)];const st=P.querySelector('.bd').scrollTop;
 P.querySelector('.bd').innerHTML='<div class="sh2" style="margin-top:6px"><span>Atmosphère</span></div><div class="themes">'+[['minuit','Minuit'],['horizon','Horizon'],['aurore','Aurore']].map(t=>'<button data-th="'+t[0]+'" class="'+(NX.theme===t[0]?'on':'')+'">'+mini(t[0])+'<span>'+t[1]+'</span></button>').join('')+'</div>'+
 '<div class="grp" style="margin-top:12px">'+tog('auto','Suivre le soleil','Lever '+h(s.up)+' · coucher '+h(s.dn)+' à '+esc(NX.city.n)+' · en ce moment : '+mo,NX.theme==='auto')+tog('wx','Météo réelle',NX.wx?(w?w.l+', '+w.t+' °C · relevé à '+h(new Date(w.at)):'Pas encore reçue'):'Coupée',NX.wx)+
 '<div class="cell plain addr2"><div class="ttl">Ville</div><input class="fld" id="cty" placeholder="'+esc(NX.city.n)+'" autocomplete="off" enterkeyhint="search"></div><div id="ctl"></div></div><div class="foot">Ta position n’est jamais demandée. Météo : Open-Meteo.com, relevée au plus toutes les 45 minutes.</div>'+
 '<div class="sh2"><span>Fluidité</span></div>'+segHTML('ql',[['eco','Économique'],['bal','Équilibré'],['max','Maximal']],NX.q)+'<div class="foot">'+{eco:'1 500 particules, 20 images par seconde au repos.',bal:'3 200 particules, 30 images par seconde au repos, plus dès que tu touches.',max:'5 000 particules et définition maximale. Consomme plus de batterie.'}[NX.q]+'</div>'+
 '<div class="sh2"><span>Général</span></div><div class="grp">'+tog('priv','Mode confidentialité','Masque tous les montants',PRIV)+'<button class="cell" data-op="goals"><div class="ico" style="'+icoS('var(--r2)')+'">'+ms('donut_large')+'</div><div class="ttl" style="flex:1;text-align:left">Objectifs</div>'+ms('chevron_right','','chev')+'</button><button class="cell" data-op="subs"><div class="ico" style="'+icoS('var(--r2)')+'">'+ms('event_repeat')+'</div><div class="ttl" style="flex:1;text-align:left">Échéances et rappels</div>'+ms('chevron_right','','chev')+'</button><button class="cell" data-op="sync"><div class="ico" style="'+icoS('var(--r2)')+'">'+ms('cloud_sync')+'</div><div style="flex:1;text-align:left"><div class="ttl">Synchronisation</div><div class="sub">'+ago()+'</div></div>'+ms('chevron_right','','chev')+'</button></div>'+
 '<div class="sh2"><span>Widget Objectif</span></div>'+segHTML('wg',[['d','Dépenses'],['i','Investi'],['r','Remboursé']],NX.wg||'i')+(N&&N.pin?'<div class="tools t3" style="margin-top:10px">'+[['account_balance_wallet','Solde','s'],['donut_large','Objectif','o'],['add_circle','Ajout rapide','a']].map(t=>'<button data-pin="'+t[2]+'">'+ms(t[0])+'<span>'+t[1]+'</span></button>').join('')+'</div><div class="foot">Touche un widget pour le poser sur ton écran d’accueil.</div>':'');P.querySelector('.bd').scrollTop=st};
 openSheet('Réglages','','',P=>{draw(P);const bd=P.querySelector('.bd');let tm;bd.oninput=e=>{if(e.target.id!=='cty')return;clearTimeout(tm);const v=e.target.value.trim(),l=bd.querySelector('#ctl');if(v.length<2){l.innerHTML='';return}tm=setTimeout(async()=>{try{const L=await NOX.cities(v);if(!l.isConnected)return;l._L=L;l.innerHTML=L.length?L.map((c,i)=>'<button class="cell plain" data-ci="'+i+'"><div style="flex:1;text-align:left"><div class="ttl">'+esc(c.n)+'</div><div class="sub">'+esc(c.s)+'</div></div></button>').join(''):'<div class="empty" style="padding:14px">Aucune ville trouvée</div>'}catch(_){l.innerHTML='<div class="empty" style="padding:14px">Recherche impossible hors connexion</div>'}},350)};
  bd.onclick=e=>{const b=e.target.closest('button');if(!b)return;const d=b.dataset;buzz(6);if(d.th){NOX.theme(d.th);draw(P);seeSky()}else if(d.ci!==undefined){const c=bd.querySelector('#ctl')._L[+d.ci];NOX.city({n:c.n,lat:c.lat,lon:c.lon});document.activeElement.blur();draw(P);setTimeout(()=>{if(bd.querySelector('.themes'))draw(P)},2500)}
   else if(d.tg==='auto'){NOX.theme(NX.theme==='auto'?['minuit','horizon','aurore'][Math.max(0,Math.min(2,Math.round(NOX.cy)))]:'auto');draw(P);seeSky()}else if(d.tg==='wx'){NOX.wx(!NX.wx);draw(P)}else if(d.tg==='priv')setPriv(!PRIV);else if(d.op)({goals:openGoals,subs:openSubs,sync:openSync})[d.op]();else if(d.pin)N.pin(d.pin);
   else{const s=b.closest('.seg');if(!s)return;segGo(s,[...s.querySelectorAll('button')].indexOf(b));if(s.dataset.seg==='ql'){NOX.quality(d.v);setTimeout(()=>draw(P),300)}else{NX.wg=d.v;sv();lastW='';pushWidget()}}}})}
function seeSky(){if(tab==='home')V.scrollTop=0;chrome()}

/* ——— changement de composition : la sphère glisse, le solde la suit ——— */
function setComp(c){const el=()=>[...document.querySelectorAll('#bal>*')];const ch=()=>{app.classList.toggle('center',c==='center');fitBal()};if($('#bal')&&tab==='home')flip(el,ch,720);else ch();if(HC)requestAnimationFrame(()=>HC.draw())}
function setPaper(p){document.documentElement.classList.toggle('paper',!!p);barsL=null;chrome()}

/* ——— pont avec Android ——— */
window.setInsets=(top,bot)=>{const r=document.documentElement.style;r.setProperty('--top',top+'px');r.setProperty('--bot',bot+'px');NOX.inset(top);place(false);if(HC)HC.draw()};
window.setTheme=()=>{};
window.openAdd=t=>{if(tab!=='home')go('home');openForm(t||'d')};window.goHome=()=>{closeSheet();if(tab!=='home')go('home')};
window.goTo=k=>{goHome();setTimeout(k==='rings'?openRings:openSubs,260)};
window.nativeAdd=e=>{const t=e.type,c=CAT[t][e.cat]||CAT[t][0],d=new Date(Date.now()-(e.dayOff||0)*864e5),v=Math.round(e.amount*100)/100,s0=statsA().solde,ns=t==='g'?s0+v:s0-v,b0=goals();setTimeout(()=>{const r=addRow({date:pad(d.getMonth()+1)+'/'+pad(d.getDate()),pp:e.pro?'Pro':'Perso',type:TYS[t],montant:v,note:e.note||c[1],cat:c[1]});react(t,b0);toast('Enregistré',()=>undoAdd(r))},620);return{old:s0,new:ns}};
window.widgetPriv=v=>{if(v!==PRIV)setPriv(v)};
window.onBack=()=>{if($('#ctx').classList.contains('on')){ctxClose();return true}if(capClose())return true;if(fo){closeForm();return true}if(SH.classList.contains('on')){closeSheet();return true}if(V.querySelector('.sw.open')){V.querySelectorAll('.sw.open').forEach(o=>{o.classList.remove('open');o.querySelector('.cell').style.transform=''});return true}if(tab!=='home'){go('home');return true}if(V.scrollTop>40){V.scrollTo({top:0,behavior:'smooth'});return true}return false};
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&SYNC.url&&Date.now()-SYNC.at>60000)pull(true)});
document.addEventListener('contextmenu',e=>{if(!e.target.closest('input'))e.preventDefault()});
addEventListener('resize',()=>{place(false);fitBal();if(HC)HC.draw()});
/* ——— démarrage ——— */
$('#eye').innerHTML=ms(PRIV?'visibility_off':'visibility');$('#scl').textContent={all:'Tout',perso:'Perso',pro:'Pro'}[NX.scope||'all'];
NOX.start({http:u=>http('GET',u),comp:setComp,paper:setPaper});pal();render(true);requestAnimationFrame(()=>place(false));
document.fonts&&document.fonts.ready.then(()=>{place(false);fitBal();if(HC)HC.draw()});
try{document.fonts.load('24px "Material Symbols Rounded"','home').then(fs=>{if(fs.length)document.documentElement.classList.add('fi')}).catch(()=>{})}catch(e){}
{const s=$('#boot');if(s){if(RMO)s.remove();else setTimeout(()=>s.remove(),1000)}}
setTimeout(reminders,3000);if(SYNC.url)setTimeout(()=>pull(true),600);

}
