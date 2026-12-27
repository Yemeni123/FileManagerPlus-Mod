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

    static boolean internal(String name) {
        return MAIN.equals(name) || name.startsWith(TAB);
    }

    static ArrayList<String> internalWindows() {
        ArrayList<String> names=new ArrayList<>();
        if(lookup(MAIN)!=null) names.add(MAIN);
        for(String name:new ArrayList<>(live.keySet())) {
            if(name.startsWith(TAB) && lookup(name)!=null) names.add(name);
        }
        return names;
    }

    // Physical left/right directions, in a stable creation order; never wrap into split/freeform.
    static String adjacent(Activity a,int direction) {
        ArrayList<String> names=internalWindows();
        int current=names.indexOf(a.getClass().getName());
        int next=current+direction;
        return current>=0 && next>=0 && next<names.size()?names.get(next):null;
    }

    static void closeInternal(Activity a,String name) {
        if(!name.startsWith(TAB)) return;
        Activity target=lookup(name);
        if(target==null) return;
        if(target==a) {
            String next=adjacent(a,-1);
            if(next==null) next=adjacent(a,1);
            if(next!=null) select(a,next);
        }
        target.finish();
        live.remove(name);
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
            Activity source=target.getTaskId()==a.getTaskId()?a:target;
            source.startActivity(new Intent().setClassName(source,name)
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
        final Activity owner;
        Action(Activity a) {
            super(a,null,android.R.attr.borderlessButtonStyle);
            owner=a;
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
            if(prefs(owner).getBoolean("1",false)) {
                int count=internalWindows().size();
                ink.setStyle(Paint.Style.FILL);
                ink.setColor(0xff008577);
                c.drawCircle(18,18,7,ink);
                ink.setColor(Color.WHITE);
                ink.setTextSize(count>=10?8:10);
                ink.setTextAlign(Paint.Align.CENTER);
                c.drawText(String.valueOf(count),18,21.5f,ink);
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

    static TextView heading(Activity a,String label) {
        TextView text=new TextView(a);
        text.setText(label);
        text.setTextSize(16);
        text.setTextColor(a.getResources().getColor(0x7f06043c));
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setPadding(dp(text,12),0,dp(text,12),0);
        return text;
    }

    static Button managerButton(Activity a,String label,Runnable action) {
        Button b=new Button(a,null,android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setSingleLine();
        b.setTextColor(a.getResources().getColor(0x7f06043c));
        b.setPadding(dp(b,4),0,dp(b,4),0);
        b.setOnClickListener(v->action.run());
        return b;
    }

    static void showWindowManager(Activity a) {
        if(a.isFinishing() || a.isDestroyed()) return;
        closeDrawer(a);
        Dialog dialog=new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(0x7f060437);
        dialog.setContentView(root);
        renderWindowManager(a,dialog,root);
        Window w=dialog.getWindow();
        if(w==null) return;
        // An in-app preview must never remove the host's security flags.
        if((a.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE)!=0)
            w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        w.setLayout(-1,-1);
    }

    static void renderWindowManager(Activity a,Dialog dialog,LinearLayout root) {
        root.removeAllViews();
        ArrayList<String> names=internalWindows();
        String current=a.getClass().getName();
        LinearLayout header=new LinearLayout(a);
        root.addView(header,-1,dp(root,56));
        Button back=managerButton(a,"חזרה",dialog::dismiss);
        header.addView(back,dp(root,76),-1);
        TextView title=heading(a,"חלונות פתוחים ("+names.size()+")");
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1));

        HorizontalScrollView scroller=new HorizontalScrollView(a);
        scroller.setFillViewport(false);
        scroller.setHorizontalScrollBarEnabled(true);
        root.addView(scroller,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout cards=new LinearLayout(a);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setGravity(Gravity.CENTER_VERTICAL);
        // Stable physical direction even when the host is Hebrew/RTL.
        cards.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        cards.setPadding(dp(cards,12),dp(cards,12),dp(cards,12),dp(cards,12));
        scroller.addView(cards,-2,-1);
        final View[] activeCard={null};
        for(String name:names) {
            Activity target=lookup(name);
            if(target==null) continue;
            LinearLayout card=new LinearLayout(a);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(card,8),dp(card,8),dp(card,8),dp(card,8));
            android.graphics.drawable.GradientDrawable outline=new android.graphics.drawable.GradientDrawable();
            outline.setColor(a.getResources().getColor(0x7f06043f));
            outline.setCornerRadius(dp(card,12));
            outline.setStroke(dp(card,current.equals(name)?3:1),
                    current.equals(name)?0xff008577:0xff8a8a8a);
            card.setBackground(outline);
            int width=Math.min(dp(card,248), Math.max(dp(card,156),
                    a.getResources().getDisplayMetrics().widthPixels-dp(card,62)));
            LinearLayout.LayoutParams cardParams=new LinearLayout.LayoutParams(width,-1);
            cardParams.setMargins(dp(card,5),dp(card,8),dp(card,5),dp(card,8));
            cards.addView(card,cardParams);
            if(current.equals(name)) activeCard[0]=card;
            LinearLayout top=new LinearLayout(a);
            card.addView(top,-1,dp(card,46));
            TextView nameView=heading(a,(current.equals(name)?"✓ ":"")+label(name));
            nameView.setTextSize(14);
            nameView.setSingleLine(true);
            top.addView(nameView,new LinearLayout.LayoutParams(0,-1,1));
            if(!MAIN.equals(name)) {
                Button close=managerButton(a,"×",()->{
                    boolean active=target==a;
                    if(active) dialog.dismiss();
                    closeInternal(a,name);
                    if(!active) renderWindowManager(a,dialog,root);
                });
                close.setContentDescription("סגור "+label(name));
                close.setTextSize(24);
                top.addView(close,dp(card,46),-1);
            }
            Preview preview=new Preview(a,name);
            preview.setOnClickListener(v->{dialog.dismiss();select(a,name);});
            nameView.setOnClickListener(v->{dialog.dismiss();select(a,name);});
            card.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        }
        scroller.post(()->{
            View active=activeCard[0];
            if(active!=null && scroller.isAttachedToWindow())
                scroller.scrollTo(Math.max(0,active.getLeft()-dp(scroller,16)),0);
        });
        LinearLayout actions=new LinearLayout(a);
        root.addView(actions,-1,dp(root,58));
        Button add=managerButton(a,"+ חלון חדש",()->{dialog.dismiss();launch(a,TAB);});
        add.setEnabled(prefs(a).getBoolean("1",false));
        actions.addView(add,new LinearLayout.LayoutParams(0,-1,1));
        Button clear=managerButton(a,"סגור נוספים",()->{
            boolean onTab=current.startsWith(TAB);
            if(onTab) {
                dialog.dismiss();
                if(lookup(MAIN)!=null) select(a,MAIN);
            }
            // Only internal windows are closed; split/freeform have independent switches.
            for(String name:internalWindows()) {
                if(!name.startsWith(TAB)) continue;
                Activity target=lookup(name);
                if(target!=null) target.finish();
                live.remove(name);
            }
            if(!onTab) renderWindowManager(a,dialog,root);
        });
        clear.setEnabled(names.size()>(lookup(MAIN)!=null?1:0));
        actions.addView(clear,new LinearLayout.LayoutParams(0,-1,1));
        Button settings=managerButton(a,"הגדרות",()->{
            dialog.dismiss();
            showManagerSettings(a);
        });
        actions.addView(settings,new LinearLayout.LayoutParams(0,-1,1));
    }

    static void showManagerSettings(Activity a) {
        String[] labels={"כרטיסיות","מסך מפוצל","חלונות צפים"};
        String[] keys={"1","0","2"};
        String[] kinds={TAB,SPLIT,FLOAT};
        boolean[] checked=new boolean[keys.length];
        for(int i=0;i<keys.length;i++) checked[i]=prefs(a).getBoolean(keys[i],false);
        new AlertDialog.Builder(a).setTitle("הגדרות חלונות")
                .setMultiChoiceItems(labels,checked,(d,i,on)->{
                    prefs(a).edit().putBoolean(keys[i],on).apply();
                    if(!on) {
                        for(String name:new ArrayList<>(live.keySet())) {
                            if(!name.startsWith(kinds[i])) continue;
                            Activity target=lookup(name);
                            if(target==a) d.dismiss();
                            if(target!=null) target.finish();
                            live.remove(name);
                        }
                    }
                }).setPositiveButton("סיום",(d,i)->{if(!a.isFinishing()) showWindowManager(a);})
                .setNegativeButton(android.R.string.cancel,null).show();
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
        item(column,"ניהול חלונות ("+internalWindows().size()+")",()->showWindowManager(a));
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

    static final class SwipeCallback implements java.lang.reflect.InvocationHandler {
        final Activity owner;
        final Window.Callback delegate;
        float startX,startY;
        boolean tracking,consuming;
        int direction;
        SwipeCallback(Activity a,Window.Callback cb) { owner=a;delegate=cb; }

        boolean eligible(MotionEvent event) {
            if(!internal(owner.getClass().getName()) || !prefs(owner).getBoolean("1",false)
                    || internalWindows().size()<2 || !owner.hasWindowFocus()) return false;
            View focus=owner.getCurrentFocus();
            if(focus instanceof EditText) return false;
            ViewGroup drawer=owner.findViewById(DRAWER);
            View panel=owner.findViewById(PANEL);
            if(drawer==null || drawer.getChildCount()==0) return false;
            // Do not intercept drawer, toolbar, system-back edges or bottom action rows.
            Rect open=new Rect();
            if(panel!=null && panel.isShown() && panel.getGlobalVisibleRect(open)
                    && open.width()>dp(panel,16)) return false;
            View pane=drawer.getChildAt(0);
            Rect bounds=new Rect();
            if(!pane.getGlobalVisibleRect(bounds)) return false;
            int x=(int)event.getRawX(), y=(int)event.getRawY();
            return x>=bounds.left+dp(pane,30) && x<bounds.right-dp(pane,30)
                    && y>=bounds.top+dp(pane,100) && y<bounds.bottom-dp(pane,64);
        }

        boolean touch(MotionEvent e) {
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN) {
                tracking=eligible(e);
                consuming=false;
                direction=0;
                startX=e.getRawX();
                startY=e.getRawY();
            } else if(action==MotionEvent.ACTION_POINTER_DOWN) {
                tracking=false;
                direction=0;
            } else if(action==MotionEvent.ACTION_CANCEL) {
                boolean swallowed=consuming;
                tracking=consuming=false;
                direction=0;
                return swallowed || delegate.dispatchTouchEvent(e);
            } else if(action==MotionEvent.ACTION_MOVE && tracking && !consuming) {
                float dx=e.getRawX()-startX,dy=e.getRawY()-startY;
                int slop=ViewConfiguration.get(owner).getScaledTouchSlop();
                if(Math.abs(dy)>slop*2 && Math.abs(dy)>Math.abs(dx)) tracking=false;
                else if(e.getEventTime()-e.getDownTime()>android.view.ViewConfiguration.getLongPressTimeout()) tracking=false;
                else if(Math.abs(dx)>dp(owner.getWindow().getDecorView(),64)
                        && Math.abs(dx)>Math.abs(dy)*2f && e.getPointerCount()==1) {
                    direction=dx<0?1:-1;
                    if(adjacent(owner,direction)!=null) {
                        MotionEvent cancel=MotionEvent.obtain(e);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        try { delegate.dispatchTouchEvent(cancel); } finally { cancel.recycle(); }
                        consuming=true;
                    } else tracking=false;
                }
            } else if(action==MotionEvent.ACTION_UP) {
                boolean swallowed=consuming;
                float dx=e.getRawX()-startX,dy=e.getRawY()-startY;
                if(consuming && tracking && direction!=0 && e.getPointerCount()==1
                        && Math.abs(dx)>=dp(owner.getWindow().getDecorView(),64)
                        && Math.abs(dx)>Math.abs(dy)*1.5f && (dx<0?1:-1)==direction) {
                    String next=adjacent(owner,direction);
                    if(next!=null && prefs(owner).getBoolean("1",false)) select(owner,next);
                }
                tracking=consuming=false;
                direction=0;
                return swallowed || delegate.dispatchTouchEvent(e);
            }
            return consuming || delegate.dispatchTouchEvent(e);
        }

        public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] args) throws Throwable {
            if(method.getName().equals("dispatchTouchEvent") && args!=null && args.length==1
                    && args[0] instanceof MotionEvent) return touch((MotionEvent)args[0]);
            try { return method.invoke(delegate,args); }
            catch(java.lang.reflect.InvocationTargetException error) { throw error.getCause(); }
        }
    }

    static void installSwipe(Activity a) {
        if(!internal(a.getClass().getName())) return;
        Window w=a.getWindow();
        Window.Callback cb=w.getCallback();
        if(cb==null) return;
        if(java.lang.reflect.Proxy.isProxyClass(cb.getClass())
                && java.lang.reflect.Proxy.getInvocationHandler(cb) instanceof SwipeCallback) return;
        try {
            w.setCallback((Window.Callback)java.lang.reflect.Proxy.newProxyInstance(
                    Windows.class.getClassLoader(),new Class<?>[]{Window.Callback.class},
                    new SwipeCallback(a,cb)));
        } catch(RuntimeException e) {
            android.util.Log.w("Windows","Swipe unavailable; use window manager",e);
        }
    }

    public static void resume(Activity a) {
        RelativeLayout panel=a.findViewById(PANEL);
        if(panel==null) return;
        String current=a.getClass().getName();
        live.put(current,new java.lang.ref.WeakReference<>(a));
        installSwipe(a);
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
                    else if(prefs(a).getBoolean("1",false)) showWindowManager(a);
                    else showShelf(a);
                });
                action.setOnLongClickListener(v->{showShelf(a);return true;});
                bar.addView(action,new LinearLayout.LayoutParams(0,-1,1));
            }
            if(panel.findViewWithTag(SHELF)!=null) showShelf(a);
        });
    }
}

