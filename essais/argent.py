"""NOX : parcours automatique sur émulateur : touche l'appli comme un doigt, garde des captures et le journal des plantages."""
import subprocess as sp, time, re, os, datetime, json
O='out'; os.makedirs(O,exist_ok=True); P='com.anto.argent'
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

import traceback
def bloc(f):
    try: f()
    except Exception as e: say('BLOC RATÉ',f.__name__,repr(e)[:200]); traceback.print_exc()
W,H=1080,2340
PLUS=(948,2163)
def txt(): return ' | '.join(a or b for a,b,_ in nodes(dump()))[:1500]

@bloc
def prepare():
    say(sh('shell wm size 1080x2340'),sh('shell wm size')); sh('shell wm density 450'); time.sleep(3); sh('shell settings put global hide_error_dialogs 1'); sh('shell settings put secure immersive_mode_confirmations confirmed'); time.sleep(12); sh('logcat -c'); sh('logcat -b crash -c')
    say(sh('shell dumpsys package com.google.android.webview | grep -m1 versionName'),sh('shell dumpsys webviewupdate | grep -m2 -i current'))
@bloc
def ancienne():
    say('ancienne',sh('install -r ancien.apk',180)); sh(f'shell am start -W -n {P}/.MainActivity'); time.sleep(8); shot('a0')
    tap(*PLUS,1.5); go('1'); go('2'); shot('a1'); go('Enregistrer',5); shot('a2'); say('ancien:',txt()[:400]); sh('shell input keyevent 3'); time.sleep(1); sh(f'shell am force-stop {P}')
@bloc
def nouvelle():
    say('nouvelle',sh('install -r argent/build/outputs/apk/debug/argent-debug.apk',180)); sh(f'shell pm grant {P} android.permission.POST_NOTIFICATIONS')
    film('ouverture',4,lambda:sh(f'shell am start -W -n {P}/.MainActivity'),'fps=10,scale=200:-1,tile=8x3'); time.sleep(4); shot('n0'); alive('ouverture'); say('nouveau:',txt()[:900])
@bloc
def ajout():
    def a():
        tap(*PLUS,.9)
    film('form',4,a,'fps=15,scale=200:-1,tile=10x3'); shot('n1')
    go('Gain'); go('5'); go('0'); shot('n2')
    film('save',6,lambda:go('Enregistrer',.2),'fps=6,scale=200:-1,tile=9x3'); shot('n3'); alive('ajout'); say(txt()[:300])
@bloc
def onglets():
    for i,k in enumerate(('mois','activite','categories')): tap(340+i*187,2163,1.6); shot('t_'+k)
    tap(152,2163,1.4); alive('onglets')
@bloc
def camera():
    tap(540,60,1.6); shot('cam'); sh('shell input keyevent 4'); time.sleep(1); alive('ile')
@bloc
def defile():
    film('scroll',5,lambda:(swipe(540,1700,540,700,350,.5),swipe(540,1700,540,900,300,.6),swipe(540,800,540,2000,300,.5),swipe(540,800,540,2000,300,.3)),'fps=6,scale=200:-1,tile=9x3'); alive('defilement')
@bloc
def themes():
    tap(170,155,1.6); shot('reglages'); go('Horizon',2.5); shot('reg_h'); sh('shell input keyevent 4'); time.sleep(1.2); shot('horizon')
    tap(170,155,1.6); go('Aurore',2.5); sh('shell input keyevent 4'); time.sleep(1.5); shot('aurore'); alive('themes')
@bloc
def widgets():
    tap(170,155,1.4)
    for k in range(3): swipe(540,1900,540,500,300,.6)
    shot('reg_bas'); b=[n for n in nodes(dump()) if n[0] in('Solde','Objectif','Ajout','Ajout rapide')]; say(b)
    for t,_,c in b[-3:]:
        tap(*c,2.5); shot('pin_'+t[:4]); go('Add to home screen',2) or go('Add automatically',2) or go('Ajouter',2)
        if P not in sh('shell dumpsys activity activities | grep -m1 ResumedActivity'): sh(f'shell am start -n {P}/.MainActivity'); time.sleep(1.5)
    sh('shell input keyevent 3'); time.sleep(3); shot('accueil'); say('accueil:',txt()[:700])
    p=find('Masquer ou montrer')
    if p: tap(*p,2); shot('accueil2')
    p=find('Nouvel investissement')
    if p: tap(*p,3.5); shot('w_inv'); say(txt()[:300])
    sh('shell input keyevent 3'); time.sleep(1)
    p=find('Nouvelle dépense')
    if p: sh(f'shell am force-stop {P}'); tap(*p,6); shot('w_dep'); say('depuis zéro:',txt()[:300])
    alive('widgets')
@bloc
def perf():
    sh('shell input keyevent 4'); time.sleep(1); sh(f'shell dumpsys gfxinfo {P} reset'); swipe(540,1700,540,700,350,.4); swipe(540,800,540,1900,350,.4); time.sleep(3)
    say('\n'.join(sh(f'shell dumpsys gfxinfo {P}').split('\n')[:28])); say(sh(f'shell dumpsys meminfo {P} | grep -E "TOTAL|Graphics"'))
    say('--- console'); say(sh('logcat -d -s chromium:I | grep -i -E "console|error" | tail -15')); alive('fin')
