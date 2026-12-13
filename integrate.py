"""File Manager + shelf installer. Operates on a disposable apktool decode."""
from pathlib import Path
import json
import re
import xml.etree.ElementTree as ET
import extras

NS = '{http://schemas.android.com/apk/res/android}'
BASE = 'com.alphainventor.filemanager'
MAIN = BASE + '.activity.MainActivity'
CREDIT = 'תוספת כרטיסיות, מסך מפוצל, מדף מסכים וחיפוש תוך כדי הקלדה קרדיט ל-תמני אסלי'
IDS = dict(PANEL='id/tab_view', BODY='id/tab_content', TABS='id/tab_layout',
           DRAWER='id/drawer_layout', TEXT='color/nav_primary_text_default',
           TAB_COLOR='color/nav_tab_background', BACKGROUND='color/nav_background',
           BAR_BG='drawable/bg_tablayout')


def require(condition, message):
    if not condition:
        raise ValueError(message)


def one(items, description):
    items = list(items)
    require(len(items) == 1, f'{description}: expected 1, found {len(items)}')
    return items[0]


def read(p):
    return p.read_text(encoding='utf-8')


def write(p, s):
    p.write_text(s, encoding='utf-8')


def value(data, key):
    raw = one(re.findall(r'^  '+key+r': *(.+)$', data, re.M), key).strip()
    if raw.startswith('"'):
        return json.loads(raw)
    if raw.startswith("'"):
        return raw[1:-1].replace("''", "'")
    require(raw not in ('null', '|', '>', '|-', '>-'), 'Unsupported '+key)
    return raw


def resume_point(source):
    method = one(re.finditer(r'^\.method [^\n]* onResume\(\)V\n.*?^\.end method',
                             source, re.M | re.S), 'MainActivity.onResume')
    anchor = one(re.finditer(r'^ +invoke-super(?:/range)? +\{p0(?: \.\. p0)?\}, L[^;]+;->onResume\(\)V$',
                             method.group(), re.M), 'super.onResume call')
    return method.start()+anchor.end()


def inspect(root):
    manifest = ET.parse(root/'AndroidManifest.xml').getroot()
    require(manifest.get('package') == BASE, 'Use an unmodified File Manager + package')
    app = manifest.find('application')
    main = one((e for e in app.findall('activity') if e.get(NS+'name') in
                (MAIN, '.activity.MainActivity')), MAIN)
    require(app.get(NS+'label') == '@string/app_name' and
            main.get(NS+'label','@string/app_name') == '@string/app_name', 'Unknown launcher label')
    theme = main.get(NS+'theme',app.get(NS+'theme',''))
    require(re.fullmatch(r'@style/[\w.]+',theme), 'Unknown theme')
    meta = read(root/'apktool.yml')
    require(int(value(meta,'minSdkVersion')) >= 21, 'Requires Android 5 or newer')
    version = value(meta,'versionName')
    code = int(value(meta,'versionCode'))
    require('תמני אסלי' not in version, 'Already credited. Use the base APK.')
    resources = {e.get('type')+'/'+e.get('name'):e.get('id') for e in
                 ET.parse(root/'res/values/public.xml').getroot() if e.tag=='public'}
    missing = set(IDS.values()) - resources.keys()
    require(not missing, 'Missing resources: '+str(missing))
    layouts = list(root.glob('res/layout*/activity_main.xml'))
    require(layouts, 'Unknown activity_main layout')
    for path in layouts:
        layout = ET.parse(path).getroot()
        drawer = one((v for v in layout.iter() if v.get(NS+'id')=='@id/drawer_layout'), 'drawer')
        panel = one((v for v in drawer if v.get(NS+'id')=='@id/tab_view'), 'panel')
        require(panel.tag=='RelativeLayout' and drawer.tag.endswith('.DrawerLayout'), str(path))
        require(any(x.get(NS+'id')=='@id/tab_layout' and x.tag.endswith('.TabLayout') for x in panel)
                and any(x.get(NS+'id')=='@id/tab_content' for x in panel), 'Unexpected drawer structure')
    require('app_version' in read(root/'res/xml/settings_about.xml') and
            'about_screen' in read(root/'res/xml/settings.xml'), 'Unknown settings layout')
    dirs = [p for p in root.glob('smali*') if p.is_dir() and re.fullmatch(r'smali(?:_classes\d+)?',p.name)]
    def files(name):
        return [p/(name.replace('.','/')+'.smali') for p in dirs if (p/(name.replace('.','/')+'.smali')).exists()]
    path = one(files(MAIN), MAIN)
    source = read(path)
    require(re.search(r'^\.class public Lcom/alphainventor/filemanager/activity/MainActivity;$',source,re.M)
            and '.method public constructor <init>()V' in source, 'Cannot subclass this activity')
    require('Lmod/Windows;' not in source and not any((p/'mod').exists() for p in dirs), 'mod namespace conflict')
    point = resume_point(source)
    # Find the public close call guarded by the drawer-open check, even if R8 renamed it.
    cls = 'L'+drawer.tag.replace('.','/')+';->'
    methods = set()
    for block in source.split('.method '):
        if cls not in block:
            continue
        pairs = re.findall(re.escape(cls)+r'[\w$]+\(Landroid/view/View;\)Z.{0,510}?if-eqz.{0,410}?'
                           +re.escape(cls)+r'([\w$]+)\(Landroid/view/View;\)V',block,re.S)
        methods.update(pairs)
    close = one(methods, 'DrawerLayout close method')
    drawer_code = read(one(files(drawer.tag),'DrawerLayout'))
    require(re.search(r'^\.method public (?:final )?'+re.escape(close)+r'\(Landroid/view/View;\)V$',drawer_code,re.M),
            'Unknown drawer API')
    slots = ['Tab']+['Tab'+str(n) for n in range(2,17)]+['Split']
    for slot in slots:
        require(not files(BASE+'.activity.'+slot), 'Activity name collision: '+slot)
    last = max(1 if d.name=='smali' else int(d.name[13:]) for d in dirs)
    print(f'Compatible structure: {version} ({code}), {len(dirs)} DEX, {theme}, close={close}',flush=True)
    return dict(path=path, point=point, theme=theme, slots=slots, last=last,
                version=version, code=code, close=close,
                ids={k:resources[v] for k,v in IDS.items()})


