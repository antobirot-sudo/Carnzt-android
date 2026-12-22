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
alive('lancement')
W,H=1080,2340
x=dump()
# onglets : positions fixes
def tab(i): 
    q=find(['Aujourd','Notes','Tâches'][i]) ; return q
row=[m for m in re.finditer(r'<node [^>]*>',x) if 'Notes' in m[0] or 'Aujourd' in m[0] or 'Tâches' in m[0]]
def bounds(s): return list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s).groups()))
bot=sorted([bounds(m[0]) for m in row if bounds(m[0])[1]>1900 and 'content-desc=""' not in m[0]])
say('onglets',bot)
T=[((b[0]+b[2])/2,(b[1]+b[3])/2) for b in bot][:3]
F=find('Ajouter',x); say('plus',F)

# coche
tap(*T[2],1.2); q=find('Refaire'); say('tâche',q)
film('coche',5,lambda:(tap(42*D,q[1]+20,2.2)),'select=not(mod(n\\,2)),scale=300:-1,crop=300:420:0:0,tile=6x5')
shot('c1_apres_coche'); say('annuler',find('Annuler')); go('Annuler',1.2); shot('c2_annule'); alive('coche et annulation')
# tout terminer
q=find('Refaire'); tap(42*D,q[1]+20,1.3); q=find('Relire'); 
film('jour',6,lambda:(tap(42*D,q[1]+20,2.5)),'select=not(mod(n\\,3)),scale=300:-1,crop=300:300:0:0,tile=6x5')
shot('c3_journee'); alive('journée terminée')
# feuille de création
time.sleep(4); tap(*F,1.0); shot('c4_menu')
film('feuille',5,lambda:(go('Nouvelle tâche',1.5)),'select=not(mod(n\\,2)),scale=240:-1,tile=8x3')
shot('c5_feuille'); go('Dem.',.8); go('Priorité Haute',.9); go('Sport',.8); shot('c6_choix')
p=find('Ex : exo'); tap(*p,1.4); sh("shell input text 'Courir%s18h'"); time.sleep(1); shot('c7_clavier'); go('Ajouter',1.4); shot('c8_ajoutee'); say('créée',bool(find('Courir')))
sh('shell input keyevent 111'); alive('création')
# fermeture au doigt
tap(*F,1); go('Nouvelle tâche',1.5); p=find('Nouvelle tâche'); swipe(540,int(p[1]),540,2200,250,1.2); shot('c9_ferme_au_doigt'); alive('feuille au doigt')
# filtre et tri
tap(*T[1],1.2); go('École',.3); shot('d1_filtre'); time.sleep(.8); go('A–Z',.9); shot('d2_tri'); go('Toutes',.9); alive('filtres')
# fin de minuteur
tap(*F,1); go('Minuteur',1.4); shot('d3_ile_minuteur'); go('5 min',1.2); shot('d4_lance'); alive('minuteur depuis le +')
# focus sur petit widget
tap(300,2000,.8); sh(f'shell am force-stop {P}'); sh(f'shell am start -n {P}/.MainActivity'); time.sleep(4); shot('d5_relance'); say('données conservées',bool(find('Courir')) , 'minuteur repris',bool(find('4:')))
if not crash(): say('AUCUN PLANTAGE')
sp.run(f'rm -f {O}/*.mp4',shell=True)
