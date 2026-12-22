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

import websocket, urllib.request
ws=None
def js(e):
    """évalue dans la page"""
    global ws
    for k in range(3):
        try:
            if ws is None:
                pid=sh(f'shell pidof {P}').split()[0]; sh(f'forward tcp:9333 localabstract:webview_devtools_remote_{pid}')
                t=json.load(urllib.request.urlopen('http://127.0.0.1:9333/json'))[0]; ws=websocket.create_connection(t['webSocketDebuggerUrl'],timeout=40,suppress_origin=True)
            ws.send(json.dumps(dict(id=1,method='Runtime.evaluate',params=dict(expression=e,returnByValue=True,awaitPromise=True))))
            while True:
                r=json.loads(ws.recv())
                if r.get('id')==1: return r['result'].get('result',{}).get('value',r['result'].get('exceptionDetails'))
        except Exception as x: ws=None; time.sleep(1); err=x
    say('js:',repr(err)[:150])
def at(sel,w=1.2):
    """vrai appui du doigt au centre de l'élément"""
    p=js("(()=>{const e=document.querySelector(%s);if(!e)return null;const r=e.getBoundingClientRect();return [r.left+r.width/2,r.top+r.height/2]})()"%json.dumps(sel))
    if not p: say('ABSENT',sel); return
    tap(p[0]*D,p[1]*D,w)
key=lambda k:at(f'#form [data-n="{k}"]',.3)
solde=lambda:js("document.querySelector('.solde')&&document.querySelector('.solde').getAttribute('aria-label')")
@bloc
def nouvelle():
    say('nouvelle',sh('install -r argent/build/outputs/apk/debug/argent-debug.apk',180)); sh(f'shell pm grant {P} android.permission.POST_NOTIFICATIONS')
    sh(f'shell am start -W -n {P}/.MainActivity'); time.sleep(9); shot('n0'); alive('ouverture'); say('solde après mise à jour :',solde(),js("JSON.stringify([...document.fonts].map(f=>f.family+f.status))"),js("JSON.stringify(NOX._dbg.stats())"))
    js("NOX.quality('eco')")
@bloc
def ajout():
    at('#plus'); shot('n1'); at('#form [data-v=g]'); at('#form .fkeys button:nth-child(5)',.3); at('#form .fkeys button:nth-child(11)',.3); shot('n2')
    film('save',7,lambda:at('#form .fok',.1),'fps=6,scale=200:-1,tile=9x4'); say('après +50 :',solde()); shot('n3'); alive('ajout')
@bloc
def camera():
    tap(540,38,2.2); shot('cam'); sh('shell input keyevent 4'); time.sleep(1.5); alive('ile')
@bloc
def themes():
    for t in ('horizon','aurore'): js(f"NOX.theme('{t}')"); time.sleep(4); shot('th_'+t)
    js("NOX.theme('minuit')"); at('.tab[data-t=mois]',2); shot('t_mois'); at('.tab[data-t=home]',1.5)
    at('#brand',2); shot('reglages'); sh('shell input keyevent 4'); time.sleep(1); alive('themes')
@bloc
def rappel():
    js("Native.remind(JSON.stringify([{at:Date.now()+4000,t:'Claude demain',s:'−21,78 € le 13 janv.'}]))"); time.sleep(20)
    say(sh('shell dumpsys alarm | grep -c nox.remind'),sh('shell dumpsys notification --noredact | grep -m3 -E "android.title|android.text"'))
@bloc
def widgets():
    for w in 'soa':
        js(f"Native.pin('{w}')"); time.sleep(3); shot('pin_'+w); go('Add to home screen',2) or go('Add automatically',2)
        sh(f'shell am start -n {P}/.MainActivity'); time.sleep(1.5)
    sh('shell input keyevent 3'); time.sleep(3); shot('accueil'); say('accueil:',txt()[:500])
    p=find('Masquer ou montrer')
    if p: tap(*p,3); shot('accueil2'); sh(f'shell am start -n {P}/.MainActivity'); time.sleep(2); say('masqué dans l’appli :',solde()); at('#eye'); sh('shell input keyevent 3'); time.sleep(2)
    p=find('Nouvel investissement')
    if p: tap(*p,4); shot('w_inv'); say('formulaire :',js("document.querySelector('#form').className+' '+(document.querySelector('#form [data-v=i]')||{}).className"))
    sh('shell input keyevent 3'); time.sleep(1.5); p=find('Nouvelle dépense')
    if p: sh(f'shell am kill {P}'); sh(f'shell am force-stop {P}') if False else None; tap(*p,8); shot('w_dep'); global ws; ws=None; say('dépense :',js("document.querySelector('#form').className"))
    alive('widgets')
@bloc
def fin():
    say(sh(f'shell dumpsys meminfo {P} | grep -E "TOTAL PSS"')); say(sh(f'logcat -d -t 3000 | grep -i -E "chromium.*console|AndroidRuntime" | tail -12')); alive('fin')
