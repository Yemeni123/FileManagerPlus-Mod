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
assert 'מדף מסכים' in labels
assert not {'+ כרטיסייה','פיצול','חלון צף'} & labels.keys()
tap(labels['מדף מסכים'])
shelf=screen()
assert 'תצוגה מקדימה חלון ראשי' in shelf
assert not {'חלון צף','הגדרות תוספות'} & shelf.keys()
assert shelf['חלונות צפים'].get('checked')=='false'
assert shelf['פתיחה'].get('enabled')=='false'
tap(shelf['חלונות צפים'])
floating=screen()
assert floating['חלונות צפים'].get('checked')=='true'
assert floating['פתיחה'].get('enabled')=='true'
assert all(floating[t].get('checked')=='false' for t in ['מסך מפוצל','כרטיסיות'])
tap(floating['חלונות צפים'])
shelf=screen()
assert shelf['חלונות צפים'].get('checked')=='false'
assert shelf['פתיחה'].get('enabled')=='false'
for title,action in [('מסך מפוצל','פיצול'),('כרטיסיות','+ כרטיסייה')]:
    assert shelf[title].get('checked')=='false'
    assert shelf[action].get('enabled')=='false'
    tap(shelf[title])
drawer=screen()
assert all(drawer[t].get('checked')=='true' for t in ['מסך מפוצל','כרטיסיות'])
assert all(drawer[t].get('enabled')=='true' for t in ['פיצול','+ כרטיסייה'])
# Switch directly to the original adjacent tab with one tap.
x,y,r,b=map(int,re.findall(r'\d+',drawer['מדף מסכים'].get('bounds')))
adb('shell','input','tap',str((x+r)//2+(r-x if x<360 else x-r)),str((y+b)//2))
time.sleep(.6)
assert 'תצוגה מקדימה חלון ראשי' not in screen()
adb('shell','input','keyevent','BACK')
adb('shell','appops','set',pkg,'MANAGE_EXTERNAL_STORAGE','allow')
adb('shell','mkdir','-p','/sdcard/0qzlive','/sdcard/0otherfile')
time.sleep(1)
tap(screen()['Main storage'])
tap(screen()['Search'])
adb('shell','input','text','qzlive')
time.sleep(.5)
filtered=screen()
assert '0qzlive' in filtered and '0otherfile' not in filtered
adb('shell','input','keyevent',*(['DEL']*6))
time.sleep(.5)
assert '0otherfile' in screen()
print('LIVE_SEARCH_OK')
adb('shell','am','force-stop',pkg)
r=adb('shell','am','instrument','-w','modtest.probe/modtest.Probe')
assert 'FATAL EXCEPTION' not in adb('logcat','-d','-s','AndroidRuntime:E','WindowProbe:I','ActivityTaskManager:I')
assert 'WINDOWS_OK' in r
