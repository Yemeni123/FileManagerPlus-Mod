package mod;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class Windows {
    static final String MAIN = "com.alphainventor.filemanager.activity.MainActivity";
    static final String TAB = "com.alphainventor.filemanager.activity.Tab";
    static final String FLOAT = "com.alphainventor.filemanager.activity.Floating";
    static final String BAR = "mod.window.bar";
    static final String[] names = {"מסך מפוצל","כרטיסיות","חלונות צפים"};

    static SharedPreferences prefs(Activity a) {
        return a.getSharedPreferences("mod_features",0);
    }

    public static void settings(Activity a, View toolbar) {
        toolbar.post(() -> {
            try {
                Menu menu = (Menu) toolbar.getClass().getMethod("getMenu").invoke(toolbar);
                MenuItem item = menu.add("הגדרות תוספות");
                item.setOnMenuItemClickListener(i -> { options(a); return true; });
                item.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
            } catch (ReflectiveOperationException e) {
                toolbar.setOnLongClickListener(v -> { options(a); return true; });
            }
        });
    }

    static void options(Activity a) {
        SharedPreferences p = prefs(a);
        boolean[] values = new boolean[3];
        for (int i=0;i<3;i++) values[i]=p.getBoolean(""+i,false);
        new AlertDialog.Builder(a).setTitle("הגדרות תוספות")
            .setMultiChoiceItems(names,values,(d,i,on) -> p.edit().putBoolean(""+i,on).apply())
            .setPositiveButton("סיום",null)
            .setOnDismissListener(d -> {
                String name=a.getClass().getName();
                if (MAIN.equals(name) || TAB.equals(name)) resume(a);
            }).show();
    }

    static Button button(LinearLayout row,String label,Runnable action) {
        Button b = new Button(row.getContext());
        b.setText(label);
        b.setSingleLine();
        b.setOnClickListener(v -> action.run());
        row.addView(b,-2,-1);
        return b;
    }

    static void launch(Activity a, boolean floating, boolean split) {
        if (split && Build.VERSION.SDK_INT<24) {
            Toast.makeText(a,"נדרש Android 7 ומעלה",Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent().setClassName(a,floating ? FLOAT : TAB);
        if (!floating) i.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        if (split) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        try { a.startActivity(i); }
        catch (RuntimeException e) {
            Toast.makeText(a,"לא ניתן לפתוח חלון",Toast.LENGTH_LONG).show();
        }
    }

    static void drag(Activity a,View handle) {
        Window w=a.getWindow();
        w.setLayout((int)(a.getResources().getDisplayMetrics().widthPixels*.88),
                    (int)(a.getResources().getDisplayMetrics().heightPixels*.70));
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        handle.setOnTouchListener(new View.OnTouchListener() {
            float x,y;
            public boolean onTouch(View v,MotionEvent e) {
                WindowManager.LayoutParams p=w.getAttributes();
                if (e.getAction()==0) {
                    x=e.getRawX()-p.x;
                    y=e.getRawY()-p.y;
                } else if (e.getAction()==2) {
                    p.x=Math.round(e.getRawX()-x);
                    p.y=Math.round(e.getRawY()-y);
                    w.setAttributes(p);
                }
                return true;
            }
        });
    }

    public static void resume(Activity a) {
        ViewGroup content=a.findViewById(android.R.id.content);
        content.post(() -> {
            if (a.isFinishing() || a.isDestroyed() || content.getChildCount()==0) return;
            SharedPreferences p=prefs(a);
            boolean split=p.getBoolean("0",false), tabs=p.getBoolean("1",false);
            boolean floats=p.getBoolean("2",false), floating=FLOAT.equals(a.getClass().getName());
            if (floating && !floats) { a.finish(); return; }
            View old=content.findViewWithTag(BAR);
            View body=content.getChildAt(0);
            FrameLayout.LayoutParams bodyParams=(FrameLayout.LayoutParams)body.getLayoutParams();
            int baseline=bodyParams.bottomMargin;
            if (old!=null) {
                baseline=(Integer)old.getTag(0x7f0fffff);
                content.removeView(old);
            }
            int h=Math.round(48*a.getResources().getDisplayMetrics().density);
            HorizontalScrollView scroll=new HorizontalScrollView(a);
            scroll.setTag(BAR);
            scroll.setTag(0x7f0fffff,baseline);
            scroll.setFillViewport(true);
            LinearLayout row=new LinearLayout(a);
            scroll.addView(row,-2,-1);
            if (floating) {
                drag(a,button(row,"↔ הזזה",()->{}));
                button(row,"סגור",a::finish);
            }
            if (!floating) {
                button(row,split || tabs || floats ? "תוספות" : "הגדרות תוספות",()->options(a));
                if (tabs) button(row,"+ כרטיסייה",()->launch(a,false,false));
                if (split) button(row,"פיצול",()->launch(a,false,true));
            }
            if (floats) button(row,"חלון צף",()->launch(a,true,false));
            if (tabs && !floating) {
                ActivityManager manager=(ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE);
                List<ActivityManager.AppTask> tasks=new ArrayList<>();
                Map<ActivityManager.AppTask,ActivityManager.RecentTaskInfo> records=new HashMap<>();
                for (ActivityManager.AppTask task:manager.getAppTasks()) {
                    try { records.put(task,task.getTaskInfo()); tasks.add(task); }
                    catch (IllegalArgumentException gone) { continue; }
                }
                Collections.sort(tasks,(x,y)->Integer.compare(records.get(x).persistentId,records.get(y).persistentId));
                int n=0;
                for (ActivityManager.AppTask task:tasks) {
                    ActivityManager.RecentTaskInfo info=records.get(task);
                    ComponentName c=info.baseIntent.getComponent();
                    if (c==null || (!MAIN.equals(c.getClassName()) && !TAB.equals(c.getClassName()))) continue;
                    boolean current=info.persistentId==a.getTaskId();
                    Button b=button(row,(current?"● ":"")+"כרטיסייה "+(++n),()->{
                        try { task.moveToFront(); } catch (IllegalArgumentException gone) { resume(a); }
                    });
                    if (current) b.setOnLongClickListener(v->{
                        new AlertDialog.Builder(a).setMessage("לסגור כרטיסייה זו?")
                            .setPositiveButton(android.R.string.ok,(d,i)->a.finishAndRemoveTask())
                            .setNegativeButton(android.R.string.cancel,null).show();
                        return true;
                    });
                }
            }
            bodyParams.bottomMargin=baseline+h;
            body.setLayoutParams(bodyParams);
            content.addView(scroll,new FrameLayout.LayoutParams(-1,h,Gravity.BOTTOM));
        });
    }
}
