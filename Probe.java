package modtest;
import android.app.*;
import android.graphics.*;
import android.graphics.drawable.*;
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
    void verifyLauncher(Context context) {
        Drawable icon=context.getApplicationInfo().loadIcon(context.getPackageManager());
        if (!(icon instanceof AdaptiveIconDrawable)) throw new AssertionError("Adaptive launcher missing");
        Drawable front=((AdaptiveIconDrawable)icon).getForeground().mutate();
        Bitmap image=Bitmap.createBitmap(432,432,Bitmap.Config.ARGB_8888);
        front.setBounds(0,0,432,432);
        front.draw(new Canvas(image));
        int top=image.getPixel(276,265), bottom=image.getPixel(276,311);
        android.util.Log.i("WindowProbe","Badge "+Integer.toHexString(top)+" / "+Integer.toHexString(bottom));
        if(Color.green(top)<170 || Color.green(bottom)>100 || Color.blue(bottom)<120)
            throw new AssertionError("Badge gradient");
        for(int x:new int[]{267,285}) for(int y:new int[]{279,297})
            if(image.getPixel(x,y)!=Color.WHITE) throw new AssertionError("Badge grid");
        if(image.getPixel(276,257)!=Color.WHITE) throw new AssertionError("Badge border");
    }

    View preferences(View view) {
        if (view.getClass().getName().endsWith("RecyclerView")) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) {
                View found=preferences(group.getChildAt(i));
                if(found!=null) return found;
            }
        }
        return null;
    }

    void verifyAbout(Context context,String base) {
        Activity settings=startActivitySync(new Intent().setClassName(context,base+"SettingsActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        SystemClock.sleep(1300);
        View root=settings.getWindow().getDecorView();
        runOnMainSync(()->preferences(root).scrollBy(0,50000));
        SystemClock.sleep(700);
        checkCredit(root,"Settings");
        runOnMainSync(()->{
            ViewGroup list=(ViewGroup)preferences(root);
            list.getChildAt(list.getChildCount()-1).performClick();
        });
        SystemClock.sleep(1400);
        checkCredit(root,"About");
        runOnMainSync(settings::finish);
        SystemClock.sleep(650);
    }

    void checkCredit(View root,String screen) {
        String credit="תוספת כרטיסיות, מסך מפוצל, מדף מסכים וחיפוש תוך כדי הקלדה קרדיט ל-תמני אסלי";
        TextView[] rows=new TextView[2];
        runOnMainSync(()->{
            rows[0]=(TextView)find(root,"משוגע שמח המדובר");
            rows[1]=(TextView)find(root,credit);
        });
        if(rows[0]==null || rows[0]!=rows[1])
            throw new AssertionError(screen+" does not show the full version name");
        TextView row=rows[0];
        String value=row.getText().toString();
        if(value.indexOf(credit)!=value.lastIndexOf(credit)) throw new AssertionError("Duplicate credit");
        {
            if(row==null || !row.isShown() || row.getLayout()==null)
                throw new AssertionError("Missing About row");
            android.text.Layout layout=row.getLayout();
            int last=layout.getLineCount()-1;
            if(layout.getEllipsisCount(last)>0 || layout.getLineEnd(last)!=row.length()
                    || layout.getHeight()>row.getHeight())
                throw new AssertionError("Clipped About row");
            android.util.Log.i("WindowProbe",screen+": "+value.replace((char)10,'|'));
        }
    }

    public void onStart() {
        Bundle b=new Bundle();
        try {
            Context c=getTargetContext();
            verifyLauncher(c);
            String base="com.alphainventor.filemanager.activity.";
            verifyAbout(c,base);
            String main=base+"MainActivity";
            a=startActivitySync(new Intent(Intent.ACTION_MAIN).setClassName(c,main).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            SystemClock.sleep(2500);
            shelf();
            click("+ כרטיסייה",base+"Tab");
            Activity tab=a;
            shelf();
            click("תצוגה מקדימה חלון ראשי",main);
            shelf();
            click("תצוגה מקדימה כרטיסייה 1",base+"Tab");
            if (a!=tab) throw new AssertionError("lost original tab instance");
            shelf();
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
