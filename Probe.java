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
    void click(String label,String target) {
        int previous=a.getTaskId();
        resumed=null;
        runOnMainSync(()->find(a.getWindow().getDecorView(),label).performClick());
        for(int n=0;n<80;n++) {
            SystemClock.sleep(100);
            Activity next=resumed;
            if(next==null || next==a || !next.getClass().getName().equals(target)) continue;
            if(target.endsWith("MainActivity") && previous==next.getTaskId())
                throw new AssertionError(label+" same task "+previous);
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
            SharedPreferences p=c.getSharedPreferences("mod_features",0);
            p.edit().putBoolean("0",true).putBoolean("1",true).putBoolean("2",true).commit();
            a=startActivitySync(new Intent(Intent.ACTION_MAIN).setClassName(c,main).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            SystemClock.sleep(2500);
            click("+ כרטיסייה",main);
            click("חלון צף",base+"Floating");
            Activity f=a;
            runOnMainSync(()->find(f.getWindow().getDecorView(),"סגור").performClick());
            SystemClock.sleep(1200);
            a=startActivitySync(new Intent().setClassName(c,main).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
            SystemClock.sleep(1500);
            click("פיצול",main);
            b.putString("split",String.valueOf(a.isInMultiWindowMode()));
            b.putString("result","WINDOWS_OK");
            finish(-1,b);
        } catch(Throwable t) {
            b.putString("error",android.util.Log.getStackTraceString(t));
            finish(0,b);
        }
    }
}
