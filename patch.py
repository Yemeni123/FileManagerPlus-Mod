from pathlib import Path
import xml.etree.ElementTree as E
import re
root=Path('decoded')
res=root/'res'
manifest=root/'AndroidManifest.xml'
raw=manifest.read_text()
ns='http://schemas.android.com/apk/res/android'
a='{'+ns+'}'
E.register_namespace('android',ns)
tree=E.fromstring(raw)
app=tree.find('application')
badge=Path(__file__).with_name('badge.xml').read_text()
# Platform VectorDrawable supports gradient fills starting at API 24.
(res/'values/mod_shelf.xml').write_text('<resources><color name="mod_shelf_gradient">#007EB8</color></resources>')
gradient=res/'color-v24'
gradient.mkdir(exist_ok=True)
(gradient/'mod_shelf_gradient.xml').write_text(f"""<gradient xmlns:android="{ns}"
    android:startX="0" android:endX="0" android:startY="-7.25" android:endY="7.25"
    android:startColor="#00E6CC" android:centerColor="#0095BA" android:endColor="#001699"/>""")
d=res/'drawable'
d.mkdir(exist_ok=True)
(d/'mod_launcher_badge.xml').write_text(badge)
legacy=badge.replace('translateX="69" android:translateY="72"', 'translateX="86" android:translateY="90" android:scaleX="2" android:scaleY="2"')
(d/'mod_legacy_badge.xml').write_text(legacy)
def layer(ref):
    return '<layer-list xmlns:android="'+ns+'"><item android:drawable="'+ref+'"/><item android:drawable="@drawable/mod_launcher_badge"/></layer-list>'
mapping={}
for node in [app]+list(app.findall('activity'))+list(app.findall('activity-alias')):
    if node is not app and not any(x.get(a+'name')=='android.intent.category.LAUNCHER' for x in node.iter('category')):
        continue
    for key in ('icon','roundIcon'):
        ref=node.get(a+key)
        if not ref: continue
        if ref not in mapping:
            m=re.fullmatch(r'@(drawable|mipmap)/([a-zA-Z0-9_]+)',ref)
            if not m: raise RuntimeError('Unsupported icon '+ref)
            typ,name=m.groups()
            new='mod_launcher_'+str(len(mapping))
            mapping[ref]='@drawable/'+new
            (d/(new+'.xml')).write_text(layer(ref).replace('mod_launcher_badge','mod_legacy_badge'))
            for p in res.glob(typ+'-*/'+name+'.xml'):
                icon=E.parse(p).getroot()
                if icon.tag!='adaptive-icon': continue
                fg=icon.find('foreground')
                if fg is None or not fg.get(a+'drawable'): raise RuntimeError('Unsupported adaptive foreground '+str(p))
                dest=res/('drawable'+p.parent.name[len(typ):])
                dest.mkdir(exist_ok=True)
                (dest/(new+'_foreground.xml')).write_text(layer(fg.get(a+'drawable')))
                fg.set(a+'drawable','@drawable/'+new+'_foreground')
                E.ElementTree(icon).write(dest/(new+'.xml'),encoding='unicode')
        # Change only the exact launcher component opening tag, not other icon references.
        if node is app:
            pattern=r'<application\b[^>]*>'
        else:
            pattern=r'<'+node.tag+r'\b[^>]*android:name="'+re.escape(node.get(a+'name'))+r'"[^>]*>'
        def change(match):
            return re.sub(r'android:'+key+r'="'+re.escape(ref)+r'"','android:'+key+'="'+mapping[ref]+'"',match.group(0))
        raw,count=re.subn(pattern,change,raw,count=1)
        if count!=1: raise RuntimeError('Launcher tag not found')
