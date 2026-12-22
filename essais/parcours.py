"""Parcours automatique sur émulateur : touche l'appli comme un doigt, garde des captures et le journal des plantages."""
import subprocess as sp, time, re, os, datetime, json
O='out'; os.makedirs(O,exist_ok=True); P='com.anto.carnet'
log=open(O+'/journal.txt','w')
def say(*a): print(*a,flush=True); print(*a,file=log,flush=True)
def sh(c,t=60): return sp.run('adb '+c,shell=True,capture_output=True,text=True,timeout=t).stdout
D=2.8125
def shot(n): sp.run(f'adb exec-out screencap -p > {O}/{n}.png && ffmpeg -loglevel error -y -i {O}/{n}.png -vf scale=540:-1 -q:v 4 {O}/{n}.jpg && rm {O}/{n}.png',shell=True)
def tap(x,y,w=.6): sh(f'shell input tap {int(x)} {int(y)}'); time.sleep(w)
def hold(x,y,ms,w=.6): sh(f'shell input swipe {int(x)} {int(y)} {int(x)} {int(y)} {ms}'); time.sleep(w)
def swipe(a,b,c,d,ms=250,w=.7): sh(f'shell input swipe {a} {b} {c} {d} {ms}'); time.sleep(w)
def dump():
    sh('shell uiautomator dump /sdcard/u.xml'); return sh('shell cat /sdcard/u.xml')
def nodes(x):
    for n in re.findall(r'<node [^>]*>',x):
        t=re.search(r' text="([^"]*)"',n)[1]; d=re.search(r'content-desc="([^"]*)"',n)[1]; a=list(map(int,re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"',n).groups()))
        if t or d: yield t,d,((a[0]+a[2])/2,(a[1]+a[3])/2)
def find(t,x=None):
    """texte exact d'abord, puis début, puis contenu"""
    x=x or dump(); l=list(nodes(x)); k=t.lower()
    for f in (lambda v:v.lower()==k,lambda v:v.lower().startswith(k),lambda v:k in v.lower()):
        for a,b,c in l:
            if f(a) or f(b): return c
def go(t,w=.7):
    p=find(t)
    if not p: say('INTROUVABLE',t); return False
    tap(*p,w); return True
def film(n,sec,act,frames,fps=30):
    """filme pendant une action et garde quelques images en planche"""
    r=sp.Popen(f'adb shell screenrecord --size 720x1560 --bit-rate 12000000 --time-limit {sec} /sdcard/{n}.mp4',shell=True); time.sleep(1.2); act(); r.wait(); time.sleep(.6)
    sh(f'pull /sdcard/{n}.mp4 {O}/{n}.mp4')
    sp.run(f'ffmpeg -loglevel error -y -i {O}/{n}.mp4 -vf "{frames}" -frames:v 1 -q:v 3 {O}/film_{n}.jpg',shell=True)
def crash(): 
    c=sh('logcat -d -b crash'); 
    if c.strip(): open(O+'/crash.txt','w').write(c[-9000:]); say('PLANTAGE'); return True
def alive(k):
    ok=bool(sh(f'shell pidof {P}').strip()); say(('ok  ' if ok and not crash() else 'KO  ')+k); return ok

say(sh('shell wm size 1080x2340'),sh('shell wm size')); sh('shell wm density 450'); time.sleep(3); sh('shell settings put global hide_error_dialogs 1'); sh('shell settings put secure immersive_mode_confirmations confirmed'); time.sleep(15); sh('logcat -c'); sh('logcat -b crash -c')
now=datetime.datetime.now(); 
sh('shell settings put system time_12_24 24')
say(sh('install -r app/build/outputs/apk/debug/app-debug.apk',180))
for p in ('READ_CALENDAR','POST_NOTIFICATIONS'): sh(f'shell pm grant {P} android.permission.{p}')
sh(f'shell appops set {P} SYSTEM_ALERT_WINDOW allow')
sh(f'shell am start -W -n {P}/.MainActivity'); time.sleep(5)
say(sh(f'shell am start -W -n {P}/.MainActivity'))
shot('01_accueil'); alive('lancement')
W,H=1080,2340
x=dump(); open(O+'/ui.xml','w').write(x)
nt=find('Tâches',x); n0=[find('Aujourd’hui',x)]
# onglets : positions fixes
def tab(i): 
    q=find(['Aujourd','Notes','Tâches'][i]) ; return q
row=[m for m in re.finditer(r'<node [^>]*>',x) if 'Notes' in m[0] or 'Aujourd' in m[0] or 'Tâches' in m[0]]
def bounds(s): return list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s).groups()))
bot=sorted([bounds(m[0]) for m in row if bounds(m[0])[1]>1900 and 'content-desc=""' not in m[0]])
say('onglets',bot)
T=[((b[0]+b[2])/2,(b[1]+b[3])/2) for b in bot][:3]
F=find('Ajouter',x); say('plus',F)
grid='select=not(mod(n\\,2)),crop=720:300:0:1260,scale=480:-1,tile=2x14'
def quick():
    tap(*T[1],.0); time.sleep(.9); tap(*T[2],0); time.sleep(.9); tap(*T[0],0)
