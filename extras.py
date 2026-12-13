from pathlib import Path
import xml.etree.ElementTree as E
import re


def icon(root):
    res=root/'res'
    manifest=root/'AndroidManifest.xml'
    raw=manifest.read_text(encoding='utf-8')
    ns='http://schemas.android.com/apk/res/android'
    a='{'+ns+'}'
    E.register_namespace('android',ns)
    tree=E.fromstring(raw)
    app=tree.find('application')
    badge=Path(__file__).with_name('badge.xml').read_text(encoding='utf-8')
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
    manifest.write_text(raw,encoding='utf-8')
    print('Launcher icon mapping:',mapping)


def coexist(root):
    p=root/'AndroidManifest.xml'
    old='com.alphainventor.filemanager'
    new=old+'.shelf'
    ns='{http://schemas.android.com/apk/res/android}'
    t=E.parse(p).getroot()
    if t.get("package")!=old: raise ValueError("Unsupported application ID")
    raw=p.read_text(encoding='utf-8')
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
    p.write_text(raw,encoding='utf-8')
    for path in root.glob('smali*/**/*.smali'):
        if 'license' in path.parts: continue
        data=path.read_text(encoding='utf-8')
        changed=data.replace('"'+old+'"','"'+new+'"')
        for v in ids:
            changed=changed.replace('"'+v+'"','"'+new+v[len(old):]+'"')
            changed=changed.replace('"content://'+v,'"content://'+new+v[len(old):])
        if changed!=data: path.write_text(changed,encoding='utf-8')
    print('Package:',new,'Namespaced identifiers:',sorted(ids))
