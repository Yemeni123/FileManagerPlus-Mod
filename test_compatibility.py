"""Synthetic fixture. No application, SDK or signing key required."""
from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
import integrate as i


class TestAdapter(unittest.TestCase):
    def setUp(self):
        tmp=TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root=Path(tmp.name)

        def put(path, text):
            file=self.root/path
            file.parent.mkdir(exist_ok=True,parents=True)
            i.write(file,text)
            return file

        ns='xmlns:android="http://schemas.android.com/apk/res/android"'
        put('AndroidManifest.xml',f'<manifest {ns} package="{i.BASE}"><application android:theme="@style/Theme" android:label="@string/app_name"><activity android:name="{i.MAIN}"/></application></manifest>')
        put('apktool.yml','  minSdkVersion: 24\n  versionCode: 999\n  versionName: 9.9 sample credit\n')
        put('res/values/public.xml','<resources>'+''.join(
            '<public type="%s" name="%s" id="0x%08x"/>'%(*key.split('/'),0x7f101101+n)
            for n,key in enumerate(i.IDS.values()))+'</resources>')
        put('res/values/strings.xml','<resources><string name="app_name">Demo</string></resources>')
        put('res/xml/settings_about.xml','<Preference android:key="app_version" />')
        put('res/xml/settings.xml','about_screen')
        put('res/layout/activity_main.xml',f'<demo.DrawerLayout {ns} android:id="@id/drawer_layout"><RelativeLayout android:id="@id/tab_view"><demo.TabLayout android:id="@id/tab_layout"/><FrameLayout android:id="@id/tab_content"/></RelativeLayout></demo.DrawerLayout>')
        put('smali/demo/DrawerLayout.smali','.method public closeNew(Landroid/view/View;)V\n.end method')
        self.main=put('smali_classes7/'+i.MAIN.replace('.','/')+'.smali',""".class public Lcom/alphainventor/filemanager/activity/MainActivity;
.method public constructor <init>()V
.end method
.method protected onResume()V
    invoke-super {p0}, Lnew/base;->onResume()V
    return-void
.end method
.method public close()V
    invoke-virtual {v0, v1}, Ldemo/DrawerLayout;->isOpen(Landroid/view/View;)Z
    if-eqz v0, :skip
    invoke-virtual {v0, v1}, Ldemo/DrawerLayout;->closeNew(Landroid/view/View;)V
.end method
""")

    def test_future_structure(self):
        info=i.inspect(self.root)
        host=i.apply(self.root,info,SimpleNamespace(icon=False,side_by_side=False,version_code=None))
        self.assertIn('closeNew',host)
        self.assertIn('0x7f101101',host)
        self.assertEqual(i.read(self.main).count('Lmod/Windows;'),1)
        self.assertEqual(len(list((self.root/'smali_classes8').rglob('*.smali'))),17)
        self.assertIn('9.9 sample credit',i.read(self.root/'apktool.yml'))
        self.assertIn(i.CREDIT,i.read(self.root/'apktool.yml'))
        self.assertRaises(ValueError,i.inspect,self.root)

    def test_ambiguous_hook(self):
        i.write(self.main,i.read(self.main)+'\n.method public onResume()V\n.end method\n')
        self.assertRaises(ValueError,i.inspect,self.root)

    def test_missing_layout(self):
        (self.root/'res/layout/activity_main.xml').unlink()
        self.assertRaises(ValueError,i.inspect,self.root)


if __name__=='__main__':
    unittest.main()
