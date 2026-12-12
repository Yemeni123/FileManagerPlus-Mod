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
                if (a.findViewById(PANEL)!=null) resume(a);
            }).show();
    }

    // IDs in the pinned base APK. The existing drawer owns both the tabs and their content.
    static final int PANEL=0x7f0a047f, BODY=0x7f0a047d;
    static final String SPLIT="com.alphainventor.filemanager.activity.Split";
    static final Map<String,java.lang.ref.WeakReference<Activity>> live=new LinkedHashMap<>();

    static Activity lookup(String name) {
        java.lang.ref.WeakReference<Activity> ref=live.get(name);
        Activity a=ref==null ? null : ref.get();
        return a==null || a.isDestroyed() || a.isFinishing() ? null : a;
    }

    static void closeDrawer(Activity a) {
        View panel=a.findViewById(PANEL);
        Object drawer=panel.getParent();
        try {
            drawer.getClass().getMethod("f",View.class).invoke(drawer,panel);
        } catch (ReflectiveOperationException e) {
            android.util.Log.w("Windows","Cannot close drawer",e);
        }
    }

    static Button item(LinearLayout column,String label,Runnable action) {
        Button b=new Button(column.getContext(),null,android.R.attr.borderlessButtonStyle);
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setText(label);
        b.setSingleLine();
        b.setOnClickListener(v->action.run());
        int unit=Math.round(16*b.getResources().getDisplayMetrics().density);
        b.setPaddingRelative(unit,0,unit,0);
        column.addView(b,-1,unit*3);
        return b;
    }

    static void select(Activity a,String name) {
        Activity target=lookup(name);
        closeDrawer(a);
        if (target==a || target==null) return;
        try {
            if (target.getTaskId()!=a.getTaskId()) {
                ActivityManager manager=(ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE);
                for (ActivityManager.AppTask task:manager.getAppTasks()) {
                    if(task.getTaskInfo().persistentId==target.getTaskId()) {
                        task.moveToFront();
                        break;
                    }
                }
            }
            target.startActivity(new Intent().setClassName(target,name)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch(RuntimeException gone) { resume(a); }
    }

    static void launch(Activity a,String kind) {
        boolean split=SPLIT.equals(kind);
        if (split && Build.VERSION.SDK_INT<24) {
            Toast.makeText(a,"נדרש Android 7 ומעלה",Toast.LENGTH_LONG).show();
            return;
        }
        if (split && lookup(SPLIT)!=null) {select(a,SPLIT);return;}
        for (int n=1;n<=16;n++) {
            String name=kind+(n==1?"":String.valueOf(n));
            if (lookup(name)!=null) continue;
            closeDrawer(a);
            Intent i=new Intent().setClassName(a,name);
            if (split) i.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT|Intent.FLAG_ACTIVITY_NEW_TASK
                    |Intent.FLAG_ACTIVITY_MULTIPLE_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                    |Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            try { a.startActivity(i); }
            catch(RuntimeException e) { Toast.makeText(a,"לא ניתן לפתוח חלון",Toast.LENGTH_LONG).show(); }
            return;
        }
        Toast.makeText(a,"יש לסגור חלון לפני פתיחת חלון נוסף",Toast.LENGTH_LONG).show();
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

    static String label(String name) {
        if (MAIN.equals(name)) return "חלון ראשי";
        if (SPLIT.equals(name)) return "מסך מפוצל";
        boolean floating=name.startsWith(FLOAT);
        String suffix=name.substring((floating?FLOAT:TAB).length());
        return (floating?"חלון צף ":"כרטיסייה ")+(suffix.isEmpty()?"1":suffix);
    }

    public static void resume(Activity a) {
        RelativeLayout panel=a.findViewById(PANEL);
        if(panel==null) return;
        String current=a.getClass().getName();
        live.put(current,new java.lang.ref.WeakReference<>(a));
        panel.post(()->{
            if (lookup(current)!=a) return;
            SharedPreferences p=prefs(a);
            boolean floating=current.startsWith(FLOAT);
            if(floating && !p.getBoolean("2",false)) {a.finish();return;}
            View old=panel.findViewWithTag(BAR);
            if(old!=null) panel.removeView(old);
            ScrollView section=new ScrollView(a) {
                protected void onMeasure(int width,int height) {
                    int cap=((View)getParent()).getHeight()/2;
                    if(cap>0) height=MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST);
                    super.onMeasure(width,height);
                }
            };
            section.setId(View.generateViewId());
            section.setTag(BAR);
            section.setBackgroundResource(0x7f060437);
            LinearLayout column=new LinearLayout(a);
            column.setOrientation(LinearLayout.VERTICAL);
            section.addView(column,-1,-2);
            item(column,"הגדרות תוספות",()->options(a));
            if(floating) drag(a,item(column,"↔ הזזה",()->{}));
            if(!MAIN.equals(current)) item(column,"סגור חלון נוכחי",a::finish);
            if(p.getBoolean("1",false)) item(column,"+ כרטיסייה",()->launch(a,TAB));
            if(p.getBoolean("0",false) && !current.equals(SPLIT)) item(column,"פיצול",()->launch(a,SPLIT));
            if(p.getBoolean("2",false)) item(column,"חלון צף",()->launch(a,FLOAT));
            for(String name:new ArrayList<>(live.keySet())) {
                Activity target=lookup(name);
                if(target==null) {live.remove(name);continue;}
                Button b=item(column,(a==target?"● ":"")+label(name),()->select(a,name));
                if(!MAIN.equals(name)) b.setOnLongClickListener(v->{
                    new AlertDialog.Builder(a).setMessage("לסגור את "+label(name)+"?")
                        .setPositiveButton(android.R.string.ok,(d,i)->{
                            target.finish();
                            if(a!=target) resume(a);
                        }).setNegativeButton(android.R.string.cancel,null).show();
                    return true;
                });
            }
            RelativeLayout.LayoutParams lp=new RelativeLayout.LayoutParams(-1,-2);
            lp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            panel.addView(section,lp);
            View body=panel.findViewById(BODY);
            RelativeLayout.LayoutParams bodyParams=(RelativeLayout.LayoutParams)body.getLayoutParams();
            bodyParams.addRule(RelativeLayout.ABOVE,section.getId());
            body.setLayoutParams(bodyParams);
        });
    }
}