film('nav',5,quick,grid)
for k in range(10): tap(*T[k%3],0)
time.sleep(.6); shot('02_apres_10'); alive('dix changements d’onglet')
tap(*T[1],.05); tap(*T[0],.7); alive('inversion')
sh(f'shell input swipe {int(T[0][0])} {int(T[0][1])} {int(T[2][0])} {int(T[2][1])} 500'); time.sleep(.8); shot('03_glisse_taches'); alive('glisser sur la barre')
tap(*T[0],.8)
# menu +
tap(*F,.7); shot('04_menu_plus'); tap(540,700,.6)
# minuteur
swipe(540,1700,540,500,400,1); shot('05_defile')
for _ in range(4):
    if (find('Démarrer') or (0,9999))[1]<1850: break
    swipe(540,1500,540,1000,400,.8)

q=find('Démarrer'); say('démarrer',q)
if q:
    tap(*q,1.2); shot('06_minuteur')
    def sw():
        go('Chronomètre',.0); time.sleep(.6)
    c=find('Chronomètre'); m=find('Minuteur')
    if c:
        film('chrono',5,lambda:(tap(*c,1.0),tap(*m,.9)),'select=not(mod(n\\,2)),scale=300:-1,crop=300:330:0:200,tile=5x6')
        tap(*c,.8); shot('07_chrono_arret'); go('Démarrer',1.3); shot('08_deux_compteurs')
alive('compteurs')
# île
isl=find('Île Carnet'); say('île',isl)
if isl:
    film('ile',5,lambda:(tap(*isl,1.1),tap(300,2000,.9)),'select=not(mod(n\\,2)),scale=300:-1,crop=300:330:0:0,tile=5x6')
    tap(*isl,1.2); shot('09_panneau'); tap(300,2000,.8)
    for _ in range(4): tap(*isl,0); tap(300,2000,0)
    time.sleep(1.2)
    if find('En cours'): tap(300,2000,1)
    shot('10_ile_apres'); alive('ouvrir/fermer vite')
# note avec minuteur
tap(*T[1],.9); shot('11_notes')
n=find('Corps purs')
if n:
    film('note',5,lambda:(tap(*n,1.2),sh('shell input keyevent 4'),time.sleep(.8)),'select=not(mod(n\\,2)),scale=240:-1,tile=8x4')
    tap(*n,1.2); shot('12_note'); 
    b=find('Écris ici') or (540,1500)
    tap(540,1500,1.2); sh('shell input text " test"'); time.sleep(1.2); shot('13_note_clavier'); sh('shell input keyevent 4'); time.sleep(.6); go('Retour',1.0); shot('14_note_fermee')
    n=find('Corps purs') or n
    hold(n[0],n[1],700,.8); shot('15_menu_note'); tap(1000,1500,.8)
alive('notes')
go('Sport',.25); shot('16a_filtre'); time.sleep(.6); go('Toutes',.6)
swipe(540,1700,540,700,300,.8); shot('16_notes_defile')
# tâches
tap(*T[2],.9); shot('17_taches')
# rappel réel : tâche dans la minute, pendant le chrono
dev=sh('shell date +%H:%M:%S').strip(); say('heure',dev)
h,mi,s=map(int,dev.split(':')); 
if s>35: time.sleep(62-s); h,mi,s=map(int,sh('shell date +%H:%M:%S').strip().split(':'))
z=(h*60+mi+1)%1440; at=f'{z//60}h{z%60:02d}'
tap(540,540,.9); sh(f"shell input text 'Appeler%s{at}'"); time.sleep(.4); sh('shell input keyevent 66'); time.sleep(.8); shot('18_tache_ajoutee')
if 'mInputShown=true' in sh('shell dumpsys input_method'): sh('shell input keyevent 4'); time.sleep(.8)
tap(*T[1],.6)
s=int(sh('shell date +%S')); time.sleep(max(0,58.2-s))
film('rappel',10,lambda:None,'select=not(mod(n\\,3)),scale=300:-1,crop=300:200:0:0,tile=5x10')
shot('19_apres_rappel'); alive('rappel à l’heure')
# réglages : rappel de démonstration
isl=find('Île Carnet'); hold(*isl,600,1.2); shot('20a_panneau'); go('Profil',1.6); shot('20_reglages'); go('Tester un rappel',0)
film('demo',10,lambda:None,'select=not(mod(n\\,3)),scale=300:-1,crop=300:200:0:0,tile=5x8')
time.sleep(2); shot('22_pastille')
# valider une tâche
tap(*T[2],.9); q=find('Refaire')
if q: film('coche',5,lambda:(tap(42*D,q[1]+20,1.8)),'select=not(mod(n\\,3)),scale=300:-1,crop=300:420:0:0,tile=6x5')
shot('23_coche'); alive('validation')
# création
tap(*F,.6); go('Nouvelle tâche',1.0); shot('24_feuille'); go('Dem.',.5); go('Haute',.6); shot('25_feuille_choix')
swipe(540,1250,540,2200,220,.9); shot('26_feuille_fermee'); alive('feuille')
# widgets
tap(*T[0],.6)
isl=find('Île Carnet'); hold(*isl,600,1.2); go('Profil',1.6)
for _ in range(9):
    if find('+ Minuteur'): break
    swipe(540,1800,540,900,250,.5)
