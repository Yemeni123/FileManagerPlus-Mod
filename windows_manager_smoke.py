"""Exercise the in-app window manager on a clean, small Android emulator."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = 'com.alphainventor.filemanager.mod'
BASE = 'com.alphainventor.filemanager.activity.'

def adb(*args):
    return subprocess.check_output(['adb', *args], text=True)

def labels():
    adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
    xml = subprocess.check_output(['adb', 'exec-out', 'cat', '/sdcard/ui.xml'])
    nodes = list(ET.fromstring(xml).iter('node'))
    result = {n.get('text'): n for n in nodes if n.get('text')}
    result.update({n.get('content-desc'): n for n in nodes if n.get('content-desc')})
    print('UI:', list(result), flush=True)
    return result

def tap(node):
    x, y, right, bottom = map(int, re.findall(r'\d+', node.get('bounds')))
    assert right > x and bottom > y, node.attrib
    adb('shell', 'input', 'tap', str((x + right)//2), str((y + bottom)//2))
    time.sleep(.7)

def wait_for(label, seconds=20):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        result = labels()
        if label in result:
            return result[label]
        time.sleep(.5)
    raise AssertionError('Missing UI element: '+label)

def resumed(activity, seconds=20):
    component = PKG+'/'+BASE+activity
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        state = adb('shell', 'dumpsys', 'activity', 'activities')
        lines = [s.strip() for s in state.splitlines() if 'ResumedActivity' in s]
        if any(component+' ' in s or component+'}' in s for s in lines):
            print('Resumed', activity, flush=True)
            return
        time.sleep(.5)
    raise AssertionError('Expected '+component+' in '+str(lines))

def drawer():
    ui = labels()
    if 'מדף מסכים' not in ui:
        adb('shell', 'input', 'swipe', '2', '560', '640', '565', '350')
    return wait_for('מדף מסכים')

def onboarding():
    for _ in range(12):
        ui = labels()
        if 'מדף מסכים' in ui:
            return
        button = next((ui[t] for t in
            ('NEXT','Next','Continue','CONTINUE','Allow','ALLOW','Not now','Skip','OK','Close','Cancel')
            if t in ui), None)
        if button is not None:
            tap(button)
        elif 'All files access' in ui or 'Allow access to manage all files' in ui:
            if 'Allow access to manage all files' in ui:
                tap(ui['Allow access to manage all files'])
            adb('shell','input','keyevent','BACK')
        else:
            adb('shell','input','swipe','2','560','640','565','350')
        time.sleep(1)
    raise AssertionError('Could not reach original drawer')

adb('shell','wm','size','720x1280')
adb('shell','wm','density','320')
assert 'Success' in adb('install','/tmp/input.apk')
assert 'Success' in adb('install','candidate/FileManagerPlus-test.apk')
adb('shell','pm','path',PKG[:-4])
adb('shell','pm','path',PKG)
adb('shell','appops','set',PKG,'MANAGE_EXTERNAL_STORAGE','allow')
adb('shell','mkdir','-p','/sdcard/0qzwindow/0qzchild')
adb('logcat','-c')
adb('shell','monkey','-p',PKG,'-c','android.intent.category.LAUNCHER','1')
time.sleep(4)
onboarding()
resumed('MainActivity')
tap(wait_for('מדף מסכים'))
tap(wait_for('כרטיסיות'))
tap(wait_for('ניהול חלונות (1)'))
wait_for('חלונות פתוחים (1)')
tap(wait_for('+ חלון חדש'))
resumed('Tab')
tap(wait_for('Main storage'))
tap(wait_for('0qzwindow'))
wait_for('0qzchild')
# A physical right swipe returns to the previous window; left returns to the same folder.
adb('shell','input','swipe','180','540','560','540','240')
resumed('MainActivity')
adb('shell','input','swipe','560','540','180','540','240')
resumed('Tab')
wait_for('0qzchild')
tap(drawer())
wait_for('חלונות פתוחים (2)')
tap(wait_for('סגור כרטיסייה 1'))
resumed('MainActivity')
tap(drawer())
wait_for('חלונות פתוחים (1)')
adb('shell','input','keyevent','BACK')
assert 'FATAL EXCEPTION' not in adb('logcat','-d','-s','AndroidRuntime:E')
print('WINDOW_MANAGER_OK', flush=True)
