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
tap('Список чатов', 2); tap('Интерфейс'); shot('interface')
tap('Кнопка', 2); shot('picker'); sh('input keyevent KEYCODE_BACK'); time.sleep(1.5)
tap('Чат', 2); tap('Сообщения'); shot('messages'); drag(500, 2000, 500, 1600); drag(500, 2000, 500, 1600); shot('messages2')
tap('Все цвета'); shot('all')
tap('Стиль'); shot('style'); tap('Случайная тема', 2); shot('random')
drag(500, 2000, 500, 1600); drag(500, 2000, 500, 1600); shot('style2'); drag(500, 1600, 500, 2100); drag(500, 1600, 500, 2100)
tap('По фото', 1); pick(); shot('from-photo')
tap('Фон'); shot('photo-wallpaper'); tap('Применить тему', 5); shot('applied')
MORE = [x for x in ('Ещё', 'Другие опции', 'More options') if find(x)]
print('MORE', MORE, [x.get('content-desc') for x in nodes() if x.get('content-desc')])
def more():
    m = MORE[0] if MORE else None
    if m: tap(m)
    else: xy(1010, 200)
more(); shot('menu'); tap('Посмотреть в приложении', 6); shot('real'); sh('input keyevent KEYCODE_BACK'); time.sleep(2)
more(); xy(850, 590, 2); shot('rename'); sh('input text 2'); time.sleep(1); shot('rename2'); sh('input keyevent KEYCODE_ENTER'); time.sleep(2); shot('renamed')
if find('Сохранить'): tap('Сохранить', 2)
more(); tap('Сделать копию', 2); shot('copy')
more(); tap('Новая тема', 2); shot('new')
more(); tap('Сделать ночной темой', 4); shot('night')
more(); tap('Мои темы', 2); shot('projects'); sh('input keyevent KEYCODE_BACK'); time.sleep(1.5)
more(); xy(850, 966, 4); shot('share'); sh('input keyevent KEYCODE_BACK'); time.sleep(2); shot('end')
