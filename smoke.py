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
adb('shell','am','force-stop',pkg)
r=adb('shell','am','instrument','-w','modtest.probe/modtest.Probe')
assert 'FATAL EXCEPTION' not in adb('logcat','-d','-s','AndroidRuntime:E','WindowProbe:I','ActivityTaskManager:I')
assert 'WINDOWS_OK' in r
