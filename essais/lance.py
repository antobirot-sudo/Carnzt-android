"""Exécute le parcours bloc par bloc : un bloc raté n'empêche pas les suivants."""
import re, traceback
src=open('essais/parcours.py').read(); g={}
for b in re.split(r'\n(?=# )',src):
    try: exec(compile(b,b[:40],'exec'),g)
    except Exception as e:
        g.get('say',print)('BLOC RATÉ',b[:40].replace(chr(10),' '),repr(e)[:200]); traceback.print_exc()
