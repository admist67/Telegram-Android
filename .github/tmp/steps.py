adb('install', '-r', '-g', sys.argv[1]); adb('logcat', '-c')
launch = lambda: sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1')
adb('root'); time.sleep(4); sh('setprop persist.sys.locale ru-RU; setprop ctl.restart zygote'); time.sleep(25)
for _ in range(60):
    if sh('getprop sys.boot_completed').strip() == '1' and 'package:' in sh('pm path ' + P): break
    time.sleep(2)
time.sleep(15); sh('input keyevent KEYCODE_WAKEUP'); sh('wm dismiss-keyguard'); adb('logcat', '-b', 'crash', '-c')
launch(); time.sleep(10); shot('keys')
f = [x for x in nodes() if x.get('class') == 'android.widget.EditText']
if len(f) == 2:
    l, t, r, b = box(f[0]); xy((l + r) // 2, (t + b) // 2, 2); sh('input text 12345'); time.sleep(1)
    f = [x for x in nodes() if x.get('class') == 'android.widget.EditText']
    l, t, r, b = box(f[1]); xy((l + r) // 2, (t + b) // 2, 2); sh('input text ' + '0123456789abcdef' * 2); sh('input keyevent KEYCODE_ENTER')
time.sleep(15); shot('start')

import urllib.request
url = 'https://raw.githubusercontent.com/' + 'opencv/opencv/4.x/samples/data/fruits.jpg'
open('photo.jpg', 'wb').write(urllib.request.urlopen(url).read())
adb('push', 'photo.jpg', '/sdcard/Download/photo.jpg'); sh('content call --uri content://media --method scan_volume --arg external_primary')
def pick():
    time.sleep(4); shot('system-picker')
    if not tap('photo.jpg', 5): sh('input keyevent KEYCODE_BACK')

def photo():
    time.sleep(4)
    m = [x for x in nodes() if (x.get('content-desc') or '').startswith('Фото, ')]
    print('PHOTO', bool(m))
    if m: l, t, r, b = box(m[0]); xy((l + r) // 2, (t + b) // 2, 6)
def more(): xy(1010, 200)
tap('По фото', 1); photo(); shot('from-photo'); tap('Список чатов'); shot('from-photo-list'); tap('Чат')
tap('Фон'); shot('photo-wallpaper'); drag(500, 2000, 500, 1500); shot('photo-wallpaper2')
tap('Применить тему', 5); shot('applied')
more(); tap('Посмотреть в приложении', 6); shot('real'); sh('input keyevent KEYCODE_BACK'); time.sleep(2)
more(); tap('Переименовать', 2); sh('input text 7'); time.sleep(1); print('DIALOG', [(x.get('text'), x.get('bounds')) for x in nodes() if x.get('text')]); xy(810, 980, 2); shot('renamed')
more(); tap('Сделать копию', 1.2); shot('copy')
tap('Стиль'); swipe_tap('Неон', 1600); more(); tap('Сделать ночной темой', 2.5); shot('night')
more(); tap('Мои темы', 2); shot('projects'); sh('input keyevent KEYCODE_BACK'); time.sleep(1.5)
more(); tap('Новая тема', 2); shot('new')
sh(f'am force-stop {P}'); launch(); time.sleep(15); shot('restart')
