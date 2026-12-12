import subprocess as sp
import time

def adb(*args):
    result=sp.check_output(['adb',*args],text=True)
    print(result,flush=True)
    return result

pkg='com.alphainventor.filemanager.mod'
adb('shell','wm','size','720x1280')
adb('shell','wm','density','320')
for path in ['/tmp/original.apk','/tmp/mod.apk','candidate/probe.apk']:
    assert 'Success' in adb('install',path)
adb('shell','pm','path',pkg[:-4])
adb('shell','pm','path',pkg)
adb('logcat','-c')
adb('shell','monkey','-p',pkg,'-c','android.intent.category.LAUNCHER','1')
time.sleep(5)
adb('shell','pidof',pkg)
# Exercise the actual controls on a fresh installation before instrumentation.
import re
import xml.etree.ElementTree as ET

def screen():
    adb('shell','uiautomator','dump','/sdcard/ui.xml')
    tree=ET.fromstring(sp.check_output(['adb','exec-out','cat','/sdcard/ui.xml']))
    labels={node.get('text'):node for node in tree.iter('node') if node.get('text')}
    labels.update({node.get('content-desc'):node for node in tree.iter('node') if node.get('content-desc')})
    print(list(labels),flush=True)
    return labels

def tap(node):
    x,y,right,bottom=map(int,re.findall(r'\d+',node.get('bounds')))
    assert right>x and bottom>y
    adb('shell','input','tap',str((x+right)//2),str((y+bottom)//2))
    time.sleep(.6)

labels=screen()
assert 'הגדרות תוספות' not in labels
for _ in range(10):
    if 'מדף מסכים' in labels:
        break
    dismiss=next((labels[t] for t in ('NEXT','Next','Continue','CONTINUE','Allow','ALLOW','Not now','Skip','OK','Close','Cancel') if t in labels),None)
    if dismiss is not None:
        tap(dismiss)
    elif 'All files access' in labels or 'Allow access to manage all files' in labels:
        if 'Allow access to manage all files' in labels:
            tap(labels['Allow access to manage all files'])
        adb('shell','input','keyevent','BACK')
    else:
        adb('shell','input','swipe','2','560','640','565','350')
    time.sleep(1)
    labels=screen()
icons=['מדף מסכים','+ כרטיסייה','פיצול','חלון צף']
assert len({labels[x].get('bounds') for x in icons})==4
tap(labels['מדף מסכים'])
shelf=screen()
assert 'תצוגה מקדימה חלון ראשי' in shelf
tap(shelf['הגדרות תוספות'])
options=screen()
for title in ['מסך מפוצל','כרטיסיות','חלונות צפים']:
    assert options[title].get('checked')=='false'
    tap(options[title])
selected=screen()
assert all(selected[t].get('checked')=='true' for t in ['מסך מפוצל','כרטיסיות','חלונות צפים'])
tap(selected['סיום'])
drawer=screen()
assert '+ כרטיסייה' in drawer and 'פיצול' in drawer
assert any('חלון ראשי' in label for label in drawer)
tap(drawer['מדף מסכים'])
assert 'תצוגה מקדימה חלון ראשי' not in screen()
adb('shell','am','force-stop',pkg)
r=adb('shell','am','instrument','-w','modtest.probe/modtest.Probe')
assert 'FATAL EXCEPTION' not in adb('logcat','-d','-s','AndroidRuntime:E','WindowProbe:I','ActivityTaskManager:I')
assert 'WINDOWS_OK' in r