for k in ('+ Minuteur','+ Aujourd','+ Prochaine'):
    if go(k,2): go('Add',1.5) or go('Ajouter',1.5)
swipe(1000,(find('+ Prochaine') or (0,1200))[1],100,(find('+ Prochaine') or (0,1200))[1],300,.6)
for k in ('+ Chrono','+ Notes','+ Focus'):
    if go(k,2): go('Add',1.5) or go('Ajouter',1.5)
shot('27a_reglages_widgets'); sh('shell input keyevent 3'); time.sleep(3); shot('27b_widgets'); swipe(100,1500,900,1500,200,1.5); shot('27c_widgets'); swipe(100,1500,900,1500,200,1.5); shot('27d_widgets')
sh('shell cmd uimode night yes'); time.sleep(3); shot('27e_widgets_nuit'); sh('shell cmd uimode night no')
sh(f'shell am start -n {P}/.MainActivity'); time.sleep(1.5); sh('shell input keyevent 4'); time.sleep(1)
# horizontal
sh('shell settings put system accelerometer_rotation 0'); sh('shell settings put system user_rotation 1'); time.sleep(2.5); shot('27_horizontal'); alive('horizontal')
sh('shell settings put system user_rotation 0'); time.sleep(1.5); shot('28_retour_vertical'); alive('retour vertical')
# capsule au-dessus des autres applis
isl=find('Île Carnet'); hold(*isl,600,1.2); go('Profil',1.6)
for _ in range(3):
    if find('Activer la capsule'): break
    swipe(540,1700,540,1100,300,.6)
go('Activer la capsule',.8); shot('29_reglage_capsule'); sh('shell input keyevent 4'); time.sleep(.8)
sh('shell input keyevent 3'); time.sleep(3); shot('30_capsule'); say(sh('shell dumpsys window windows | grep -A3 -i "carnet" | head -20'))
say(sh(f'shell dumpsys activity services {P} | head -20'))
wi=re.findall(r'mFrame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]|frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',sh('shell dumpsys window windows | grep -A25 "u0 com.anto.carnet}"'))
say('fenêtres',wi)
fr=[tuple(int(v) for v in g if v) for g in wi]; fr=[g for g in fr if 0<g[2]-g[0]<900]
if fr:
    a=fr[0]; cx,cy=(a[0]+a[2])//2,(a[1]+a[3])//2
    tap(cx,cy,1); shot('31_capsule_ouverte'); tap(200,1700,.8); 
    sh(f'shell input swipe {cx} {cy} {cx-300} {cy+600} 500'); time.sleep(.9); shot('32_capsule_deplacee')
    sh(f'shell input swipe {cx-300} {cy+600} 1079 {cy+600} 400'); time.sleep(.9); shot('33_capsule_bord')
crash()
sh('shell cmd statusbar expand-notifications'); time.sleep(1.5); shot('34_notification'); sh('shell cmd statusbar collapse')
sh(f'shell am start -n {P}/.MainActivity'); time.sleep(1.5); shot('35_retour'); alive('retour appli')
# redémarrage de l'appli : données et compteurs conservés
sh(f'shell am force-stop {P}'); sh(f'shell am start -n {P}/.MainActivity'); time.sleep(3); shot('36_relance'); say('tâche conservée', bool(find('Appeler')))
say(sh(f'shell dumpsys gfxinfo {P} | head -30'))
# animations coupées
sh('shell settings put global animator_duration_scale 0'); sh(f'shell am force-stop {P}'); sh(f'shell am start -n {P}/.MainActivity'); time.sleep(2.5); tap(*T[1],.4); tap(*T[2],.4); shot('37_sans_animation'); alive('animations coupées')
if crash(): pass
else: say('AUCUN PLANTAGE')
sp.run(f'rm -f {O}/*.mp4',shell=True)
