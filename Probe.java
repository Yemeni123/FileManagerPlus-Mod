package modtest;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;

public class Probe extends Instrumentation {
    public void onCreate(Bundle args) {start();}
    Activity a;
    View find(View v,String s) {
        if(s.contentEquals(String.valueOf(v.getContentDescription()))) return v;
        if(v instanceof TextView && ((TextView)v).getText().toString().contains(s)) return v;
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                View r=find(g.getChildAt(i),s);
                if(r!=null) return r;
            }
        }
        return null;
    }
    volatile Activity resumed;
    public void callActivityOnResume(Activity activity) {
        super.callActivityOnResume(activity);
        resumed=activity;
        android.util.Log.i("WindowProbe",activity+" task="+activity.getTaskId()+" "+activity.getIntent());
    }
    void shelf() {
        runOnMainSync(()->find(a.getWindow().getDecorView(),"מדף מסכים").performClick());
        SystemClock.sleep(400);
    }
    void click(String label,String target) {
        int previous=a.getTaskId();
        resumed=null;
        runOnMainSync(()->find(a.getWindow().getDecorView(),label).performClick());
        for(int n=0;n<80;n++) {
            SystemClock.sleep(100);
            Activity next=resumed;
            if(next==null || next==a || !next.getClass().getName().equals(target)) continue;
            if(!target.endsWith(".Split") && previous!=next.getTaskId())
                throw new AssertionError(label+" unexpected task "+previous);
            a=next;
            SystemClock.sleep(1400);
            return;
        }
        throw new AssertionError(label+" from "+previous+" resumed="+resumed);
    }
    public void onStart() {
        Bundle b=new Bundle();
        try {
            Context c=getTargetContext();
            String base="com.alphainventor.filemanager.activity.";
            String main=base+"MainActivity";
            a=startActivitySync(new Intent(Intent.ACTION_MAIN).setClassName(c,main).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            SystemClock.sleep(2500);
            click("+ כרטיסייה",base+"Tab");
            Activity tab=a;
            shelf();
            click("תצוגה מקדימה חלון ראשי",main);
            shelf();
            click("תצוגה מקדימה כרטיסייה 1",base+"Tab");
            if (a!=tab) throw new AssertionError("lost original tab instance");
            click("חלון צף",base+"Floating");
            shelf();
            Activity f=a;
            runOnMainSync(()->find(f.getWindow().getDecorView(),"סגור").performClick());
            SystemClock.sleep(1200);
            a=tab;
            SystemClock.sleep(1500);
            click("פיצול",base+"Split");
            b.putString("split",String.valueOf(a.isInMultiWindowMode()));
            b.putString("result","WINDOWS_OK");
            finish(-1,b);
        } catch(Throwable t) {
            b.putString("error",android.util.Log.getStackTraceString(t));
            finish(0,b);
        }
    }
}
