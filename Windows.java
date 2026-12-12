package mod;

import android.app.*;
import android.graphics.*;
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
            .setMultiChoiceItems(names,values,(d,i,on) -> {
                p.edit().putBoolean(""+i,on).apply();
                if(!on) {
                    String prefix=i==0?SPLIT:i==1?TAB:FLOAT;
                    for(String key:new ArrayList<>(live.keySet())) {
                        if(key.startsWith(prefix)) {
                            Activity target=lookup(key);
                            if(target!=null) target.finish();
                        }
                    }
                }
            })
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
        dismissShelf(a);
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

    static final int TABS=0x7f0a047e, DRAWER=0x7f0a0171;
    static final String SHELF="מדף מסכים";
    static final String[] actions={SHELF,"+ כרטיסייה","פיצול","חלון צף"};
    static final String[] components={"",TAB,SPLIT,FLOAT};
    static final int[] switches={-1,1,0,2};

    static int dp(View v,int n) {
        return Math.round(n*v.getResources().getDisplayMetrics().density);
    }

    // Icons share the original row's 24 dp artwork size and theme colours.
    static class Action extends ImageButton {
        final int index;
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        Action(Activity a,int index) {
            super(a,null,android.R.attr.borderlessButtonStyle);
            this.index=index;
            setContentDescription(actions[index]);
            if(Build.VERSION.SDK_INT>=26) setTooltipText(actions[index]);
            setPadding(0,0,0,0);
        }
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            ink.setColor(getResources().getColor(0x7f06043c));
            ink.setAlpha(isSelected()?255:170);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(2);
            c.save();
            float unit=getResources().getDisplayMetrics().density;
            c.translate(getWidth()/2f-12*unit,getHeight()/2f-12*unit);
            c.scale(unit,unit);
            if(index==0) {
                for(int x:new int[]{3,14}) for(int y:new int[]{3,14})
                    c.drawRoundRect(x,y,x+7,y+7,1,1,ink);
            } else if(index==1) {
                c.drawRoundRect(3,4,21,20,2,2,ink);
                c.drawLine(7,12,17,12,ink);
                c.drawLine(12,7,12,17,ink);
            } else if(index==2) {
                c.drawRoundRect(2,4,22,20,1,1,ink);
                c.drawLine(12,4,12,20,ink);
            } else {
                c.drawRoundRect(3,3,16,15,1,1,ink);
                ink.setStyle(Paint.Style.FILL);
                c.drawRoundRect(8,9,22,21,1,1,ink);
            }
            c.restore();
            if(isSelected()) {
                ink.setStyle(Paint.Style.FILL);
                ink.setColor(0xff008577);
                c.drawRect(0,getHeight()-dp(this,4),getWidth(),getHeight(),ink);
            }
        }
    }

    // Draw the file pane only, never the drawer or another preview. No bitmap or disk cache.
    static class Preview extends View {
        final String key;
        Preview(Activity a,String name) {
            super(a);
            key=name;
            setContentDescription("תצוגה מקדימה "+label(name));
            setBackgroundResource(0x7f06043f);
            setOnClickListener(v->select(a,key));
        }
        protected void onDraw(Canvas canvas) {
            Activity target=lookup(key);
            if(target==null || (target.getWindow().getAttributes().flags
                    & WindowManager.LayoutParams.FLAG_SECURE)!=0) return;
            ViewGroup drawer=target.findViewById(DRAWER);
            if(drawer==null || drawer.getChildCount()==0) return;
            View source=drawer.getChildAt(0);
            if(source.getWidth()==0 || source.getHeight()==0 || source.findViewById(PANEL)!=null) return;
            float scale=Math.min((float)getWidth()/source.getWidth(),(float)getHeight()/source.getHeight());
            int state=canvas.save();
            try {
                canvas.translate((getWidth()-source.getWidth()*scale)/2,0);
                canvas.scale(scale,scale);
                source.draw(canvas);
            } finally { canvas.restoreToCount(state); }
        }
    }

    static void dismissShelf(Activity a) {
        RelativeLayout panel=a.findViewById(PANEL);
        View shelf=panel.findViewWithTag(SHELF);
        if(shelf!=null) panel.removeView(shelf);
        panel.findViewById(BODY).setVisibility(View.VISIBLE);
        LinearLayout bar=panel.findViewWithTag(BAR);
        if(bar!=null) bar.getChildAt(1).setSelected(false);
    }

    static void showShelf(Activity a) {
        RelativeLayout panel=a.findViewById(PANEL);
        LinearLayout bar=panel.findViewWithTag(BAR);
        dismissShelf(a);
        ScrollView shelf=new ScrollView(a);
        shelf.setTag(SHELF);
        shelf.setBackgroundResource(0x7f060437);
        LinearLayout column=new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        shelf.addView(column,-1,-2);
        item(column,"הגדרות תוספות",()->options(a));
        String current=a.getClass().getName();
        if(current.startsWith(FLOAT)) drag(a,item(column,"↔ הזזה",()->{}));
        if(!MAIN.equals(current)) item(column,"סגור חלון נוכחי",a::finish);
        LinearLayout row=null;
        int count=0;
        for(String name:new ArrayList<>(live.keySet())) {
            Activity target=lookup(name);
            if(target==null) {live.remove(name);continue;}
            if(count++%2==0) {
                row=new LinearLayout(a);
                column.addView(row,-1,-2);
            }
            LinearLayout tile=new LinearLayout(a);
            tile.setOrientation(LinearLayout.VERTICAL);
            int gap=dp(tile,4);
            tile.setPadding(gap,gap,gap,gap);
            row.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
            row.setWeightSum(2);
            Preview preview=new Preview(a,name);
            tile.addView(preview,-1,dp(tile,138));
            Button b=item(tile,(a==target?"● ":"")+label(name),()->select(a,name));
            b.setPadding(0,0,0,0);
            b.setGravity(Gravity.CENTER);
            b.setTextColor(a.getResources().getColor(0x7f06043c));
            if(!MAIN.equals(name)) {
                View.OnLongClickListener close=v->{
                    new AlertDialog.Builder(a).setMessage("לסגור את "+label(name)+"?")
                        .setPositiveButton(android.R.string.ok,(d,i)->{
                            target.finish();
                            if(a!=target) showShelf(a);
                        }).setNegativeButton(android.R.string.cancel,null).show();
                    return true;
                };
                b.setOnLongClickListener(close);
                preview.setOnLongClickListener(close);
            }
        }
        RelativeLayout.LayoutParams lp=new RelativeLayout.LayoutParams(-1,-1);
        lp.addRule(RelativeLayout.BELOW,bar.getId());
        panel.findViewById(BODY).setVisibility(View.INVISIBLE);
        panel.addView(shelf,lp);
        bar.getChildAt(1).setSelected(true);
    }

    static void bindOriginal(Activity a,ViewGroup tabs) {
        if(tabs.getChildCount()==0 || !(tabs.getChildAt(0) instanceof ViewGroup)) return;
        ViewGroup strip=(ViewGroup)tabs.getChildAt(0);
        for(int i=0;i<strip.getChildCount();i++) {
            strip.getChildAt(i).setOnTouchListener((v,e)->{
                if(e.getAction()==MotionEvent.ACTION_DOWN) dismissShelf(a);
                return false;
            });
        }
    }

    public static void resume(Activity a) {
        RelativeLayout panel=a.findViewById(PANEL);
        if(panel==null) return;
        String current=a.getClass().getName();
        live.put(current,new java.lang.ref.WeakReference<>(a));
        panel.post(()->{
            if(lookup(current)!=a) return;
            if((current.startsWith(TAB) && !prefs(a).getBoolean("1",false)) ||
               (current.equals(SPLIT) && !prefs(a).getBoolean("0",false)) ||
               (current.startsWith(FLOAT) && !prefs(a).getBoolean("2",false))) {a.finish();return;}
            if(current.startsWith(FLOAT)) {
                if(panel.findViewWithTag(BAR)==null) drag(a,new View(a));
            }
            ViewGroup tabs=panel.findViewById(TABS);
            if(panel.findViewWithTag(BAR)==null) {
                LinearLayout bar=new LinearLayout(a);
                bar.setId(View.generateViewId());
                bar.setTag(BAR);
                bar.setBackgroundResource(0x7f080098);
                int height=tabs.getLayoutParams().height;
                panel.removeView(tabs);
                panel.addView(bar,0,new RelativeLayout.LayoutParams(-1,height));
                bar.addView(tabs,new LinearLayout.LayoutParams(0,-1,3));
                View body=panel.findViewById(BODY);
                RelativeLayout.LayoutParams lp=(RelativeLayout.LayoutParams)body.getLayoutParams();
                lp.addRule(RelativeLayout.BELOW,bar.getId());
                body.setLayoutParams(lp);
                for(int i=0;i<actions.length;i++) {
                    final int index=i;
                    Action action=new Action(a,i);
                    action.setOnClickListener(v->{
                        if(index==0) {
                            if(panel.findViewWithTag(SHELF)!=null) dismissShelf(a);
                            else showShelf(a);
                        } else if(!prefs(a).getBoolean(""+switches[index],false)) options(a);
                        else launch(a,components[index]);
                    });
                    bar.addView(action,new LinearLayout.LayoutParams(0,-1,1));
                }
            }
            bindOriginal(a,tabs);
            if(panel.findViewWithTag(SHELF)!=null) showShelf(a);
        });
    }
}