if not mapping: raise RuntimeError('No launcher icon found')
manifest.write_text(raw)
print('Launcher icon mapping:',mapping)
from pathlib import Path
import re
import xml.etree.ElementTree as E
root=Path('decoded')
p=root/'AndroidManifest.xml'
old='com.alphainventor.filemanager'
new=old+'.mod'
ns='{http://schemas.android.com/apk/res/android}'
t=E.parse(p).getroot()
assert t.get('package')==old
raw=p.read_text()
# Keep component class names pointing to the original DEX namespace.
raw=re.sub(r'android:(name|targetActivity|parentActivityName)="(\.[^"]+)"',lambda m:'android:'+m[1]+'="'+old+m[2]+'"',raw)
raw=raw.replace('package="'+old+'"','package="'+new+'"',1)
ids=set()
for e in t.iter():
    for k in ('authorities','permission','readPermission','writePermission'):
        for v in e.get(ns+k,'').split(';'):
            if v.startswith(old+'.'): ids.add(v)
    if e.tag in ('permission','permission-tree','uses-permission'):
        v=e.get(ns+'name','')
        if v.startswith(old+'.'): ids.add(v)
for v in sorted(ids,key=len,reverse=True):
    raw=raw.replace('"'+v+'"','"'+new+v[len(old):]+'"')
    raw=raw.replace(v+';',new+v[len(old):]+';')
p.write_text(raw)
for path in root.glob('smali*/**/*.smali'):
    if 'license' in path.parts: continue
    data=path.read_text()
    changed=data.replace('"'+old+'"','"'+new+'"')
    for v in ids:
        changed=changed.replace('"'+v+'"','"'+new+v[len(old):]+'"')
        changed=changed.replace('"content://'+v,'"content://'+new+v[len(old):])
    if changed!=data: path.write_text(changed)
print('Package:',new,'Namespaced identifiers:',sorted(ids))
activity=root/'smali/com/alphainventor/filemanager/activity'
def hook(name, anchor, args, types, method):
    path=activity/(name+'Activity.smali')
    data=path.read_text()
    assert data.count(anchor)==1
    call=f'    invoke-static {{{args}}}, Lmod/Windows;->{method}(Landroid/app/Activity;{types})V'
    path.write_text(data.replace(anchor,anchor+'\n\n'+call))

hook('Main','    invoke-super {p0}, Lax/z1/j;->onResume()V','p0','','resume')
base='Lcom/alphainventor/filemanager/activity/MainActivity;'
# Reuse the original activity for each tab, with no extra launcher entries.
xml=raw
slots=root/"smali_classes2/com/alphainventor/filemanager/activity"
slots.mkdir(parents=True,exist_ok=True)
for kind, theme in [('Tab','filemanager.AppTheme'),('Split','filemanager.AppTheme'),('Float','ModFloatingTheme')]:
    for index in range(1,17 if kind!='Split' else 2):
        name=kind+(str(index) if index>1 else '')
        (slots/(name+'.smali')).write_text(f""".class public final Lcom/alphainventor/filemanager/activity/{name};
.super {base}
.method public constructor <init>()V
    .locals 0
    invoke-direct {{p0}}, {base}-><init>()V
    return-void
.end method
""")
        extra=' android:excludeFromRecents="true" android:documentLaunchMode="always"' if kind == 'Split' else ''
        xml=xml.replace('</application>',f'<activity android:name="{old}.activity.{name}" android:exported="false" android:resizeableActivity="true" android:theme="@style/{theme}"{extra} /></application>')
p.write_text(xml)
(res/'values/mod_floating.xml').write_text("""<resources><style name="ModFloatingTheme" parent="@style/filemanager.AppTheme"><item name="android:windowIsFloating">true</item><item name="android:windowCloseOnTouchOutside">false</item><item name="android:windowMinWidthMajor">90%</item><item name="android:windowMinWidthMinor">90%</item></style></resources>""")
# Both the settings summary and the About title read PackageInfo.versionName.
import json
metadata=root/'apktool.yml'
data=metadata.read_text()
original='3.8.5 קרדיט ל-משוגע שמח המדובר'
credit='תוספת כרטיסיות, מסך מפוצל, מדף מסכים וחיפוש תוך כדי הקלדה קרדיט ל-תמני אסלי'
assert 'versionCode: 2403085' in data
assert 'versionName: '+original in data
name=json.dumps(original+'\n'+credit,ensure_ascii=False)
data=re.sub(r'(?m)^  versionName: .*$',lambda m:'  versionName: '+name,data)
metadata.write_text(data.replace('versionCode: 2403085','versionCode: 2403093'))
about=res/'xml/settings_about.xml'
about.write_text(about.read_text().replace('android:key="app_version"', 'android:key="app_version" app:singleLineTitle="false"'))

import live_search
live_search.install(root)
