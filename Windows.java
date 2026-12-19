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
    static final String FLOAT = "com.alphainventor.filemanager.activity.Float";
    static final String BAR = "mod.window.bar";
    static SharedPreferences prefs(Activity a) {
        return a.getSharedPreferences("mod_features",0);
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
        if (panel==null || panel.getParent()==null) return;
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
        String key=SPLIT.equals(kind)?"0":FLOAT.equals(kind)?"2":"1";
        if (!prefs(a).getBoolean(key,false)) return;
        boolean split=SPLIT.equals(kind);
        boolean floating=FLOAT.equals(kind);
        if (floating && (Build.VERSION.SDK_INT<24 || !a.getPackageManager().hasSystemFeature("android.software.freeform_window_management"))) {
            Toast.makeText(a,"המכשיר אינו תומך בחלונות חופשיים",Toast.LENGTH_LONG).show(); return;
        }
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
            if (floating) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK|Intent.FLAG_ACTIVITY_NEW_DOCUMENT);
            if (split) i.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT|Intent.FLAG_ACTIVITY_NEW_TASK
                    |Intent.FLAG_ACTIVITY_MULTIPLE_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                    |Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            try {
                if (floating) {
                    ActivityOptions options=ActivityOptions.makeBasic();
                    android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();
                    options.setLaunchBounds(new Rect(m.widthPixels/10,m.heightPixels/5,m.widthPixels*9/10,m.heightPixels*4/5));
                    a.startActivity(i,options.toBundle());
                } else a.startActivity(i);
            }
            catch(RuntimeException e) { Toast.makeText(a,"לא ניתן לפתוח חלון",Toast.LENGTH_LONG).show(); }
            return;
        }
        Toast.makeText(a,"יש לסגור חלון לפני פתיחת חלון נוסף",Toast.LENGTH_LONG).show();
    }

    static String label(String name) {
        if (MAIN.equals(name)) return "חלון ראשי";
        if (SPLIT.equals(name)) return "מסך מפוצל";
        if (name.startsWith(FLOAT)) return "חלון צף "+(name.equals(FLOAT)?"1":name.substring(FLOAT.length()));
        String suffix=name.substring(TAB.length());
        return "כרטיסייה "+(suffix.isEmpty()?"1":suffix);
    }

    static final int TABS=0x7f0a047e, DRAWER=0x7f0a0171;
    static final String SHELF="מדף מסכים";
    static int dp(View v,int n) {
        return Math.round(n*v.getResources().getDisplayMetrics().density);
    }

    // Icons share the original row's 24 dp artwork size and theme colours.
    static class Action extends ImageButton {
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        Action(Activity a) {
            super(a,null,android.R.attr.borderlessButtonStyle);
            setContentDescription(SHELF);
            if(Build.VERSION.SDK_INT>=26) setTooltipText(SHELF);
            setPadding(0,0,0,0);
        }
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            ink.setColor(getResources().getColor(0x7f06043c));
            ink.setAlpha(isSelected()?255:80);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(2);
            c.save();
            float unit=getResources().getDisplayMetrics().density;
            c.translate(getWidth()/2f-12*unit,getHeight()/2f-12*unit);
            c.scale(unit,unit);
            for(int x:new int[]{3,14}) for(int y:new int[]{3,14})
                c.drawRoundRect(x,y,x+7,y+7,1,1,ink);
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
        if(panel==null) return;
        View shelf=panel.findViewWithTag(SHELF);
        if(shelf!=null) panel.removeView(shelf);
        View body=panel.findViewById(BODY);
        if(body!=null) body.setVisibility(View.VISIBLE);
        LinearLayout bar=panel.findViewWithTag(BAR);
        if(bar!=null && bar.getChildCount()>=2) {
            bar.getChildAt(1).setSelected(false);
            bar.getChildAt(0).setAlpha(1f);
            bar.invalidate();
        }
    }

    static void feature(Activity a,LinearLayout column,String title,String action,String kind,String key) {
        LinearLayout line=new LinearLayout(a);
        column.addView(line,-1,dp(column,52));
        Switch toggle=new Switch(a);
        toggle.setText(title);
        toggle.setTextColor(a.getResources().getColor(0x7f06043c));
        toggle.setChecked(prefs(a).getBoolean(key,false));
        toggle.setPaddingRelative(dp(column,8),0,dp(column,6),0);
        toggle.setSwitchPadding(dp(column,4));
        line.addView(toggle,new LinearLayout.LayoutParams(0,-1,1));
        Button button=new Button(a);
        button.setText(action);
        button.setSingleLine();
        button.setPadding(0,0,0,0);
        button.setEnabled(toggle.isChecked());
        button.setOnClickListener(v->launch(a,kind));
        line.addView(button,dp(column,104),-1);
        toggle.setOnCheckedChangeListener((v,on)->{
            prefs(a).edit().putBoolean(key,on).apply();
            button.setEnabled(on);
            if(!on) {
                for(String name:new ArrayList<>(live.keySet())) {
                    if(!name.startsWith(kind)) continue;
                    Activity target=lookup(name);
                    if(target!=null) target.finish();
                }
                if(!a.isFinishing()) column.post(()->{
                    if(!a.isDestroyed() && column.isAttachedToWindow()) showShelf(a);
                });
            }
        });
    }

    static void showShelf(Activity a) {
        RelativeLayout panel=a.findViewById(PANEL);
        if(panel==null) return;
        LinearLayout bar=panel.findViewWithTag(BAR);
        if(bar==null || bar.getChildCount()<2 || panel.findViewById(BODY)==null) return;
        dismissShelf(a);
        ScrollView shelf=new ScrollView(a);
        shelf.setTag(SHELF);
        shelf.setBackgroundResource(0x7f060437);
        LinearLayout column=new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        shelf.addView(column,-1,-2);
        String current=a.getClass().getName();
        feature(a,column,"כרטיסיות","+ כרטיסייה",TAB,"1");
        feature(a,column,"מסך מפוצל","פיצול",SPLIT,"0");
        feature(a,column,"חלונות צפים","פתיחה",FLOAT,"2");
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
        bar.getChildAt(0).setAlpha(.45f);
        bar.invalidate();
    }

    // Observe touches before TabLayout dispatches them to its current (recycled) children.
    static final class DrawerBar extends LinearLayout {
        final Activity owner;
        DrawerBar(Activity a) { super(a); owner=a; }
        public boolean dispatchTouchEvent(MotionEvent e) {
            View tabs=getChildAt(0);
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN && getChildAt(1).isSelected()
                    && e.getX()>=tabs.getLeft() && e.getX()<tabs.getRight())
                dismissShelf(owner);
            return super.dispatchTouchEvent(e);
        }
        protected boolean drawChild(Canvas c,View child,long time) {
            if(child!=getChildAt(0) || !getChildAt(1).isSelected())
                return super.drawChild(c,child,time);
            int state=c.save();
            try {
                c.clipRect(child.getLeft(),child.getTop(),child.getRight(),child.getBottom()-dp(this,4));
                return super.drawChild(c,child,time);
            } finally { c.restoreToCount(state); }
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
               (current.startsWith(FLOAT) && !prefs(a).getBoolean("2",false))) {
                a.finish();
                return;
            }
            ViewGroup tabs=panel.findViewById(TABS);
            if(panel.findViewWithTag(BAR)==null) {
                if(tabs==null || tabs.getParent()!=panel || panel.findViewById(BODY)==null) return;
                LinearLayout bar=new DrawerBar(a);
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
                Action action=new Action(a);
                action.setOnClickListener(v->{
                    if(panel.findViewWithTag(SHELF)!=null) dismissShelf(a);
                    else showShelf(a);
                });
                bar.addView(action,new LinearLayout.LayoutParams(0,-1,1));
            }
            if(panel.findViewWithTag(SHELF)!=null) showShelf(a);
        });
    }
}
