import base64, pathlib, re, subprocess, sys, time
import xml.etree.ElementTree as ET
P = 'com.mygram.client'
out = pathlib.Path('shots'); out.mkdir(exist_ok=True)
def adb(*a, binary=False):
    r = subprocess.run(['adb', *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=180).stdout
    return r if binary else r.decode(errors='replace')
def sh(c): return adb('shell', c)
n = 0
def crash():
    c = adb('logcat', '-d', '-b', 'crash')
    if P in c: print('HEAD', c[:3500]); shot('crash', False); sys.exit(1)
def shot(name, check=True):
    global n
    n += 1
    f = out / f'{n:02d}-{name}.png'
    f.write_bytes(adb('exec-out', 'screencap', '-p', binary=True))
    w = f.with_suffix('.webp')
    subprocess.run(['convert', str(f), '-resize', '540x', '-quality', '62', str(w)], check=True)
    print(f'IMG {w.name} ' + base64.b64encode(w.read_bytes()).decode(), flush=True)
    if check: crash()
def nodes():
    for _ in range(8):
        sh('uiautomator dump /sdcard/ui.xml'); t = sh('cat /sdcard/ui.xml')
        try: return list(ET.fromstring(t[t.index('<?xml'):]).iter('node'))
        except Exception: time.sleep(1)
    return []
def box(x): return list(map(int, re.findall(r'\d+', x.get('bounds'))))
def find(text, last=False):
    m = [x for x in nodes() if text in (x.get('text'), x.get('content-desc')) and box(x)[2] > box(x)[0]]
    return (m[-1] if last else m[0]) if m else None
def tap(text, wait=1.2, last=False):
    x = find(text, last)
    if x is None:
        print('NOT FOUND', text, [y.get('text') or y.get('content-desc') for y in nodes() if y.get('text') or y.get('content-desc')]); crash(); return False
    l, t, r, b = box(x); xy((l + r) // 2, (t + b) // 2, wait); return True
def xy(x, y, wait=1.2): sh(f'input tap {x} {y}'); time.sleep(wait)
def drag(x1, y1, x2, y2, ms=400, wait=1): sh(f'input swipe {x1} {y1} {x2} {y2} {ms}'); time.sleep(wait)
RECT = [66, 585, 1014, 1880]
def preview():
    global RECT
    x = find('Theme preview')
    if x is not None: RECT = box(x)
    print('preview', RECT)
    return RECT
def at(fx, fy, wait=1.2):
    l, t, r, b = preview(); xy(int(l + (r - l) * fx), int(t + (b - t) * fy), wait)
def swipe_tap(text, y, times=6, wait=2.5):
    for _ in range(times):
        if find(text): return tap(text, wait)
        drag(950, y, 250, y)
    return tap(text, wait)
try: exec(open('.github/tmp/steps.py').read())
finally:
    log = adb('logcat', '-d', '-s', 'StudioCheck').splitlines()
    print('LOG', '\n'.join([l for l in log if ' E ' in l][:30] + [l for l in log if ' I ' in l and 'random' not in l]))
