"""NOX : parcours automatique sur émulateur : touche l'appli comme un doigt, garde des captures et le journal des plantages."""
import subprocess as sp, time, re, os, datetime, json
O='out'; os.makedirs(O,exist_ok=True); P='com.anto.argent'
log=open(O+'/journal.txt','w')
def say(*a): print(*a,flush=True); print(*a,file=log,flush=True)
import signal, threading, tempfile
def sh(c,t=40):
    """jamais bloquant : tout le groupe de processus est coupé au bout de t secondes"""
    f=tempfile.TemporaryFile(); p=sp.Popen('adb '+c,shell=True,stdin=sp.DEVNULL,stdout=f,stderr=sp.DEVNULL,start_new_session=True)
    try: p.wait(t)
    except sp.TimeoutExpired:
        os.killpg(p.pid,signal.SIGKILL); say('LENT',c[:60])
    f.seek(0); return f.read().decode('utf8','replace')
threading.Timer(400,lambda:(say('ARRÊT 400 s'),os._exit(0))).start()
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
    r=sp.Popen(f'adb shell screenrecord --size 720x1560 --bit-rate 12000000 --time-limit {sec} /sdcard/{n}.mp4',shell=True); time.sleep(1.2); act(); r.wait(sec+20); time.sleep(.6)
    sh(f'pull /sdcard/{n}.mp4 {O}/{n}.mp4')
    sp.run(f'ffmpeg -loglevel error -y -i {O}/{n}.mp4 -vf "{frames}" -frames:v 1 -q:v 3 {O}/film_{n}.jpg',shell=True)
def crash(): 
    c=sh('logcat -d -b crash'); 
    if c.strip(): open(O+'/crash.txt','w').write(c[-9000:]); say('PLANTAGE'); return True
def alive(k):
    ok=bool(sh(f'shell pidof {P}').strip()); say(('ok  ' if ok and not crash() else 'KO  ')+k); return ok

import traceback
import signal
def _t(*a): raise TimeoutError('bloc trop long')
signal.signal(signal.SIGALRM,_t)
def bloc(f):
    signal.alarm(170)
    try: f()
    except Exception as e: say('BLOC RATÉ',f.__name__,repr(e)[:200]); traceback.print_exc()
W,H=1080,2340
PLUS=(948,2163)
def txt(): return ' | '.join(a or b for a,b,_ in nodes(dump()))[:1500]

@bloc
def prepare():
    say(sh('shell wm size 1080x2340'),sh('shell wm size')); sh('shell wm density 450'); time.sleep(3); sh('shell settings put global hide_error_dialogs 1'); sh('shell settings put secure immersive_mode_confirmations confirmed'); time.sleep(12); sh('logcat -c'); sh('logcat -b crash -c')
    say(sh('shell dumpsys package com.google.android.webview | grep -m1 versionName'),sh('shell dumpsys webviewupdate | grep -m2 -i current'))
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
def ile():
    js("NOX.pause(true)"); say(sh("shell 'dumpsys window displays | grep -i cutout | head -3'")[:600]); shot('i_repos')
    def cap(): js("Native.pill(JSON.stringify({type:'d',cat:4,text:'−12,50 €',old:468.45,new:455.95,priv:false}))")
    def ouvre():
        for k in range(4):
            p=find('Wait')
            if p: tap(*p,2)
            tap(540,50,5)
            if find('Nouveau mouvement'): say('panneau ouvert, essai',k+1); return True
        say('KO panneau')
    ouvre(); shot('i_ouvert'); sh('shell input keyevent 4'); time.sleep(6); shot('i_ferme'); say('refermé :',not find('Nouveau mouvement'))
    ouvre()
    for t in ('1','2'): go(t,1.5)
    shot('i_12'); go('Enregistrer',2.5); shot('i_vol'); time.sleep(9); say('solde',solde()); shot('i_fin'); alive('ile')
@bloc
def fin():
    say(sh(f'shell dumpsys meminfo {P} | grep -E "TOTAL PSS"')); say(sh(f'logcat -d -t 3000 | grep -i -E "chromium.*console|AndroidRuntime" | tail -12')); alive('fin')
log.flush(); os._exit(0)