def apply(root, info, args):
    if args.icon:
        extras.icon(root)
    if args.side_by_side:
        extras.coexist(root)
    path = info['path']
    source = read(path)
    at = resume_point(source)
    write(path,source[:at]+'\n\n    invoke-static/range {p0 .. p0}, Lmod/Windows;->resume(Landroid/app/Activity;)V'+source[at:])
    package = BASE+'.activity'
    folder = root/('smali_classes'+str(info['last']+1))/package.replace('.','/')
    folder.mkdir(parents=True)
    manifest = root/'AndroidManifest.xml'
    xml = read(manifest)
    require(xml.count('</application>')==1, 'Ambiguous application tag')
    parent = 'L'+MAIN.replace('.','/')+';'
    for name in info['slots']:
        write(folder/(name+'.smali'),f""".class public final L{package.replace('.','/')}/{name};
.super {parent}
.method public constructor <init>()V
    .locals 0
    invoke-direct {{p0}}, {parent}-><init>()V
    return-void
.end method
""")
        extra = ' android:excludeFromRecents="true" android:documentLaunchMode="always"' if name=='Split' else ''
        tag = f'<activity android:name="{package}.{name}" android:exported="false" android:resizeableActivity="true" android:theme="{info["theme"]}"{extra} />'
        xml = xml.replace('</application>',tag+'\n</application>')
    write(manifest,xml)
    meta = root/'apktool.yml'
    data = read(meta)
    version = info['version']+'\n'+CREDIT
    data = re.sub(r'^  versionName: .*$',lambda m:'  versionName: '+json.dumps(version,ensure_ascii=False),data,flags=re.M)
    code = args.version_code or info['code']+1
    require(info['code']<code<=2100000000,'Choose a higher --version-code')
    write(meta,re.sub(r'^  versionCode: .*$',f'  versionCode: {code}',data,flags=re.M))
    about = root/'res/xml/settings_about.xml'
    write(about,re.sub(r'(<Preference\s[^>]*android:key="app_version"[^>]*?)(?: app:singleLineTitle="\w+")?\s*/>',
                        lambda m:re.sub(r' app:singleLineTitle="\w+"','',m[1])+' app:singleLineTitle="false" />',read(about)))
    for path in (root/'res').glob('values*/strings.xml'):
        text = read(path)
        def label(m):
            require(not m[2].startswith('@'), 'Indirect label in '+str(path))
            return m[1]+m[2]+' · תמני אסלי</string>'
        updated = re.sub(r'(<string name="app_name">)([^<]*)</string>',label,text)
        if updated != text:
            write(path,updated)
    require('תמני אסלי' in read(root/'res/values/strings.xml'), 'No app label changed')
    host = 'package mod;\nfinal class Host {\n'
    for key,num in info['ids'].items():
        require(re.fullmatch(r'0x[0-9a-fA-F]{8}',num),'Bad resource ID')
        host += f'    static final int {key}={num};\n'
    host += '    static final String CLOSE="'+info['close']+'";\n}\n'
    return host
