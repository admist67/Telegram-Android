#!/usr/bin/env python3
"""Runs the release APK on the connected emulator, up to the login screen, and fails if the app crashes.

First start -> API keys screen -> fake keys -> restart -> intro, background service -> second start.
Usage: launch_test.py app.apk directory_for_screenshots
"""
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = 'com.mygram.client'
# Not real: nobody logs in here, the app only has to start with some keys.
FAKE_ID, FAKE_HASH = '12345', '0123456789abcdef' * 2
apk, out = sys.argv[1], pathlib.Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)


def adb(*args, check=True, binary=False):
    result = subprocess.run(['adb', *args], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=180)
    if check and result.returncode:
        raise SystemExit(f'adb {" ".join(args)} failed:\n{result.stdout.decode(errors="replace")}')
    return result.stdout if binary else result.stdout.decode(errors='replace')


def shell(command, check=False):
    return adb('shell', command, check=check)


def pid():
    return shell(f'pidof {PACKAGE}').strip()


def screenshot(name):
    (out / f'{name}.png').write_bytes(adb('exec-out', 'screencap', '-p', check=False, binary=True))


def fail(message):
    screenshot('failed')
    print(adb('logcat', '-d', '-b', 'crash', check=False)[-12000:])
    print(shell('dumpsys activity activities | grep -E "ResumedActivity"'))
    print(f'::error title=Launch test::{message}')
    raise SystemExit(1)


def check_alive():
    crash = adb('logcat', '-d', '-b', 'crash', check=False)
    if PACKAGE in crash:
        reason = re.findall(r'(?:AndroidRuntime: (?:Caused by: )?|DEBUG\s*: )(\S*(?:Exception|Error)\S*.*|signal .*)', crash)
        fail('the app crashed: ' + (reason[-1].strip() if reason else 'see the log'))
    if f'ANR in {PACKAGE}' in adb('logcat', '-d', check=False):
        fail('the app does not respond')


def wait(what, condition, seconds=60):
    end = time.time() + seconds
    while time.time() < end:
        check_alive()
        value = condition()
        if value:
            print(f'ok: {what}')
            return value
        time.sleep(1)
    fail(f'timeout: {what}')


def resumed(activity):
    return any(PACKAGE in line and activity in line
               for line in shell('dumpsys activity activities | grep ResumedActivity').splitlines())


def nodes():
    shell('uiautomator dump /sdcard/ui.xml')
    text = shell('cat /sdcard/ui.xml')
    try:
        return list(ET.fromstring(text[text.index('<?xml'):]).iter('node'))
    except (ValueError, ET.ParseError):
        return []


def fields():
    found = [node for node in nodes() if node.get('class') == 'android.widget.EditText']
    return found if len(found) == 2 else None


def fill(node, text):
    left, top, right, bottom = map(int, re.findall(r'\d+', node.get('bounds')))
    shell(f'input tap {(left + right) // 2} {(top + bottom) // 2}')
    time.sleep(2)
    shell(f'input text {text}')
    time.sleep(1)


def launch():
    shell(f'monkey -p {PACKAGE} -c android.intent.category.LAUNCHER 1')


def client_started(name):
    # the launcher opens LaunchActivity through its alias
    wait('the client is open', lambda: pid() and (resumed('DefaultIcon') or resumed('LaunchActivity')))
    # give the network, the service and the late initialization time to fail
    time.sleep(20)
    check_alive()
    if not pid():
        fail('the process is gone')
    screenshot(name)
    print('on the screen:', [node.get('text') for node in nodes() if node.get('text')])


adb('install', '-r', apk)
adb('logcat', '-c')

launch()
wait('the API keys screen is open', lambda: resumed('ApiKeysActivity'))
id_field, hash_field = wait('it has two fields', fields)
print('on the screen:', [node.get('text') for node in nodes() if node.get('text')])
screenshot('1-keys')
first_pid = pid()

fill(id_field, FAKE_ID)
# the keyboard may have moved the fields
fill(wait('the fields are visible', fields)[1], FAKE_HASH)
screenshot('2-keys-filled')
shell('input keyevent KEYCODE_ENTER')
wait('the app has restarted', lambda: pid() and pid() != first_pid)
client_started('3-client')

services = shell(f'dumpsys activity services {PACKAGE}')
if not re.search(r'NotificationsService[\s\S]*?isForeground=true', services):
    print(services[:6000])
    fail('the background connection service is not running')
print('ok: the background connection service is running')

shell(f'am force-stop {PACKAGE}')
launch()
client_started('4-second-start')
print('Launch test passed')
