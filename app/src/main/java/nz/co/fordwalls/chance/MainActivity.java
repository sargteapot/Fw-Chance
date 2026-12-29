package nz.co.fordwalls.chance;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.function.BooleanSupplier;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.DateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;

public class MainActivity extends Activity {
    private final int BG=0xff101925, CARD=0xff19283a, TEXT=0xfff4f7ff, MUTED=0xffaabbd0, FIELD=0xff101c2a, SECONDARY=0xff2a3d52;
    private int accent=0xff62b9ff;
    private static final int WHEEL_RANDOM=3,WHEEL_SPECIFIC=4,OTHER_TOOL=5,WHEEL_SEQUENCE=6;
    private LinearLayout root,content,nav;
    private String screen="Home";
    private String alarmTimerId="",alarmEvent="",savedWheelId="",taskId="",taskEvent="",seenAlarmEvent="";
    private boolean wheelAnimating=false,explicitWidgetLaunch=false;
    private String selectedSequenceId="";
    private int widgetDiceCount=0,widgetDiceSides=0;
    private TextView taskCountdown;
    private Runnable wheelWaitRefresh;
    private int taskHistoryFilter=0,taskHistoryLimit=50;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<String,TextView> statusViews=new HashMap<>(),runViews=new HashMap<>();
    private boolean visible=false;
    private String timerSnapshot="";
    private final Runnable ticker=new Runnable(){public void run(){
        if(!visible)return;
        ArrayList<JSONObject> list=TimerStore.timers(MainActivity.this);TimerStore.expireDueRuns(MainActivity.this,list,System.currentTimeMillis());WheelWait.tick(MainActivity.this);
        if(wheelWaitRefresh!=null&&!wheelAnimating)wheelWaitRefresh.run();
        if(maybeFocusAlarm(list,false)){handler.postDelayed(this,1000);return;}
        if("Timers".equals(screen)){
            String snapshot=list.toString();if(!snapshot.equals(timerSnapshot)){show("Timers");}
            for(JSONObject t:list){TextView v=statusViews.get(t.optString("id"));if(v!=null)v.setText(timerStatus(t));TextView r=runViews.get(t.optString("id"));if(r!=null)r.setText(runStatus(t));}
        }
        if("Task".equals(screen)){JSONObject t=TimerStore.find(TimerStore.timers(MainActivity.this),taskId);
            if(t==null)show("Timers");
            else if(!"task".equals(t.optString("state"))||!taskEvent.equals(t.optString("event"))){if(!t.optString("lastOutcome").isEmpty())openOutcome(taskId);else show("Timers");}
            else if(taskCountdown!=null)taskCountdown.setText(timerStatus(t));
        }
        if("Alarm".equals(screen)){JSONObject t=TimerStore.find(list,alarmTimerId);if(t==null||!alarmEvent.equals(t.optString("event")))show("Timers");}
        handler.postDelayed(this,1000);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        TimerStore.createChannels(this);
        if(b!=null){selectedSequenceId=b.getString("selectedSequenceId","");widgetDiceCount=b.getInt("widgetDiceCount",0);widgetDiceSides=b.getInt("widgetDiceSides",0);screen=b.getString("screen","Home");taskId=b.getString("taskId","");taskEvent=b.getString("taskEvent","");alarmTimerId=b.getString("alarmId","");alarmEvent=b.getString("alarmEvent","");savedWheelId=b.getString("savedWheelId","");taskHistoryFilter=b.getInt("historyFilter",0);seenAlarmEvent=b.getString("seenAlarmEvent","");}
        if(!Arrays.asList("Home","Timers","History","Settings","Task","Outcome","Task history","Alarm","Alarm wheel","Saved wheels","Saved spin","Wheel","Cards","Sequence run","Wheel sequences","Sequence","Widgets","Number","Dice","Picker","Coin","Shuffle","Teams","Colours").contains(screen))screen="Home";
        show(screen);if(b==null&&getIntent().getData()!=null)routeIntent(getIntent());
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("selectedSequenceId",selectedSequenceId);b.putInt("widgetDiceCount",widgetDiceCount);b.putInt("widgetDiceSides",widgetDiceSides);b.putString("screen",screen);b.putString("taskId",taskId);b.putString("taskEvent",taskEvent);b.putString("alarmId",alarmTimerId);b.putString("alarmEvent",alarmEvent);b.putString("savedWheelId",savedWheelId);b.putInt("historyFilter",taskHistoryFilter);b.putString("seenAlarmEvent",seenAlarmEvent);super.onSaveInstanceState(b);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);routeIntent(i);}
    private void routeIntent(Intent i){Uri u=i.getData();
        if(u!=null&&"shortcut".equals(u.getHost())){
            try{TimerStore.restore(this,false);explicitWidgetLaunch=true;openShortcut(ShortcutTarget.parse(i.getStringExtra(ChanceWidget.TARGET)));}
            catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());show("Widgets");}
            return;
        }
        if(u!=null&&u.getPathSegments().size()==2){String id=u.getPathSegments().get(0),event=u.getPathSegments().get(1);
            if("alarm".equals(u.getHost())){JSONObject t=TimerStore.find(TimerStore.timers(this),id);if(t!=null&&event.equals(t.optString("event"))){if(!(focusPage(screen)&&id.equals(focusId())&&event.equals(seenAlarmEvent)))openAlarm(t);return;}}
            if("wheelwait".equals(u.getHost())){if("sequence".equals(id))show("Sequence run");else if("scratch".equals(id))show("Wheel");else{savedWheelId=id;show("Saved spin");}return;}
            if("wheel".equals(u.getHost())){openAlarmWheel(id,event);return;}
            if("task".equals(u.getHost())){openTask(id,event);return;}
            if("outcome".equals(u.getHost())){openOutcome(id);return;}
        }if(!maybeFocusAlarm(TimerStore.timers(this),true))show("Timers");
    }
    private boolean focusPage(String page){return Arrays.asList("Alarm","Alarm wheel","Task","Outcome").contains(page);}
    private String focusId(){return ("Task".equals(screen)||"Outcome".equals(screen))?taskId:alarmTimerId;}
    private boolean maybeFocusAlarm(List<JSONObject> list,boolean resume){
        if(!TimerStore.fullScreenEnabled(this))return false;
        JSONObject newest=TimerStore.newestAlarm(this,list,System.currentTimeMillis());if(newest==null)return false;
        String event=newest.optString("event"),id=newest.optString("id");
        if(focusPage(screen)&&id.equals(focusId())){
            // Never interrupt the wheel animation or the task-to-outcome transition.
            if("Alarm wheel".equals(screen)&&wheelAnimating||"Task".equals(screen)||event.equals("Outcome".equals(screen)?seenAlarmEvent:alarmEvent))return false;
        }
        if(!resume&&event.equals(seenAlarmEvent))return false;
        openAlarm(newest);return true;
    }
    private void openAlarm(JSONObject t){
        String id=t.optString("id"),event=t.optString("event");seenAlarmEvent=event;
        switch(t.optString("state")){case "task":openTask(id,event);return;case "wheel":openAlarmWheel(id,event);return;default:break;}
        if((t.optBoolean("failureNotice")||t.optBoolean("successNotice"))&&event.equals(t.optString("lastOutcomeEvent"))&&!t.optString("lastOutcome").isEmpty()){openOutcome(id);return;}
        alarmTimerId=id;alarmEvent=event;show("Alarm");
    }
    private void openTask(String id,String event){taskId=id;taskEvent=event;seenAlarmEvent=event;show("Task");}
    private void openOutcome(String id){taskId=id;JSONObject t=TimerStore.find(TimerStore.timers(this),id);if(t!=null)seenAlarmEvent=t.optString("lastOutcomeEvent");show("Outcome");}
    private void openAlarmWheel(String id,String event){alarmTimerId=id;alarmEvent=event;seenAlarmEvent=event;show("Alarm wheel");}
    @Override protected void onResume(){
        super.onResume();visible=true;TimerStore.restore(this,false);
        JSONObject wheelTimer="Alarm wheel".equals(screen)?TimerStore.find(TimerStore.timers(this),alarmTimerId):null;
        if(explicitWidgetLaunch){
            JSONObject pending=TimerStore.newestAlarm(this,TimerStore.timers(this),System.currentTimeMillis());if(pending!=null)seenAlarmEvent=pending.optString("event");explicitWidgetLaunch=false;
        }else if("Alarm wheel".equals(screen)&&(wheelTimer==null||!"wheel".equals(wheelTimer.optString("state"))||!alarmEvent.equals(wheelTimer.optString("event")))){
            if(wheelTimer!=null&&TimerStore.needsAttention(wheelTimer))openAlarm(wheelTimer);else show("Timers");
        }else if(!maybeFocusAlarm(TimerStore.timers(this),true)&&Arrays.asList("Timers","Settings","Saved wheels","Saved spin","Sequence run","Wheel","Alarm wheel").contains(screen))show(screen);
        ChanceWidget.updateAll(this);handler.removeCallbacks(ticker);handler.post(ticker);
    }
    @Override protected void onPause(){visible=false;handler.removeCallbacks(ticker);ChanceWidget.updateAll(this);super.onPause();}
    @Override public void onBackPressed(){if(Arrays.asList("Edit timer","Alarm","Alarm wheel","Task","Outcome").contains(screen))show("Timers");else if("Task history".equals(screen))show("History");else if("Saved spin".equals(screen)||"Edit wheel".equals(screen)||"Edit collection".equals(screen))show("Saved wheels");else if("Edit sequence".equals(screen)||"Sequence run".equals(screen)||"Sequence".equals(screen))show("Wheel sequences");else if("Wheel sequences".equals(screen))show("Saved wheels");else if("Saved wheels".equals(screen))show("Wheel");else if(!"Home".equals(screen))show("Home");else super.onBackPressed();}
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private android.content.SharedPreferences prefs(){return TimerStore.prefs(this);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);return t;
    }
    private void space(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void weight(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));}
    private RippleDrawable ripple(int colour,int radius){return new RippleDrawable(ColorStateList.valueOf(0x35ffffff),bg(colour,radius),bg(0xffffffff,radius));}
    private Button button(String s,boolean primary,Runnable click){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?BG:TEXT);
        b.setMinHeight(dp(48));b.setPadding(dp(10),dp(5),dp(10),dp(5));b.setBackground(ripple(primary?accent:SECONDARY,12));
        b.setOnClickListener(v->{try{click.run();}catch(IllegalArgumentException e){error(e.getMessage());}catch(IllegalStateException e){error(e.getMessage());}});return b;
    }
    private void action(LinearLayout l,String s,Runnable click){space(l,10);l.addView(button(s,true,click));}
    private void secondary(LinearLayout l,String s,Runnable click){space(l,8);l.addView(button(s,false,click));}
    private void error(String message){Toast.makeText(this,message==null?"Check the inputs":message,Toast.LENGTH_LONG).show();}
    private LinearLayout card(LinearLayout p){LinearLayout l=col();l.setPadding(dp(16),dp(16),dp(16),dp(16));l.setBackground(bg(CARD,18));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);p.addView(l,lp);return l;}
    private void heading(LinearLayout p,String title,String subtitle){p.addView(text(title,26,TEXT,true));if(!subtitle.isEmpty()){space(p,4);p.addView(text(subtitle,14,MUTED,false));}space(p,12);}
    private EditText field(LinearLayout p,String label,String value,int type,boolean multi){
        TextView caption=text(label,13,MUTED,true);p.addView(caption);EditText e=new EditText(this);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTextSize(16);
        e.setSingleLine(!multi);e.setInputType(type|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
        e.setId(View.generateViewId());caption.setLabelFor(e.getId());e.setMinHeight(dp(48));
        if(multi){e.setMinLines(3);e.setMaxLines(8);e.setGravity(Gravity.TOP);}
        e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setBackground(bg(FIELD,11));e.setText(value);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(5);lp.bottomMargin=dp(12);
        boolean signed=(type & InputType.TYPE_MASK_CLASS)==InputType.TYPE_CLASS_NUMBER && (type & InputType.TYPE_NUMBER_FLAG_SIGNED)!=0;
        if(signed){
            LinearLayout r=row();p.addView(r,lp);e.setMinWidth(0);r.addView(e,new LinearLayout.LayoutParams(0,-2,1));spaceHorizontal(r);
            Button sign=button("±",false,()->{
                e.setText(Chance.toggleSign(val(e)));e.setSelection(e.length());
            });
            sign.setTextSize(24);sign.setContentDescription("Change sign of "+label+" between positive and negative");
            r.addView(sign,new LinearLayout.LayoutParams(dp(52),dp(48)));
        }else p.addView(e,lp);
        return e;
    }
    private EditText str(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_TEXT,false);}
    private EditText num(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_NUMBER,false);}
    private EditText signedNum(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED,false);}
    private void signHint(LinearLayout p){p.addView(text("Tap ± to switch between positive and negative.",13,MUTED,false));space(p,8);}
    private EditText multiline(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_TEXT,true);}
    private CheckBox check(LinearLayout p,String label,boolean value){CheckBox c=new CheckBox(this);c.setText(label);c.setTextColor(TEXT);c.setTextSize(15);c.setMinHeight(dp(48));c.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,MUTED}));c.setChecked(value);p.addView(c);return c;}
    private Spinner choice(LinearLayout p,String label,String[] options,int selected){
        p.addView(text(label,13,MUTED,true));Spinner s=new Spinner(this);
        ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,options){
            @Override public View getView(int position,View convert,android.view.ViewGroup parent){TextView t=text(getItem(position)+" ▾",16,TEXT,true);t.setPadding(dp(8),dp(7),dp(8),dp(7));return t;}
            @Override public View getDropDownView(int position,View convert,android.view.ViewGroup parent){TextView t=text(getItem(position),16,TEXT,false);t.setBackgroundColor(CARD);t.setPadding(dp(16),dp(15),dp(16),dp(15));return t;}
        };
        s.setPopupBackgroundDrawable(bg(CARD,12));s.setContentDescription(label);s.setAdapter(a);s.setSelection(Math.max(0,Math.min(selected,options.length-1)));s.setBackground(ripple(FIELD,10));s.setPadding(dp(9),dp(8),dp(9),dp(8));p.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));space(p,10);return s;
    }
    private String val(EditText e){return e.getText().toString().trim();}
    private long number(EditText e,long min,long max){try{long n=Long.parseLong(val(e));if(n<min||n>max)throw new NumberFormatException();return n;}catch(NumberFormatException ex){throw new IllegalArgumentException("Enter a whole number from "+min+" to "+max);}}
    private int count(EditText e,int max){return (int)number(e,1,max);}
    private String saved(String key,String fallback){return prefs().getString("tool."+key,fallback);}
    private void remember(String key,String value){prefs().edit().putString("tool."+key,value).apply();}
    private void copy(String s){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("FW Chance",s));error("Copied");}
    private void result(TextView t,String tool,String s){t.setText(s);TimerStore.history(this,tool,s);if(prefs().getBoolean("haptics",true))t.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
    private TextView resultBox(LinearLayout l){TextView t=text("Ready",30,TEXT,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(22),dp(12),dp(22));t.setTextIsSelectable(true);t.setBackground(bg(FIELD,16));l.addView(t,new LinearLayout.LayoutParams(-1,-2));secondary(l,"Copy result",()->{if("Ready".contentEquals(t.getText())){error("Generate a result first");return;}copy(t.getText().toString());});return t;}
    private void show(String destination){
        if(!"Dice".equals(destination)){widgetDiceCount=0;widgetDiceSides=0;}
        if(!"Alarm wheel".equals(destination))wheelAnimating=false;screen=destination;wheelWaitRefresh=null;statusViews.clear();runViews.clear();boolean focused=focusPage(destination);
        boolean lockScreen=focused&&TimerStore.fullScreenEnabled(this);
        if(Build.VERSION.SDK_INT>=27){setShowWhenLocked(lockScreen);setTurnScreenOn(lockScreen);}else if(lockScreen)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        if(focused)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        accent=prefs().getBoolean("red",false)?0xffff7c85:0xff62b9ff;
        root=col();root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});}
        LinearLayout header=row();header.setPadding(dp(18),dp(10),dp(18),dp(10));
        if(!Arrays.asList("Home","Timers","History","Settings").contains(destination)){Button back=button("‹",false,()->onBackPressed());back.setContentDescription("Back");header.addView(back,new LinearLayout.LayoutParams(dp(42),dp(42)));spaceHorizontal(header);}
        TextView brand=text("FW",19,accent,true);header.addView(brand);TextView title=text(" CHANCE",19,TEXT,true);header.addView(title);
        View filler=new View(this);header.addView(filler,new LinearLayout.LayoutParams(0,1,1));TextView sub=text(destination,13,MUTED,true);sub.setMaxLines(1);sub.setMaxWidth(dp(105));sub.setEllipsize(android.text.TextUtils.TruncateAt.END);header.addView(sub);
        if(currentShortcut()!=null&&!"Dice".equals(destination)){spaceHorizontal(header);Button widget=button("▦",false,()->addWidget(currentShortcut()));widget.setContentDescription("Add to home screen for "+destination);header.addView(widget,new LinearLayout.LayoutParams(dp(40),dp(42)));}
        root.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=col();content.setPadding(dp(18),dp(10),dp(18),dp(16));scroll.addView(content,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        nav=row();nav.setPadding(dp(8),dp(7),dp(8),dp(7));nav.setBackgroundColor(CARD);
        for(String tab:new String[]{"Home","Timers","History","Settings"}){
            boolean active=tab.equals(destination)||("Home".equals(tab)&&!Arrays.asList("Timers","History","Settings","Edit timer","Alarm wheel","Task","Outcome","Task history").contains(destination))||("Timers".equals(tab)&&Arrays.asList("Edit timer","Alarm","Alarm wheel","Task","Outcome").contains(destination))||("History".equals(tab)&&"Task history".equals(destination));
            TextView v=text(tab,13,active?BG:MUTED,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setPadding(0,dp(13),0,dp(13));v.setBackground(ripple(active?accent:CARD,12));v.setOnClickListener(w->show(tab));v.setContentDescription(tab+(active?", selected":""));weight(nav,v);
        }if(!focused)root.addView(nav);setContentView(root);
        root.requestApplyInsets();
        switch(destination){
            case "Home":home();break;case "Timers":timersPage();break;case "History":historyPage();break;case "Settings":settingsPage();break;
            case "Number":numberTool();break;case "Dice":diceTool();break;case "Wheel":wheelTool();break;
            case "Alarm":alarmPage();break;case "Task":taskPage();break;case "Outcome":outcomePage();break;case "Task history":taskHistoryPage();break;
            case "Wheel sequences":sequencesPage();break;case "Sequence run":manualSequencePage();break;case "Saved wheels":savedWheelsPage();break;case "Saved spin":savedSpinPage();break;case "Alarm wheel":alarmWheelPage();break;
            case "Widgets":widgetsPage();break;case "Sequence":sequenceShortcutPage();break;
            case "Picker":pickerTool();break;case "Shuffle":listTool("Shuffle");break;case "Teams":listTool("Teams");break;
            case "Coin":coinTool();break;case "Colours":colourTool();break;case "Cards":cardTool();break;
        }
    }
    private void addWidget(ShortcutTarget target){
        Intent setup=new Intent(this,WidgetConfigureActivity.class);if(target!=null)setup.putExtra(ChanceWidget.TARGET,target.json().toString());startActivity(setup);
    }
    private ShortcutTarget currentShortcut(){
        if("Saved spin".equals(screen)&&!savedWheelId.isEmpty()){WheelStore.Choice w=WheelStore.choice(WheelStore.read(this),savedWheelId);return w==null?null:new ShortcutTarget("wheel",w.id,w.name);}
        if("Sequence".equals(screen)&&!selectedSequenceId.isEmpty()){JSONObject cfg=WheelSequence.definition(this,selectedSequenceId);return cfg==null?null:new ShortcutTarget("sequence",selectedSequenceId,cfg.optString("name"));}
        if("Sequence run".equals(screen)){JSONObject run=WheelSequence.manual(this);if(run!=null&&!run.optString("sequenceId").isEmpty())return new ShortcutTarget("sequence",run.optString("sequenceId"),run.optString("name"));}
        return Arrays.asList(ShortcutTarget.TOOLS).contains(screen)?ShortcutTarget.tool(screen):null;
    }
    private void openShortcut(ShortcutTarget target){
        if(!target.available(WheelStore.read(this),WheelSequence.read(this),ChanceWidget.timers(this)))throw new IllegalArgumentException("That destination was removed. Choose another widget destination.");
        widgetDiceCount=0;widgetDiceSides=0;
        switch(target.kind){
            case "tool":if("New timer".equals(target.id))timerEditor(null);else show(target.id);return;
            case "dice":widgetDiceCount=target.count;widgetDiceSides=target.sides;show("Dice");return;
            case "wheel":
                if(target.id.endsWith(":both")&&WheelStore.choice(WheelStore.read(this),target.id)==null){
                    WheelStore.Choice w=WheelStore.chooseAlarm(WheelStore.read(this),new JSONArray().put(target.id),Chance.RNG);if(w==null){show("Saved wheels");error("No eligible Add or Remove stock for this collection");return;}savedWheelId=w.id;
                }else savedWheelId=target.id;
                show("Saved spin");return;
            case "sequence":
                selectedSequenceId=target.id;
                if(ShortcutTarget.resumeSequence(target,WheelSequence.manual(this)))show("Sequence run");else show("Sequence");return;
            case "timer":
                JSONObject timer=TimerStore.find(TimerStore.timers(this),target.id);
                if(TimerStore.needsAttention(timer))openAlarm(timer);else timerEditor(timer);return;
            default:throw new IllegalArgumentException("Unknown widget destination");
        }
    }
    private void widgetsPage(){
        heading(content,"Widgets & shortcuts","One tap opens the tool, wheel, dice preset or sequence you choose.");LinearLayout c=card(content);
        if(!ChanceWidget.supported(this)&&!HomeShortcut.canPin(this)){c.addView(text("Home-screen additions are unavailable on this device.",15,MUTED,false));return;}
        action(c,"Add to home screen",()->addWidget(null));c.addView(text("You can also long-press your home screen → Widgets → FW Chance shortcut. If direct widget placement is unavailable, the add screen offers a shortcut icon. Use the small menu on a widget to change its destination or name.",14,MUTED,false));
        c.addView(text("Dice presets open ready to roll. Sequence widgets resume their matching active run or show that sequence's Start screen. Widgets keep existing wheel waits and stock rules.",14,MUTED,false));
        android.appwidget.AppWidgetManager widgetManager=android.appwidget.AppWidgetManager.getInstance(this);
        int[] widgetIds=widgetManager==null?new int[0]:widgetManager.getAppWidgetIds(new ComponentName(this,ChanceWidget.class));
        for(int id:widgetIds){
            JSONObject cfg=ChanceWidget.config(this,id);String name="Choose destination";
            try{ShortcutTarget target=ShortcutTarget.parse(cfg.optJSONObject("target"));name=ShortcutTarget.widgetTitle(cfg.optString("label"),target,WheelStore.read(this),WheelSequence.read(this),ChanceWidget.timers(this));}catch(IllegalArgumentException ignored){}
            LinearLayout item=card(content);item.addView(text(name,18,TEXT,true));secondary(item,"Change widget",()->startActivity(ChanceWidget.setup(this,id)));
        }
    }
    private void sequenceShortcutPage(){
        JSONObject cfg=WheelSequence.definition(this,selectedSequenceId);
        if(cfg==null){heading(content,"Sequence unavailable","");action(content,"Choose a sequence",()->show("Wheel sequences"));return;}
        heading(content,cfg.optString("name"),"Wheel sequence");LinearLayout c=card(content);List<JSONObject> stages=WheelSequence.rows(WheelSequence.arr(cfg,"stages"));
        for(int i=0;i<stages.size();i++)c.addView(text(WheelSequence.stageName(stages.get(i),i),16,TEXT,true));
        JSONObject run=WheelSequence.manual(this);
        if(run!=null&&!run.optBoolean("done")&&selectedSequenceId.equals(run.optString("sequenceId")))action(c,"Resume sequence",()->show("Sequence run"));
        action(c,"Start sequence",()->startSequence(cfg));secondary(c,"Edit sequence",()->editSequence(cfg));secondary(c,"Add to home screen",()->addWidget(new ShortcutTarget("sequence",cfg.optString("id"),cfg.optString("name"))));
    }
    private void home(){
        heading(content,"Tools","");
        LinearLayout hero=card(content);hero.setBackground(bg(0xff203b53,20));
        hero.addView(text("Random timers",24,TEXT,true));space(hero,6);
        int active=0;for(JSONObject t:TimerStore.timers(this))if("running".equals(t.optString("state"))||"waiting".equals(t.optString("state"))||"task".equals(t.optString("state"))||"wheel".equals(t.optString("state")))active++;
        hero.addView(text(active+" active • Works in the background",14,MUTED,false));action(hero,"Manage timers",()->show("Timers"));secondary(hero,"Home-screen widgets",()->show("Widgets"));
        String[][] items={{"#","Number","Any range"},{"⚄","Dice","Roll dice"},{"◉","Wheel","Spin the wheel"},{"✓","Picker","Pick an item"},{"◒","Coin","Heads or tails"},{"↝","Shuffle","Random order"},{"♟","Teams","Make groups"},{"◈","Colours","Palettes"},{"♠","Cards","Draw cards"},{"◉","Wheel sequences","Chain saved wheels"}};
        for(int i=0;i<items.length;i+=2){
            LinearLayout rr=row();rr.setGravity(Gravity.TOP);content.addView(rr);for(int j=i;j<Math.min(i+2,items.length);j++){
                String[] item=items[j];LinearLayout tile=col();tile.setPadding(dp(16),dp(15),dp(16),dp(15));tile.setBackground(ripple(CARD,18));
                TextView mark=text(item[0],30,accent,true);mark.setGravity(Gravity.CENTER_VERTICAL);tile.addView(mark,new LinearLayout.LayoutParams(-1,dp(37)));
                space(tile,5);tile.addView(text(item[1],19,TEXT,true));tile.addView(text(item[2],13,MUTED,false));tile.setMinimumHeight(dp(116));tile.setOnClickListener(v->show(item[1]));tile.setContentDescription(item[1]+": "+item[2]);weight(rr,tile);
                if(j==i&&j+1<items.length)spaceHorizontal(rr);
            }if(i+1==items.length){spaceHorizontal(rr);weight(rr,new View(this));}space(content,10);
        }
    }
    private String duration(long ms){long s=Math.max(0,ms/1000),d=s/86400,h=(s/3600)%24,m=(s/60)%60;return (d>0?d+"d ":"")+(h>0?h+"h ":"")+(m>0?m+"m ":"")+(s%60)+"s";}
    private String timerStatus(JSONObject t){
        String state=t.optString("state");long now=System.currentTimeMillis();
        if("task".equals(state)){
            boolean hidden=t.optBoolean("taskHidden"),active=TimerStore.inHours(t,now);
            return AlarmPolicy.taskStatus(hidden,active,hidden?"":active?duration(TimerStore.activeRemaining(t,now)):nextOpening(t,now));
        }
        if("scheduled".equals(state))return "Starts "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(t.optLong("startAt")));
        if("running".equals(state)&&!TimerStore.inHours(t,now))return "Off hours • Resumes "+nextOpening(t,now);
        if("running".equals(state)){
            if(!t.optBoolean("hidden")&&t.optBoolean("runLimited")&&t.optLong("runEnd")>0&&t.optLong("due")>=t.optLong("runEnd"))return t.optBoolean("runFinalAlert")&&TimerStore.inHours(t,t.optLong("runEnd"))?"Final alert at run end":"No more alerts before run ends";
            return t.optBoolean("hidden")?"Running • Countdown hidden":"Next alert in "+duration(TimerStore.activeRemaining(t,now))+(t.optBoolean("activeHours")?" active time":"");
        }
        if("wheel".equals(state)&&WheelWait.has(WheelWait.state(t)))return WheelWait.status(WheelWait.state(t),now)+" • "+t.optString("wheelName");
        if("wheel".equals(state))return "Wheel ready • "+t.optString("wheelName")+" • "+t.optInt("spinsLeft")+" spins left";
        if("waiting".equals(state))return "Awaiting acknowledgement • "+t.optString("result");
        if("paused".equals(state))return AlarmPolicy.pausedStatus(t.optBoolean("hidden"),duration(t.optLong("remaining")));
        if(t.optBoolean("runEnded"))return "Stopped • Run duration ended";
        if(t.optBoolean("toolEnded"))return "Stopped • Tool supply exhausted";
        if(t.optBoolean("wheelEnded"))return TimerStore.finiteWheelExhausted(this,t)?"Stopped • Wheel exhausted":"Stopped • Wheel run ended";
        return TimerStore.quotaExhausted(t)?"Quota reached • Reset to restart":"Stopped";
    }
    private String runStatus(JSONObject t){
        String state=t.optString("state");long now=System.currentTimeMillis();
        if("stopped".equals(state))return t.optBoolean("runEnded")?"Run finished":"";
        if("scheduled".equals(state))return "Run begins at scheduled start";
        if(TimerStore.runExpired(t,now))return TimerStore.needsAttention(t)?"Run ended • Finish current round":"Run ended";
        if(t.optBoolean("hidden"))return "paused".equals(state)?(TimerStore.clockEnd(t)?"Paused • End time fixed":"Run duration paused • Hidden"):"Run duration hidden";
        return "Run time left: "+duration(TimerStore.runRemaining(t,now))+("paused".equals(state)?(TimerStore.clockEnd(t)?" • End time fixed":" • Paused"):"");
    }
    private String clock(int minute){
        java.time.LocalTime t=java.time.LocalTime.of(minute/60,minute%60);
        return t.format(java.time.format.DateTimeFormatter.ofPattern(android.text.format.DateFormat.is24HourFormat(this)?"HH:mm":"h:mm a",Locale.getDefault()));
    }
    private void clockButton(LinearLayout parent,int[] minute,String description){
        final Button[] b={null};
        b[0]=button(clock(minute[0]),false,()->new TimePickerDialog(this,(v,h,m)->{minute[0]=h*60+m;b[0].setText(clock(minute[0]));},minute[0]/60,minute[0]%60,android.text.format.DateFormat.is24HourFormat(this)).show());
        b[0].setContentDescription(description);parent.addView(b[0]);
    }
    private String dateText(LocalDate day){return day.format(DateTimeFormatter.ofPattern("d MMM yyyy",Locale.getDefault()));}
    private LocalDate initialScheduleDate(JSONObject t,String key,long existing){
        String saved=t.optString(key);
        if(!saved.isEmpty())try{return LocalDate.parse(saved);}catch(java.time.DateTimeException ignored){}
        if(existing>0)return LocalDate.parse(RunDuration.dateAt(existing,ZoneId.systemDefault()));
        return LocalDate.now();
    }
    private String configuredClock(JSONObject t,String dateKey,String minuteKey,int fallback){
        String date=t.optString(dateKey);
        if(!date.isEmpty())try{return dateText(LocalDate.parse(date))+" • "+clock(t.optInt(minuteKey,fallback));}catch(java.time.DateTimeException ignored){}
        return clock(t.optInt(minuteKey,fallback));
    }
    private String runEndClockLabel(JSONObject t){
        if(TimerStore.liveRun(t)){
            long end=TimerStore.displayedClockEnd(t);
            if(end>0)return DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(end));
        }
        return configuredClock(t,"endDate","endMinute",1080);
    }
    private void dateTimeButtons(LinearLayout parent,LocalDate[] date,int[] minute,String label){
        LinearLayout controls=row();parent.addView(controls);
        LinearLayout dayCol=col(),timeCol=col();weight(controls,dayCol);spaceHorizontal(controls);weight(controls,timeCol);
        dayCol.addView(text("Date",13,MUTED,true));timeCol.addView(text("Time",13,MUTED,true));
        final Button[] b={null};
        b[0]=button(dateText(date[0]),false,()->{
            LocalDate selected=date[0];
            DatePickerDialog dialog=new DatePickerDialog(this,(v,y,m,d)->{
                date[0]=LocalDate.of(y,m+1,d);b[0].setText(dateText(date[0]));
            },selected.getYear(),selected.getMonthValue()-1,selected.getDayOfMonth());
            dialog.show();
        });
        b[0].setContentDescription("Choose "+label+" date");dayCol.addView(b[0]);
        clockButton(timeCol,minute,"Choose "+label+" time");
    }
    private String nextOpening(JSONObject t,long now){
        return DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(TimerStore.hours(t).nextActive(now)));
    }
    private String scheduleSummary(JSONObject t){
        if(!t.optBoolean("activeHours"))return "Always active";
        int from=t.optInt("activeFrom",360),to=t.optInt("activeTo",1080),mask=t.optInt("activeDays",127);
        String[] names={"Mon","Tue","Wed","Thu","Fri","Sat","Sun"};ArrayList<String> days=new ArrayList<>();
        for(int i=0;i<7;i++)if((mask&(1<<i))!=0)days.add(names[i]);
        String span=from==to?"All day":clock(from)+" – "+clock(to)+(from>to?" (overnight)":"");
        return (mask==127?"Every day":mask==31?"Weekdays":mask==96?"Weekends":String.join(" ",days))+" • "+span;
    }
    private final class ScheduleEditor {
        final CheckBox enabled;final int[] start={360},end={1080},mask={127};
        final LinearLayout options;final Button[] dayButtons=new Button[7];final TextView summary;
        ScheduleEditor(LinearLayout parent,JSONObject old){
            enabled=check(parent,"Restrict active hours",old.optBoolean("activeHours"));
            start[0]=old.optInt("activeFrom",360);end[0]=old.optInt("activeTo",1080);mask[0]=old.optInt("activeDays",127);
            options=col();parent.addView(options);
            LinearLayout timeRow=row();options.addView(timeRow);
            LinearLayout first=col(),last=col();weight(timeRow,first);spaceHorizontal(timeRow);weight(timeRow,last);
            first.addView(text("From",13,MUTED,true));last.addView(text("Until",13,MUTED,true));
            timeButton(first,start);timeButton(last,end);
            space(options,12);options.addView(text("Active days",15,TEXT,true));space(options,7);
            String[] names={"Mon","Tue","Wed","Thu","Fri","Sat","Sun"};
            String[] full={"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
            for(int i=0;i<7;i+=4){
                LinearLayout r=row();options.addView(r);
                for(int j=0;j<4;j++){
                    int index=i+j;
                    if(j>0)spaceHorizontal(r);
                    if(index>=7){weight(r,new View(MainActivity.this));continue;}
                    Button b=button(names[index],false,()->{mask[0]^=1<<index;refresh();});b.setContentDescription(full[index]);dayButtons[index]=b;weight(r,b);
                }space(options,6);
            }
            LinearLayout presets=row();options.addView(presets);weight(presets,button("Every day",false,()->{mask[0]=127;refresh();}));spaceHorizontal(presets);weight(presets,button("Weekdays",false,()->{mask[0]=31;refresh();}));spaceHorizontal(presets);weight(presets,button("Weekends",false,()->{mask[0]=96;refresh();}));
            summary=text("",14,MUTED,false);space(options,8);options.addView(summary);
            options.addView(text("Countdowns pause outside these hours, including task time limits. An overnight window belongs to the day it starts. Matching times mean all day.",13,MUTED,false));
            enabled.setOnCheckedChangeListener((b,v)->options.setVisibility(v?View.VISIBLE:View.GONE));
            options.setVisibility(enabled.isChecked()?View.VISIBLE:View.GONE);refresh();
        }
        void timeButton(LinearLayout p,int[] minute){
            final Button[] b={null};
            b[0]=button(clock(minute[0]),false,()->new TimePickerDialog(MainActivity.this,(v,h,m)->{minute[0]=h*60+m;b[0].setText(clock(minute[0]));refresh();},minute[0]/60,minute[0]%60,android.text.format.DateFormat.is24HourFormat(MainActivity.this)).show());
            b[0].setContentDescription("Choose time");p.addView(b[0]);
        }
        void refresh(){
            for(int i=0;i<7;i++){
                Button b=dayButtons[i];boolean active=(mask[0]&(1<<i))!=0;
                b.setSelected(active);b.setTextColor(active?BG:TEXT);b.setBackground(ripple(active?accent:SECONDARY,12));
            }
            if(summary!=null){
                if(mask[0]==0)summary.setText("Choose at least one active day");
                else if(start[0]==end[0])summary.setText("All day on selected days");
                else if(start[0]>end[0])summary.setText("Overnight • Ends the following morning");
                else summary.setText("Only between "+clock(start[0])+" and "+clock(end[0]));
            }
        }
        void save(JSONObject item,long maxReminder,long maxTask){
            if(enabled.isChecked()){
                long now=System.currentTimeMillis();
                ActiveHours hours=new ActiveHours(true,start[0],end[0],mask[0],java.time.ZoneId.systemDefault());
                // Prevent pathological schedules (for example one minute a week with a 30-day timer).
                if(hours.advance(now,Math.max(maxReminder,maxTask))-now>365L*86400000L)
                    throw new IllegalArgumentException("This schedule would take over one year. Choose a wider active window or shorter interval.");
            }
            TimerStore.put(item,"activeHours",enabled.isChecked());TimerStore.put(item,"activeFrom",start[0]);TimerStore.put(item,"activeTo",end[0]);TimerStore.put(item,"activeDays",mask[0]==0?127:mask[0]);
        }
    }
    private void permissionCard(){
        if(TimerStore.exact(this)&&TimerStore.notifications(this))return;
        LinearLayout c=card(content);c.addView(text("Alarm permissions",17,TEXT,true));
        if(!TimerStore.notifications(this)){c.addView(text("Notifications are disabled; timer alerts cannot appear.",14,MUTED,false));secondary(c,"Enable notifications",this::requestNotifications);}
        if(!TimerStore.exact(this)){c.addView(text("Exact alarm access is off. Android may delay alerts while idle.",14,MUTED,false));secondary(c,"Allow exact alarms",this::requestExact);}
    }
    private void requestNotifications(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},42);
        }else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if("Timers".equals(screen)||"Settings".equals(screen))show(screen);}
    private void requestExact(){if(Build.VERSION.SDK_INT>=31){try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){error("Open Android settings to allow alarms");}}}
    private void timersPage(){
        heading(content,"Random timers","Scheduled by Android, not an open screen.");permissionCard();action(content,"+ New timer",()->timerEditor(null));space(content,12);
        List<JSONObject> list=TimerStore.timers(this);timerSnapshot=list.toString();list.sort((a,b)->Long.compare(TimerStore.lastAlarmAt(b),TimerStore.lastAlarmAt(a)));if(list.isEmpty()){LinearLayout c=card(content);c.addView(text("No timers yet",18,TEXT,true));c.addView(text("Create a random reminder, activity or routine.",14,MUTED,false));}
        for(JSONObject t:list){
            String id=t.optString("id"),state=t.optString("state");LinearLayout c=card(content);
            c.addView(text(t.optString("name"),20,TEXT,true));space(c,4);TextView status=text(timerStatus(t),15,accent,true);c.addView(status);statusViews.put(id,status);
            c.addView(text(duration(t.optLong("minMs"))+" – "+duration(t.optLong("maxMs"))+(t.optBoolean("repeat",true)?" • Repeats":" • One-shot"),13,MUTED,false));
            if(t.optBoolean("scheduledStart")&&!"scheduled".equals(state))c.addView(text("Scheduled start: "+configuredClock(t,"startDate","startMinute",420),13,MUTED,false));
            if(t.optBoolean("runLimited")){long min=t.optLong("runMinMs"),max=t.optLong("runMaxMs");space(c,4);c.addView(text((TimerStore.clockEnd(t)?"Ends at "+runEndClockLabel(t):"Run duration: "+duration(min)+(min==max?"":" – "+duration(max)))+(t.optBoolean("runAdaptive")?" • Adaptive":"")+(t.optBoolean("runFinalAlert")?" • Final alarm":""),13,MUTED,false));TextView run=text(runStatus(t),14,accent,true);c.addView(run);runViews.put(id,run);}
            if(TimerTool.enabled(t)){space(c,4);c.addView(text("Tool: "+AlarmTools.LABELS[AlarmTools.index(TimerTool.type(t))],14,MUTED,false));if(TimerTool.finite(t))c.addView(text("Remaining: "+TimerTool.available(t),14,MUTED,false));}
            if(WheelSequence.enabled(t)){space(c,4);c.addView(text("Sequence: "+WheelSequence.title(t),14,MUTED,false));}else if(t.optBoolean("wheelMode")){space(c,4);c.addView(text((t.optBoolean("wheelSpecific")?"Specific wheel: ":"Random wheels: ")+WheelStore.selectionSummary(WheelStore.read(this),t.optJSONArray("wheels")),14,MUTED,false));}
            if(t.optBoolean("activeHours")){space(c,4);c.addView(text(scheduleSummary(t),13,MUTED,false));}
            if(t.optBoolean("limit")){space(c,4);c.addView(text(TimerStore.balanceSummary(t),15,accent,true));}
            if(t.optBoolean("quota")){space(c,4);c.addView(text(TimerStore.quotaSummary(t),15,accent,true));}
            if(!t.optString("result").isEmpty()){space(c,5);c.addView(text("Last: "+t.optString("result"),15,TEXT,false));}
            LinearLayout r=row();space(c,9);c.addView(r);
            if("task".equals(state)){
                weight(r,button("Open task",true,()->openTask(id,t.optString("event"))));spaceHorizontal(r);weight(r,button("Silence",false,()->eventCommand(t,"silence")));
            }else if("wheel".equals(state)){weight(r,button("Open wheel",true,()->openAlarmWheel(id,t.optString("event"))));spaceHorizontal(r);weight(r,button("Silence",false,()->eventCommand(t,"silence")));}
            else if("waiting".equals(state)){weight(r,button("Done",true,()->eventCommand(t,"done")));weight(r,button("Skip",false,()->eventCommand(t,"skip")));if(!t.optBoolean("runEnded")&&!TimerStore.runExpired(t,System.currentTimeMillis()))weight(r,button("Snooze",false,()->eventCommand(t,"snooze")));}
            else if("scheduled".equals(state))weight(r,button("Start now",true,()->timerCommand(id,"startNow")));
            else if("running".equals(state))weight(r,button("Pause",true,()->timerCommand(id,"pause")));
            else if(TimerTool.exhausted(t)&&!TimerStore.quotaExhausted(t))weight(r,button("Reset supply & restart",true,()->new AlertDialog.Builder(this).setTitle("Reset supply?").setMessage("Restore the timer’s deck or stock and start a new run.").setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->timerCommand(id,"resetTool")).show()));
            else if(TimerStore.finiteWheelExhausted(this,t))weight(r,button("Reset wheel in Saved wheels",true,()->show("Saved wheels")));
            else if(TimerStore.quotaExhausted(t))weight(r,button("Reset quota & restart",true,()->new AlertDialog.Builder(this).setTitle("Reset the quota?").setMessage("This clears the used total and restarts the timer.").setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->{if(!TimerStore.notifications(this)){requestNotifications();return;}timerCommand(id,"resetQuota");}).show()));
            else weight(r,button("paused".equals(state)?"Resume":"Start",true,()->{if(!TimerStore.notifications(this)){requestNotifications();return;}timerCommand(id,"resume");}));
            if(!"stopped".equals(state)&&!"task".equals(state)){spaceHorizontal(r);weight(r,button("Stop",false,()->timerCommand(id,"stop")));}
            if(!"task".equals(state)&&!"wheel".equals(state)&&!t.optString("event").isEmpty()&&!t.optBoolean("muted")&&!t.optBoolean("silent"))secondary(c,"Silence alarm",()->eventCommand(t,"silence"));
            if("task".equals(state)){LinearLayout decision=row();space(c,8);c.addView(decision);weight(decision,decisionButton("Completed",true,()->{TimerStore.command(this,id,t.optString("event"),"done");openOutcome(id);}));spaceHorizontal(decision);weight(decision,decisionButton("Failed",false,()->confirmTaskFailure(id,t.optString("event"))));}
            if(!t.optString("lastOutcome").isEmpty())secondary(c,"View last task outcome",()->openOutcome(id));
            LinearLayout rr=row();space(c,8);c.addView(rr);weight(rr,button("Edit",false,()->{if(!TimerStore.editableRun(t)){error("Finish this alarm or task before editing");return;}timerEditor(t);}));spaceHorizontal(rr);weight(rr,button("Delete",false,()->new AlertDialog.Builder(this).setTitle("Delete timer?").setMessage(t.optString("name")).setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->timerCommand(id,"delete")).show()));
        }
    }
    private void timerCommand(String id,String command){try{TimerStore.command(this,id,null,command);show("Timers");}catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());}}
    private void eventCommand(JSONObject timer,String command){TimerStore.command(this,timer.optString("id"),timer.optString("event"),command);show("Timers");}
    private Button decisionButton(String title,boolean success,Runnable click){
        Button b=button(title,true,click);b.setBackground(ripple(success?0xff24895c:0xffa83b45,14));b.setTextColor(0xffffffff);b.setTextSize(17);b.setMinHeight(dp(62));return b;
    }
    private void confirmTaskFailure(String id,String event){new AlertDialog.Builder(this).setTitle("Mark this task failed?").setMessage("A consequence will be selected if this timer has any.").setNegativeButton("Cancel",null).setPositiveButton("Fail task",(d,w)->{TimerStore.command(this,id,event,"fail");openOutcome(id);}).show();}
    private void alarmPage(){
        JSONObject t=TimerStore.find(TimerStore.timers(this),alarmTimerId);
        if(t==null||!alarmEvent.equals(t.optString("event"))){show("Timers");return;}
        String id=alarmTimerId,event=alarmEvent;
        heading(content,t.optString("name"),"Alarm");
        LinearLayout hero=card(content);taskResult(hero,t.optString("result",t.optString("name")),t.optBoolean("wheelMode"),32,true);
        if(t.optBoolean("runEnded")||t.optBoolean("wheelEnded")||t.optBoolean("toolEnded"))hero.addView(text(timerStatus(t),15,MUTED,false));
        if(t.optBoolean("muted")||t.optBoolean("silent"))hero.addView(text("Alarm silenced",16,MUTED,true));else action(hero,"Silence alarm",()->{TimerStore.command(this,id,event,"silence");show("Alarm");});
        space(hero,12);hero.addView(decisionButton("✓  Done",true,()->{TimerStore.command(this,id,event,"done");show("Timers");}));
        if(!t.optBoolean("runEnded")&&!t.optBoolean("wheelEnded")&&!t.optBoolean("toolEnded")&&!TimerStore.runExpired(t,System.currentTimeMillis()))secondary(hero,"Snooze 5 minutes",()->{TimerStore.command(this,id,event,"snooze");show("Timers");});
        secondary(content,"All timers",()->show("Timers"));
    }
    private void taskResult(LinearLayout hero,String value,boolean wheel,int fallbackSize,boolean bold){
        int split=wheel?value.lastIndexOf("\n\nTotal"):-1;
        int first=value.indexOf('\n');
        if(split>first&&first>0){
            TextView wheelTitle=text(value.substring(0,first),16,MUTED,true);wheelTitle.setGravity(Gravity.CENTER);hero.addView(wheelTitle);space(hero,10);
            TextView items=text(value.substring(first+1,split),22,TEXT,true);items.setTextIsSelectable(true);items.setGravity(Gravity.CENTER);items.setPadding(dp(3),dp(6),dp(3),dp(14));hero.addView(items);
            TextView totals=text(value.substring(split+2),15,accent,true);totals.setGravity(Gravity.CENTER);totals.setPadding(dp(2),dp(8),dp(2),dp(10));hero.addView(totals);space(hero,10);
        }else{
            TextView task=text(value,fallbackSize,TEXT,bold);task.setGravity(Gravity.CENTER);task.setTextIsSelectable(true);task.setPadding(dp(3),dp(22),dp(3),dp(22));hero.addView(task);
        }
    }
    private void taskPage(){
        JSONObject t=TimerStore.find(TimerStore.timers(this),taskId);
        if(t==null){heading(content,"Task unavailable","");secondary(content,"Back to timers",()->show("Timers"));return;}
        if(!"task".equals(t.optString("state"))||!taskEvent.equals(t.optString("event"))){if(!t.optString("lastOutcome").isEmpty()){show("Outcome");return;}heading(content,"This task is no longer active","");action(content,"Back to timers",()->show("Timers"));return;}
        heading(content,t.optString("name"),"Active task");LinearLayout hero=card(content);
        taskResult(hero,t.optString("result"),t.optBoolean("wheelMode"),30,true);
        taskCountdown=text(timerStatus(t),19,accent,true);taskCountdown.setGravity(Gravity.CENTER);hero.addView(taskCountdown);
        space(hero,16);Button complete=decisionButton("✓  Task completed",true,()->{TimerStore.command(this,taskId,taskEvent,"done");openOutcome(taskId);});hero.addView(complete);
        space(hero,10);hero.addView(decisionButton("×  Task failed",false,()->confirmTaskFailure(taskId,taskEvent)));
        secondary(hero,t.optBoolean("strictRing")?"Emergency silence":"Silence alarm",()->{TimerStore.command(this,taskId,taskEvent,"silence");show("Task");});
        hero.addView(text("Silencing the alarm does not complete the task.",14,MUTED,false));secondary(content,"Back to timers",()->show("Timers"));
    }
    private void outcomePage(){
        JSONObject t=TimerStore.find(TimerStore.timers(this),taskId);
        if(t==null||t.optString("lastOutcome").isEmpty()){heading(content,"No task outcome yet","");secondary(content,"Back to timers",()->show("Timers"));return;}
        boolean failed="failed".equals(t.optString("lastOutcomeStatus"))||t.optString("lastOutcome").startsWith("Task failed:");
        String task=t.optString("lastTask"),consequence=t.optString("lastConsequence");
        if(task.isEmpty()){TaskOutcome legacy=TaskOutcome.legacy(t.optString("lastOutcome"));if(legacy!=null){task=legacy.task;consequence=legacy.consequence;}else task=t.optString("lastOutcome");}
        heading(content,t.optString("name"),"Task outcome");LinearLayout hero=card(content);
        hero.setBackground(bg(failed?0xff492b36:0xff1b3d37,20));TextView status=text(failed?"TASK FAILED":"TASK COMPLETED",27,failed?0xffffb4b9:0xff9af0bb,true);status.setGravity(Gravity.CENTER);hero.addView(status);
        space(hero,14);taskResult(hero,task,t.optBoolean("wheelMode"),21,false);
        if(failed){LinearLayout c=card(content);c.addView(text("CONSEQUENCE",17,0xffffa6a9,true));TextView value=text(consequence.isEmpty()?"No consequence configured":consequence,30,TEXT,true);value.setTextIsSelectable(true);value.setGravity(Gravity.CENTER);value.setPadding(dp(5),dp(20),dp(5),dp(20));c.addView(value);}
        String e=t.optString("lastOutcomeEvent");if(failed&&e.equals(t.optString("event"))&&!t.optBoolean("muted")&&!t.optBoolean("silent"))action(content,"Silence alarm",()->{TimerStore.command(this,taskId,e,"silence");show("Outcome");});action(content,"Acknowledge",()->{if(!e.isEmpty())TimerStore.command(this,taskId,e,"done");show("Timers");});secondary(content,"Task history",()->{taskHistoryFilter=failed?2:0;taskHistoryLimit=50;show("Task history");});
    }
    private final class DurationEditor {
        final EditText minimum,maximum;final Spinner minUnit,maxUnit;final LinearLayout maxPanel;
        final RadioGroup mode;final long[] factors={1000,60000,3600000,86400000};
        int unit(long ms){int i=0;for(int j=0;j<factors.length;j++)if(ms%factors[j]==0)i=j;return i;}
        DurationEditor(LinearLayout parent,long min,long max){
            mode=options(parent,new String[]{"Fixed","Random range"},min==max?0:1);
            String[] units={"Seconds","Minutes","Hours","Days"};int a=unit(min),b=unit(max);
            LinearLayout first=row();parent.addView(first);LinearLayout x=col(),y=col();weight(first,x);spaceHorizontal(first);weight(first,y);
            minimum=num(x,"Time / minimum",""+min/factors[a]);minUnit=choice(y,"Unit",units,a);
            maxPanel=row();parent.addView(maxPanel);LinearLayout u=col(),v=col();weight(maxPanel,u);spaceHorizontal(maxPanel);weight(maxPanel,v);
            maximum=num(u,"Maximum",""+max/factors[b]);maxUnit=choice(v,"Unit",units,b);
            maxPanel.setVisibility(selected(mode)==1?View.VISIBLE:View.GONE);
            mode.setOnCheckedChangeListener((g,id)->maxPanel.setVisibility(selected(mode)==1?View.VISIBLE:View.GONE));
        }
        long[] values(){long lo=number(minimum,1,2592000)*factors[minUnit.getSelectedItemPosition()],hi=selected(mode)==0?lo:number(maximum,1,2592000)*factors[maxUnit.getSelectedItemPosition()];if(lo>hi||hi>2592000000L)throw new IllegalArgumentException("Choose a valid time up to 30 days; minimum cannot exceed maximum");return new long[]{lo,hi};}
    }
    private RadioGroup options(LinearLayout parent,String[] labels,int initial){
        RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.VERTICAL);
        for(int i=0;i<labels.length;i++){RadioButton b=new RadioButton(this);b.setId(View.generateViewId());b.setText(labels[i]);b.setTextColor(TEXT);b.setTextSize(15);b.setMinHeight(dp(44));b.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,MUTED}));group.addView(b);}
        group.check(group.getChildAt(initial).getId());parent.addView(group);return group;
    }
    private int selected(RadioGroup r){for(int i=0;i<r.getChildCount();i++)if(r.getChildAt(i).getId()==r.getCheckedRadioButtonId())return i;return 0;}
    private void styleEditorDialog(AlertDialog dialog){
        Window window=dialog.getWindow();if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(bg(CARD,20),dp(10)));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        for(int which:new int[]{DialogInterface.BUTTON_NEGATIVE,DialogInterface.BUTTON_POSITIVE,DialogInterface.BUTTON_NEUTRAL}){
            Button b=dialog.getButton(which);if(b==null)continue;boolean primary=which==DialogInterface.BUTTON_POSITIVE;
            b.setAllCaps(false);b.setTextSize(15);b.setTextColor(primary?BG:TEXT);b.setBackground(ripple(primary?accent:SECONDARY,12));
            b.setMinHeight(dp(46));b.setPadding(dp(16),dp(8),dp(16),dp(8));
            if(b.getLayoutParams() instanceof LinearLayout.LayoutParams){LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)b.getLayoutParams();lp.setMargins(dp(4),dp(4),dp(4),dp(4));b.setLayoutParams(lp);}
        }
    }
    private void focusPromptField(AlertDialog dialog,EditText field,boolean selectAll){
        field.requestFocus();if(selectAll)field.selectAll();else field.setSelection(field.length());
        field.post(()->{if(dialog.isShowing()&&field.hasFocus())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);});
    }
    private boolean promptEnter(int actionId,KeyEvent event){
        if(event!=null)return (event.getKeyCode()==KeyEvent.KEYCODE_ENTER||event.getKeyCode()==KeyEvent.KEYCODE_NUMPAD_ENTER);
        return actionId==EditorInfo.IME_ACTION_DONE||actionId==EditorInfo.IME_ACTION_GO||actionId==EditorInfo.IME_ACTION_NEXT||actionId==EditorInfo.IME_NULL;
    }
    private interface Accepted {void accept(String value);}
    private void textDialog(String title,String original,boolean template,boolean weighted,BooleanSupplier canAddMore,Accepted accepted){
        boolean adding=canAddMore!=null;
        LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(12));
        String[] split=weighted?original.split("\\|",-1):new String[]{original};
        EditText entry=str(body,weighted?"Label":"Text",split[0].trim());entry.setSelection(entry.length());entry.setHint(template||weighted?"e.g. Do (5-10) push-ups":"Enter an item");
        CheckBox customWeight=weighted&&adding?check(body,"Enter a weight for each option",false):null;
        LinearLayout weightPanel=col();if(weighted)body.addView(weightPanel);
        EditText weightField=weighted?field(weightPanel,"Weight (1 = normal; 0 = disabled)",split.length>=2?split[1].trim():"1",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,false):null;
        if(weightField!=null)weightField.setSelectAllOnFocus(true);
        if(customWeight!=null)weightPanel.setVisibility(View.GONE);
        WheelModel.Entry originalOption=weighted&&!original.isEmpty()?new WheelModel.Entry(original):null;
        CheckBox timerOption=weighted?check(body,"Start a timer when selected",originalOption!=null&&originalOption.waitMinMs>0):null;
        LinearLayout timerPanel=col();if(weighted)body.addView(timerPanel);
        DurationEditor optionTime=weighted?new DurationEditor(timerPanel,originalOption!=null&&originalOption.waitMinMs>0?originalOption.waitMinMs:300000,originalOption!=null&&originalOption.waitMinMs>0?originalOption.waitMaxMs:600000):null;
        CheckBox hideOptionTime=weighted?check(timerPanel,"Hide countdown",originalOption!=null&&originalOption.waitHidden):null;
        if(weighted){
            secondary(timerPanel,"+ Insert timer value (X)",()->{int start=Math.max(0,entry.getSelectionStart()),end=Math.max(start,entry.getSelectionEnd());entry.getText().replace(start,end,"(X)");entry.requestFocus();});
            timerPanel.addView(text("Use Wait (X) min to show the actual timer draw in minutes. Whole-minute bounds draw whole minutes with this label. Set the timer here. When this option wins, wait until it finishes before the next spin or wheel. Hidden timers do not show the drawn time.",13,MUTED,false));
            timerPanel.setVisibility(timerOption.isChecked()?View.VISIBLE:View.GONE);timerOption.setOnCheckedChangeListener((b,checked)->timerPanel.setVisibility(checked?View.VISIBLE:View.GONE));
        }
        CheckBox respinOption=weighted?check(body,WheelModel.RESPIN_LABEL,originalOption!=null&&originalOption.respin):null;
        LinearLayout respinPanel=col();if(weighted)body.addView(respinPanel);
        CountRangeEditor respinCount=weighted?new CountRangeEditor(respinPanel,"Extra respins",originalOption!=null&&originalOption.respin?originalOption.respinMin:1,originalOption!=null&&originalOption.respin?originalOption.respinMax:1):null;
        if(weighted){
            respinPanel.setVisibility(respinOption.isChecked()?View.VISIBLE:View.GONE);
            respinOption.setOnCheckedChangeListener((b,checked)->respinPanel.setVisibility(checked?View.VISIBLE:View.GONE));
            respinPanel.addView(text("Drawn when this option wins. All extra spins stay on this wheel before moving on. Quotas and exhausted wheels still apply.",13,MUTED,false));
        }
        TextView addedStatus=adding?text("Press Enter or Add to keep adding. Tap Done when finished.",13,MUTED,false):null;
        if(adding)body.addView(addedStatus);
        TextView preview=template||weighted?text("Use (5-10) or (-5-4) for a random whole number.",13,MUTED,false):null;
        if(template||weighted){
            body.addView(preview);
            secondary(body,"+ Insert random number",()->{
                LinearLayout range=col();range.setPadding(dp(20),dp(8),dp(20),0);
                signHint(range);
                EditText lo=signedNum(range,"Minimum","5"),hi=signedNum(range,"Maximum","10");
                RadioGroup tracking=weighted?null:options(range,new String[]{"Independent random result","Count towards running balance","Count towards total quota"},0);
                ScrollView rangeScroll=new ScrollView(this);rangeScroll.addView(range);
                AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Random number range").setView(rangeScroll).setNegativeButton("Cancel",null).setPositiveButton("Insert",null).create();
                dlg.show();styleEditorDialog(dlg);dlg.getButton(-1).setOnClickListener(v->{try{
                    long a=number(lo,-1000000000,1000000000),b=number(hi,-1000000000,1000000000);if(a>b)throw new IllegalArgumentException("Minimum must not exceed maximum");
                    int pos=Math.max(0,entry.getSelectionStart()),end=Math.max(pos,entry.getSelectionEnd());entry.getText().replace(pos,end,"("+(tracking!=null&&selected(tracking)==1?"balance:":tracking!=null&&selected(tracking)==2?"quota:":"")+a+"-"+b+")");dlg.dismiss();
                }catch(IllegalArgumentException e){error(e.getMessage());}});
            });
            secondary(body,"Preview random result",()->{
                if(weighted)WheelModel.validateLabel(val(entry));else Templates.validate(val(entry));
                String sample=Templates.expand(val(entry));
                if(weighted&&timerOption.isChecked()){
                    long[] times=optionTime.values();long ms=WheelTimerLabel.draw(times[0],times[1],val(entry),Chance.RNG);
                    sample=WheelTimerLabel.render(hideOptionTime.isChecked()?val(entry):sample,ms,hideOptionTime.isChecked());
                }
                preview.setText(((Templates.hasTracked(val(entry))||Templates.hasQuota(val(entry)))?"Sample before limits: ":"Example: ")+sample);
            });
        }
        ScrollView sc=new ScrollView(this);sc.addView(body);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(title).setView(sc).setNegativeButton(adding?"Done":"Cancel",null).setPositiveButton(adding?"Add":"Save",null).create();
        final int[] added={0};
        Runnable entryAction=()->{
            boolean next=weighted&&(customWeight==null||customWeight.isChecked());
            entry.setImeOptions((next?EditorInfo.IME_ACTION_NEXT:EditorInfo.IME_ACTION_DONE)|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            entry.setImeActionLabel(next?"Next":adding?"Add":"Save",next?EditorInfo.IME_ACTION_NEXT:EditorInfo.IME_ACTION_DONE);
            if(customWeight!=null){weightPanel.setVisibility(next?View.VISIBLE:View.GONE);if(!next)weightField.setText("1");}
            if(entry.hasFocus())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).restartInput(entry);
        };
        entryAction.run();if(customWeight!=null)customWeight.setOnCheckedChangeListener((b,v)->{entryAction.run();focusPromptField(dlg,entry,false);});
        Runnable submit=()->{try{
            String value=val(entry);if(value.isEmpty()||value.contains("\n")||value.contains("\r"))throw new IllegalArgumentException("Enter a single, non-empty item");
            if(template)Templates.validate(value);
            if(weighted){
                WheelModel.validateLabel(value);
                if(value.contains("|"))throw new IllegalArgumentException("Use a label without |");
                double w=Picker.weight(val(weightField));
                boolean respin=respinOption.isChecked(),timer=timerOption.isChecked();
                if(w!=1||respin||timer)value+=" | "+Double.toString(w);
                List<String> actions=new ArrayList<>();
                if(respin){long[] counts=respinCount.values(1,WheelModel.MAX);actions.add("respin:"+counts[0]+":"+counts[1]);}
                if(timer){long[] times=optionTime.values();actions.add("wait:"+times[0]+":"+times[1]+":"+(hideOptionTime.isChecked()?"hidden":"visible"));}
                if(!actions.isEmpty())value+=" | "+String.join(";",actions);
            }
            accepted.accept(value);
            if(!adding){dlg.dismiss();return;}
            if(!canAddMore.getAsBoolean()){dlg.dismiss();error("List is full");return;}
            added[0]++;
            entry.setText("");entry.setError(null);if(respinOption!=null){respinOption.setChecked(false);((RadioButton)respinCount.mode.getChildAt(0)).setChecked(true);respinCount.min.setText("1");respinCount.max.setText("1");}
            if(timerOption!=null){timerOption.setChecked(false);hideOptionTime.setChecked(false);}
            if(weightField!=null){weightField.setText("1");weightField.setError(null);}
            if(preview!=null)preview.setText("Use (5-10) or (-5-4) for a random whole number.");
            addedStatus.setText(added[0]+" added • Enter another, or tap Done");
            sc.smoothScrollTo(0,0);focusPromptField(dlg,entry,false);
        }catch(IllegalArgumentException e){entry.setError(e.getMessage());entry.requestFocus();}};
        TextView.OnEditorActionListener enter=(view,actionId,event)->{
            if(event!=null){
                if(event.getKeyCode()!=KeyEvent.KEYCODE_ENTER&&event.getKeyCode()!=KeyEvent.KEYCODE_NUMPAD_ENTER)return false;
                if(event.getAction()!=KeyEvent.ACTION_DOWN||event.getRepeatCount()!=0)return true;
            }else if(actionId!=EditorInfo.IME_ACTION_DONE&&actionId!=EditorInfo.IME_ACTION_GO&&actionId!=EditorInfo.IME_ACTION_NEXT&&actionId!=EditorInfo.IME_NULL)return false;
            if(weighted&&view==entry&&(customWeight==null||customWeight.isChecked())){focusPromptField(dlg,weightField,true);return true;}
            submit.run();return true;
        };
        entry.setOnEditorActionListener(enter);
        if(weightField!=null){weightField.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);weightField.setImeActionLabel(adding?"Add":"Save",EditorInfo.IME_ACTION_DONE);weightField.setOnEditorActionListener(enter);}
        dlg.show();styleEditorDialog(dlg);dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dlg.getButton(-1).setOnClickListener(v->submit.run());
        entry.requestFocus();
        entry.post(()->{if(dlg.isShowing())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(entry,InputMethodManager.SHOW_IMPLICIT);});
    }
    private final class EntryEditor {
        final ArrayList<String> entries=new ArrayList<>();final LinearLayout rows,section;final String singular;
        final boolean template,weighted;final int limit;boolean enabled=true;
        Runnable changed=()->{};
        java.util.function.IntPredicate grey=i->false;
        EntryEditor(LinearLayout parent,String raw,String singular,boolean template,boolean weighted,int limit){
            this.singular=singular;this.template=template;this.weighted=weighted;this.limit=limit;
            section=col();parent.addView(section);rows=col();section.addView(rows);
            set(raw);
        }
        String raw(){return String.join("\n",entries);}
        void set(String raw){entries.clear();for(String s:raw.split("\\r?\\n"))if(!s.trim().isEmpty())entries.add(s.trim());render();}
        void setEnabled(boolean yes){enabled=yes;render();}
        void edit(int index){
            if(!enabled)return;
            textDialog(index<0?"Add "+singular:"Edit "+singular,index<0?"":entries.get(index),template,weighted,index<0?()->entries.size()<limit:null,value->{
                if(index<0){if(entries.size()>=limit)throw new IllegalArgumentException("List is full");entries.add(value);}else entries.set(index,value);
                render();changed.run();
            });
        }
        void remove(int index){entries.remove(index);render();changed.run();}
        void manage(){
            if(entries.isEmpty())return;
            ArrayList<String> labels=new ArrayList<>(entries);
            if(weighted){double total=0;for(int i=0;i<entries.size();i++)try{if(!grey.test(i))total+=parseWeight(entries.get(i));}catch(IllegalArgumentException ignored){}
                for(int i=0;i<entries.size();i++)try{double w=parseWeight(entries.get(i));labels.set(i,entries.get(i).split("\\|",-1)[0].trim()+" • "+(grey.test(i)?"Removed":"Weight "+Picker.weightText(w)+" • "+Picker.percentage(total>0?w/total:0)));}catch(IllegalArgumentException ignored){}
            }
            new AlertDialog.Builder(MainActivity.this).setTitle("Manage "+singular+"s")
                .setItems(labels.toArray(new String[0]),(dialog,index)->new AlertDialog.Builder(MainActivity.this).setTitle(entries.get(index))
                    .setItems(new String[]{"Edit","Remove"},(d,w)->{if(w==0)edit(index);else remove(index);}).show()).setNegativeButton("Close",null).show();
        }
        void bulk(){
            LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(10));EditText e=multiline(body,weighted?"One option per line — label | weight | optional actions":"One entry per line",raw());
            AlertDialog dlg=new AlertDialog.Builder(MainActivity.this).setTitle("Edit list").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();dlg.show();styleEditorDialog(dlg);
            dlg.getButton(-1).setOnClickListener(v->{try{
                ArrayList<String> list=new ArrayList<>();for(String s:val(e).split("\\r?\\n"))if(!s.trim().isEmpty())list.add(s.trim());
                if(list.size()>limit)throw new IllegalArgumentException("Too many entries");
                for(String s:list){if(template)Templates.validate(s);if(weighted){parseWeight(s);WheelModel.validateLabel(s.split("\\|",-1)[0].trim());}}
                set(String.join("\n",list));changed.run();dlg.dismiss();
            }catch(IllegalArgumentException ex){e.setError(ex.getMessage());}});
        }
        void render(){
            rows.removeAllViews();
            if(entries.isEmpty()){TextView empty=text("No "+singular+"s added",14,MUTED,false);rows.addView(empty);}
            double total=0;if(weighted)for(int i=0;i<entries.size();i++)try{if(!grey.test(i))total+=parseWeight(entries.get(i));}catch(IllegalArgumentException ignored){}
            for(int i=0;i<Math.min(entries.size(),4);i++){
                final int idx=i;LinearLayout r=row();r.setPadding(dp(10),dp(5),dp(5),dp(5));r.setBackground(bg(FIELD,12));
                LinearLayout labelBlock=col();String raw=entries.get(i);TextView label=text(weighted?raw.split("\\|",-1)[0].trim():raw,15,grey.test(i)?MUTED:TEXT,false);label.setMaxLines(3);labelBlock.addView(label);
                if(weighted)try{double w=parseWeight(raw);labelBlock.addView(text(grey.test(i)?"Removed • Weight "+Picker.weightText(w):"Weight "+Picker.weightText(w)+" • "+Picker.percentage(total>0?w/total:0),12,MUTED,false));WheelModel.Entry option=new WheelModel.Entry(raw);if(option.respin)labelBlock.addView(text(option.respinText(),12,accent,true));if(option.waitMinMs>0)labelBlock.addView(text(option.timerText(),12,accent,true));}catch(IllegalArgumentException ex){labelBlock.addView(text("Invalid weight",12,MUTED,false));}
                weight(r,labelBlock);Button edit=button("Edit",false,()->edit(idx));edit.setEnabled(enabled);r.addView(edit,new LinearLayout.LayoutParams(dp(65),dp(48)));spaceHorizontal(r);Button del=button("×",false,()->remove(idx));del.setContentDescription("Remove "+singular+" "+(i+1));del.setEnabled(enabled);r.addView(del,new LinearLayout.LayoutParams(dp(48),dp(48)));rows.addView(r);space(rows,6);
            }
            if(entries.size()>4){Button more=button("Manage all ("+entries.size()+")",false,this::manage);more.setEnabled(enabled);rows.addView(more);}
            LinearLayout actions=row();rows.addView(actions);Button add=button("+ Add "+singular,false,()->edit(-1));add.setEnabled(enabled&&entries.size()<limit);weight(actions,add);spaceHorizontal(actions);Button editAll=button("Edit list",false,this::bulk);editAll.setEnabled(enabled);weight(actions,editAll);
        }
    }
    private double parseWeight(String item){return new WheelModel.Entry(item).weight;}
    private final class CountRangeEditor {
        final RadioGroup mode;final EditText min,max;final LinearLayout maxPanel;
        CountRangeEditor(LinearLayout parent,String label,long lo,long hi){
            parent.addView(text(label,15,TEXT,true));mode=options(parent,new String[]{"Fixed","Random range"},lo==hi?0:1);
            min=num(parent,label+" / minimum",""+lo);maxPanel=col();parent.addView(maxPanel);max=num(maxPanel,"Maximum",""+hi);
            maxPanel.setVisibility(selected(mode)==1?View.VISIBLE:View.GONE);mode.setOnCheckedChangeListener((g,id)->maxPanel.setVisibility(selected(mode)==1?View.VISIBLE:View.GONE));
        }
        long[] values(long low,long high){long a=number(min,low,high),b=selected(mode)==0?a:number(max,low,high);if(a>b)throw new IllegalArgumentException("Minimum exceeds maximum");return new long[]{a,b};}
    }
    private final class ToolEditor {
        final Spinner type,pickMode;final LinearLayout countPanel,dicePanel,cardPanel,pickerPanel,listPanel;
        final CountRangeEditor quantity,sides;final CheckBox jokers,freshDeck,resetDeck,unique;final PickerEditor picker;final EntryEditor entries;
        final boolean[] pickerTouched={false};final JSONObject original;
        ToolEditor(LinearLayout p,JSONObject t){
            original=t;int initial=Math.max(0,AlarmTools.index(TimerTool.type(t)));
            type=choice(p,"Tool",AlarmTools.LABELS,initial);
            p.addView(text("Results are generated when the alarm fires and saved before the alert opens.",13,MUTED,false));
            countPanel=col();p.addView(countPanel);quantity=new CountRangeEditor(countPanel,"Result quantity",t.optInt("toolMin",1),t.optInt("toolMax",1));
            dicePanel=col();p.addView(dicePanel);sides=new CountRangeEditor(dicePanel,"Sides per die",t.optInt("toolSidesMin",6),t.optInt("toolSidesMax",6));
            cardPanel=col();p.addView(cardPanel);jokers=check(cardPanel,"Include jokers",t.optBoolean("toolJokers"));
            freshDeck=check(cardPanel,"Fresh deck each alarm",t.optBoolean("toolFreshDeck",true));
            resetDeck=check(cardPanel,"Reset saved deck on save",false);
            cardPanel.addView(text("Without a fresh deck, the cards are used up across alarms. The timer stops when none remain.",13,MUTED,false));
            pickerPanel=col();p.addView(pickerPanel);
            pickMode=choice(pickerPanel,"Selection mode",new String[]{"Equal chance","Weighted chance","Stock quantities"},t.optInt("toolPickMode",0));
            picker=new PickerEditor(pickerPanel,pickerItems(t.optJSONArray("toolItems")),pickMode.getSelectedItemPosition());picker.changed=()->pickerTouched[0]=true;
            unique=check(pickerPanel,"Without replacement within each pick",t.optBoolean("toolUnique",true));
            secondary(pickerPanel,"Load saved list",()->chooseReusableList(source->{source.validateSize(Picker.MAX_ITEMS);picker.mode=source.mode;picker.replace(source.items);pickMode.setSelection(source.mode);unique.setVisibility(source.mode==Picker.STOCK?View.GONE:View.VISIBLE);}));
            secondary(pickerPanel,"Restock all items",()->{List<Picker.Item> reset=new ArrayList<>();for(Picker.Item i:picker.items)reset.add(i.reset());picker.replace(reset);});
            pickerPanel.addView(text("The timer keeps its own stock and weights. Changes do not affect the saved picker list.",13,MUTED,false));
            listPanel=col();p.addView(listPanel);entries=new EntryEditor(listPanel,t.optString("toolList"),"item",false,false,500);
            secondary(listPanel,"Load saved list",()->loadReusableEntries(entries));
            Runnable visibility=()->{int k=type.getSelectedItemPosition();countPanel.setVisibility(k==4?View.GONE:View.VISIBLE);dicePanel.setVisibility(k==0?View.VISIBLE:View.GONE);cardPanel.setVisibility(k==1?View.VISIBLE:View.GONE);pickerPanel.setVisibility(k==2?View.VISIBLE:View.GONE);listPanel.setVisibility(k==4||k==5?View.VISIBLE:View.GONE);resetDeck.setVisibility(freshDeck.isChecked()?View.GONE:View.VISIBLE);};
            type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int pos,long id){visibility.run();}public void onNothingSelected(AdapterView<?> a){}});
            pickMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int pos,long id){if(picker.mode!=pos)picker.switchMode(pos);unique.setVisibility(pos==Picker.STOCK?View.GONE:View.VISIBLE);}public void onNothingSelected(AdapterView<?> a){}});
            freshDeck.setOnCheckedChangeListener((b,v)->visibility.run());visibility.run();unique.setVisibility(picker.mode==Picker.STOCK?View.GONE:View.VISIBLE);
        }
        void save(JSONObject item,JSONObject current){
            int k=type.getSelectedItemPosition();String value=AlarmTools.TYPES[k];TimerStore.put(item,"toolMode",value);
            long[] q=k==4?new long[]{1,1}:quantity.values(1,AlarmTools.maxCount(value));
            TimerStore.put(item,"toolMin",q[0]);TimerStore.put(item,"toolMax",q[1]);
            if(k==0){long[] n=sides.values(2,1000000);TimerStore.put(item,"toolSidesMin",n[0]);TimerStore.put(item,"toolSidesMax",n[1]);}
            if(k==1){boolean j=jokers.isChecked(),fresh=freshDeck.isChecked();TimerStore.put(item,"toolJokers",j);TimerStore.put(item,"toolFreshDeck",fresh);
                if(!fresh){if(current!=null&&"cards".equals(TimerTool.type(current))&&!current.optBoolean("toolFreshDeck",true)&&current.optBoolean("toolJokers")==j&&!resetDeck.isChecked())TimerStore.put(item,"toolDeck",current.optString("toolDeck"));else TimerTool.reset(item);}
            }
            if(k==2){TimerStore.put(item,"toolPickMode",picker.mode);TimerStore.put(item,"toolUnique",unique.isChecked());
                JSONArray items=!pickerTouched[0]&&current!=null&&"picker".equals(TimerTool.type(current))?current.optJSONArray("toolItems"):pickerJson(picker.items);
                TimerStore.put(item,"toolItems",items==null?new JSONArray():items);}
            if(k==4||k==5)TimerStore.put(item,"toolList",entries.raw());
            TimerTool.validate(item);
        }
    }
    private void timerEditor(JSONObject old){
        show("Edit timer");heading(content,old==null?"New timer":"Edit timer","");
        JSONObject t=old==null?new JSONObject():old;
        boolean lockVisibility=old!=null&&TimerStore.liveRun(t);
        if(lockVisibility)content.addView(text("Changes keep the current alarm countdown. New intervals apply to the next round. Changing the end rule recalculates the run cutoff from now.",13,MUTED,false));
        LinearLayout c=card(content);heading(c,"When to alert","");EditText name=str(c,"Timer name",t.optString("name","Random reminder"));
        DurationEditor interval=new DurationEditor(c,t.optLong("minMs",600000),t.optLong("maxMs",1200000));
        CheckBox repeat=check(c,"Repeat automatically",t.optBoolean("repeat",true));
        LinearLayout runCard=card(content);heading(runCard,"Run schedule","");
        CheckBox scheduledStart=check(runCard,"Start at a specific date and time",t.optBoolean("scheduledStart"));
        int[] startMinute={t.optInt("startMinute",420)},endMinute={t.optInt("endMinute",1080)};
        LocalDate[] startDate={initialScheduleDate(t,"startDate","scheduled".equals(t.optString("state"))?t.optLong("startAt"):0)};
        LocalDate[] endDate={initialScheduleDate(t,"endDate",TimerStore.clockEnd(t)&&TimerStore.liveRun(t)?TimerStore.displayedClockEnd(t):0)};
        LinearLayout startPanel=col();runCard.addView(startPanel);dateTimeButtons(startPanel,startDate,startMinute,"start");
        startPanel.addView(text("Starts on the selected date and time. You can start early from the timer card.",13,MUTED,false));
        startPanel.setVisibility(scheduledStart.isChecked()?View.VISIBLE:View.GONE);
        scheduledStart.setOnCheckedChangeListener((b,v)->startPanel.setVisibility(v?View.VISIBLE:View.GONE));
        space(runCard,8);runCard.addView(text("When to end",15,TEXT,true));
        RadioGroup runEndMode=options(runCard,new String[]{"No run limit","After a duration","At a specific date and time"},!t.optBoolean("runLimited")?0:TimerStore.clockEnd(t)?2:1);
        LinearLayout runPanel=col();runCard.addView(runPanel);
        DurationEditor runTime=new DurationEditor(runPanel,t.optLong("runMinMs",43200000),t.optLong("runMaxMs",43200000));
        runPanel.addView(text("Off hours count towards the run. Manual Pause freezes the duration.",13,MUTED,false));
        LinearLayout endClockPanel=col();runCard.addView(endClockPanel);dateTimeButtons(endClockPanel,endDate,endMinute,"end");
        endClockPanel.addView(text("The end must be after the start. Pausing does not move this date or time.",13,MUTED,false));
        LinearLayout finalPanel=col();runCard.addView(finalPanel);space(finalPanel,8);
        CheckBox adaptive=check(finalPanel,"Shorten random intervals near the end",t.optBoolean("runAdaptive",old==null));
        finalPanel.addView(text("Keeps the minimum interval and reduces the maximum to fit the time left.",13,MUTED,false));
        CheckBox finalAlarm=check(finalPanel,"Trigger a final alarm at the end",t.optBoolean("runFinalAlert"));
        finalPanel.addView(text("Runs your normal alarm action once at the cutoff if the timer is waiting for another alert and active hours allow it. An open task or wheel can finish, but no extra round starts.",13,MUTED,false));
        Runnable showRunSettings=()->{int m=selected(runEndMode);runPanel.setVisibility(m==1?View.VISIBLE:View.GONE);endClockPanel.setVisibility(m==2?View.VISIBLE:View.GONE);finalPanel.setVisibility(m==0?View.GONE:View.VISIBLE);};
        runEndMode.setOnCheckedChangeListener((g,id)->showRunSettings.run());showRunSettings.run();
        LinearLayout availability=card(content);heading(availability,"Active hours","");
        ScheduleEditor scheduleEditor=new ScheduleEditor(availability,t);
        LinearLayout q=card(content);heading(q,"What to do","");
        String routineText=t.optString("routine");ArrayList<String> migrated=new ArrayList<>();for(String s:routineText.split("\\r?\\n"))if(!s.trim().isEmpty())migrated.add(Templates.legacyRoutine(s.trim()));
        RadioGroup resultMode=options(q,new String[]{"Reminder only","Random number","Choose a random task","Choose a random wheel","Use a specific wheel","Use another random tool","Run a wheel sequence"},WheelSequence.enabled(t)?WHEEL_SEQUENCE:TimerTool.enabled(t)?OTHER_TOOL:t.optBoolean("wheelMode")?(t.optBoolean("wheelSpecific")?WHEEL_SPECIFIC:WHEEL_RANDOM):!routineText.trim().isEmpty()?2:t.optBoolean("number",false)?1:0);
        LinearLayout numberPanel=col();q.addView(numberPanel);
        EditText label=str(numberPanel,"Label (e.g. candies next round)",t.optString("label",""));signHint(numberPanel);
        EditText low=signedNum(numberPanel,"Minimum",t.optString("low","1")),high=signedNum(numberPanel,"Maximum",t.optString("high","10"));
        LinearLayout taskList=col();q.addView(taskList);taskList.addView(text("Add tasks such as Read (5-10) pages. Each range is drawn when the alarm goes off.",14,MUTED,false));space(taskList,8);
        EntryEditor routine=new EntryEditor(taskList,String.join("\n",migrated),"task",true,false,500);
        LinearLayout wheelPanel=col();q.addView(wheelPanel);
        JSONArray savedWheels=WheelStore.read(this);Set<String> selectedWheels=WheelStore.selectedIds(t.optJSONArray("wheels"));
        LinearLayout randomWheels=col(),specificWheel=col();wheelPanel.addView(randomWheels);wheelPanel.addView(specificWheel);
        randomWheels.addView(text("Choose the saved wheels to randomly select from at each alarm.",14,MUTED,false));space(randomWheels,6);
        List<String> regularIds=new ArrayList<>(),collectionIds=new ArrayList<>();List<CheckBox> wheelChecks=new ArrayList<>();List<Spinner> collectionModes=new ArrayList<>();
        for(int j=0;j<savedWheels.length();j++){
            JSONObject record=savedWheels.optJSONObject(j);if(record==null)continue;String base=record.optString("id"),title=record.optString("name");
            if(record.optBoolean("collection")){
                int current=WheelAlarmChoice.mode(base,selectedWheels);collectionIds.add(base);
                collectionModes.add(choice(randomWheels,title+" (linked collection)",new String[]{"Not selected","Random Add / Remove (both)","Add only","Remove only"},current));
            }else{regularIds.add(base);wheelChecks.add(check(randomWheels,title,selectedWheels.contains(base)));}
        }
        List<WheelStore.AlarmTarget> targets=WheelStore.alarmTargets(savedWheels);
        List<String> targetLabels=new ArrayList<>();targetLabels.add("Choose a saved wheel");
        String previousTarget=WheelStore.singleTargetId(savedWheels,t.optJSONArray("wheels"));int targetIndex=0;
        for(WheelStore.AlarmTarget target:targets){targetLabels.add(target.label);if(target.id.equals(previousTarget))targetIndex=targetLabels.size()-1;}
        Spinner targetWheel=choice(specificWheel,"Wheel to use every time",targetLabels.toArray(new String[0]),targetIndex);
        specificWheel.addView(text("Only this wheel will be used. If unavailable, the round is skipped rather than using another wheel.",13,MUTED,false));
        if(savedWheels.length()==0)wheelPanel.addView(text("No saved wheels yet. Open Wheel → Saved wheels to create one first.",15,accent,true));
        else wheelPanel.addView(text("Random Add / Remove uses either eligible direction of the selected collection. Add only and Remove only never switch directions.",13,MUTED,false));
        RadioGroup spinMode=options(wheelPanel,new String[]{"Fixed spins","Random spin count"},t.optInt("spinMin",1)==t.optInt("spinMax",1)?0:1);
        EditText spinMin=num(wheelPanel,"Spins / minimum",t.optString("spinMin","1")),spinMax=num(wheelPanel,"Maximum spins",t.optString("spinMax","1"));
        Runnable spinVisibility=()->spinMax.setVisibility(selected(spinMode)==1?View.VISIBLE:View.GONE);spinMode.setOnCheckedChangeListener((g,id)->spinVisibility.run());spinVisibility.run();
        wheelPanel.addView(text("Each spin is saved. The completion deadline starts after the final spin. Finite ordinary wheels stop when exhausted; linked collections can refill.",13,MUTED,false));
        LinearLayout otherToolPanel=col();q.addView(otherToolPanel);ToolEditor toolEditor=new ToolEditor(otherToolPanel,t);
        LinearLayout sequencePanel=col();q.addView(sequencePanel);
        List<JSONObject> sequences=WheelSequence.rows(WheelSequence.read(this));
        List<String> sequenceLabels=new ArrayList<>();sequenceLabels.add("Choose a saved sequence");int sequenceIndex=0;
        for(JSONObject seq:sequences){sequenceLabels.add(seq.optString("name"));if(seq.optString("id").equals(t.optString("sequenceId")))sequenceIndex=sequenceLabels.size()-1;}
        Spinner sequenceChoice=choice(sequencePanel,"Sequence",sequenceLabels.toArray(new String[0]),sequenceIndex);
        sequencePanel.addView(text(sequences.isEmpty()?"Create a sequence in Home → Wheel sequences first.":"Each stage uses its own spin count and unlock conditions. The task deadline begins after the entire sequence.",14,MUTED,false));
        Runnable resultVisibility=()->{sequencePanel.setVisibility(selected(resultMode)==WHEEL_SEQUENCE?View.VISIBLE:View.GONE);otherToolPanel.setVisibility(selected(resultMode)==OTHER_TOOL?View.VISIBLE:View.GONE);numberPanel.setVisibility(selected(resultMode)==1?View.VISIBLE:View.GONE);taskList.setVisibility(selected(resultMode)==2?View.VISIBLE:View.GONE);wheelPanel.setVisibility(selected(resultMode)==WHEEL_RANDOM||selected(resultMode)==WHEEL_SPECIFIC?View.VISIBLE:View.GONE);randomWheels.setVisibility(selected(resultMode)==WHEEL_RANDOM?View.VISIBLE:View.GONE);specificWheel.setVisibility(selected(resultMode)==WHEEL_SPECIFIC?View.VISIBLE:View.GONE);};resultMode.setOnCheckedChangeListener((g,id)->resultVisibility.run());resultVisibility.run();
        LinearLayout limitCard=card(content);heading(limitCard,"Limit mode","");
        CheckBox limit=check(limitCard,"Limit running total",t.optBoolean("limit"));
        LinearLayout limitPanel=col();limitCard.addView(limitPanel);
        limitPanel.addView(text("Keep a saved balance inside your limits. A random number changes the balance; in tasks and consequences, mark the range when inserting it. At a boundary, changes must move inward.",14,MUTED,false));
        signHint(limitPanel);
        EditText totalMin=signedNum(limitPanel,"Lowest total",t.optString("totalMin","0")),totalMax=signedNum(limitPanel,"Highest total",t.optString("totalMax","10"));
        EditText startBalance=signedNum(limitPanel,"Starting balance",t.optString("startBalance","0"));
        CheckBox resetBalance=check(limitPanel,"Reset to starting balance on save",false);
        if(old!=null&&t.has("balance"))limitPanel.addView(text("Saved "+TimerStore.balanceSummary(t),14,accent,true));else resetBalance.setVisibility(View.GONE);
        limitPanel.setVisibility(limit.isChecked()?View.VISIBLE:View.GONE);
        limit.setOnCheckedChangeListener((b,v)->limitPanel.setVisibility(v?View.VISIBLE:View.GONE));
        LinearLayout quotaCard=card(content);heading(quotaCard,"Total quota","");
        CheckBox quota=check(quotaCard,"Set an all-time maximum",t.optBoolean("quota"));
        LinearLayout quotaPanel=col();quotaCard.addView(quotaPanel);
        quotaPanel.addView(text("Set the total supply. For wheel alarms, each completed spin uses one unit. Timers stop when no valid draw remains.",14,MUTED,false));
        EditText quotaMax=num(quotaPanel,"Maximum total",t.optString("quotaMax","100"));
        CheckBox quotaRefill=check(quotaPanel,"Negative results return items to the quota",t.optBoolean("quotaRefill"));
        CheckBox quotaPartial=check(quotaPanel,"Allow a smaller final draw to use the remainder",t.optBoolean("quotaPartial",true));
        CheckBox resetQuota=check(quotaPanel,"Reset used total to zero on save",false);
        if(t.has("quotaUsed"))quotaPanel.addView(text(TimerStore.quotaSummary(t),14,accent,true));else resetQuota.setVisibility(View.GONE);
        quotaPanel.setVisibility(quota.isChecked()?View.VISIBLE:View.GONE);
        quota.setOnCheckedChangeListener((b,v)->quotaPanel.setVisibility(v?View.VISIBLE:View.GONE));
        LinearLayout taskCard=card(content);heading(taskCard,"Completion deadline","");
        CheckBox timedTask=check(taskCard,"Set a time limit",t.optBoolean("timedTask"));
        LinearLayout deadline=col();taskCard.addView(deadline);DurationEditor taskTime=new DurationEditor(deadline,t.optLong("taskMinMs",300000),t.optLong("taskMaxMs",300000));
        CheckBox taskHidden=check(deadline,"Hide completion countdown",t.optBoolean("taskHidden"));
        deadline.addView(text("Hide the remaining time and exact deadline in the app and notifications. Tasks still fail automatically when time runs out.",13,MUTED,false));space(deadline,8);
        deadline.addView(text("On timeout, the task is marked failed. If you add consequences below, one is randomly chosen.",14,MUTED,false));space(deadline,10);
        deadline.addView(text("Consequences (optional)",18,TEXT,true));space(deadline,4);deadline.addView(text("Example: (-5-4) candies next round",14,MUTED,false));space(deadline,8);
        EntryEditor consequences=new EntryEditor(deadline,t.optString("consequences"),"consequence",true,false,500);
        LinearLayout extra=card(content);heading(extra,"Options","");
        CheckBox wait=check(extra,"Wait for Done before repeating",t.optBoolean("wait")),hidden=check(extra,"Hide reminder countdown",t.optBoolean("hidden",true)),silent=check(extra,"Silent notification",t.optBoolean("silent"));
        if(lockVisibility){hidden.setEnabled(false);taskHidden.setEnabled(false);extra.addView(text("Countdown visibility is locked until this run stops.",13,MUTED,false));}
        CheckBox strict=check(extra,"Keep ringing until task is resolved",t.optBoolean("strictRing"));TextView strictHelp=text("No automatic sound timeout in this mode. Emergency silence and system alarm volume remain available.",13,MUTED,false);extra.addView(strictHelp);
        Runnable strictVisibility=()->{boolean available=!silent.isChecked()&&(timedTask.isChecked()||wait.isChecked());strict.setVisibility(available?View.VISIBLE:View.GONE);strictHelp.setVisibility(available?View.VISIBLE:View.GONE);};
        wait.setOnCheckedChangeListener((b,v)->strictVisibility.run());silent.setOnCheckedChangeListener((b,v)->strictVisibility.run());
        Runnable deadlineVisibility=()->{deadline.setVisibility(timedTask.isChecked()?View.VISIBLE:View.GONE);wait.setVisibility(timedTask.isChecked()?View.GONE:View.VISIBLE);strictVisibility.run();};
        timedTask.setOnCheckedChangeListener((b,v)->deadlineVisibility.run());deadlineVisibility.run();
        action(content,old==null?"Start timer":"Save changes",()->{
            if(val(name).isEmpty())throw new IllegalArgumentException("Enter a timer name");
            Templates.validate(val(name));if((Templates.hasTracked(val(name))||Templates.hasQuota(val(name))))throw new IllegalArgumentException("Use tracked ranges in task or consequence text, not the timer name");long[] times=interval.values();long lo=0,hi=0;
            int mode=selected(resultMode);String tasks=mode==2?routine.raw():"";
            JSONArray chosenWheels=new JSONArray();long minSpins=1,maxSpins=1;boolean isWheel=mode==WHEEL_RANDOM||mode==WHEEL_SPECIFIC||mode==WHEEL_SEQUENCE;if(mode==WHEEL_RANDOM){
                for(int k=0;k<wheelChecks.size();k++)if(wheelChecks.get(k).isChecked())chosenWheels.put(regularIds.get(k));
                for(int k=0;k<collectionModes.size();k++){int direction=collectionModes.get(k).getSelectedItemPosition();if(direction!=WheelAlarmChoice.OFF)chosenWheels.put(WheelAlarmChoice.id(collectionIds.get(k),direction));}
                if(chosenWheels.length()==0)throw new IllegalArgumentException("Select at least one saved wheel");
            }else if(mode==WHEEL_SPECIFIC){
                int index=targetWheel.getSelectedItemPosition()-1;if(index<0||index>=targets.size())throw new IllegalArgumentException("Choose a specific saved wheel");
                chosenWheels=WheelStore.specificSelection(WheelStore.read(this),targets.get(index).id);
            }
            JSONObject chosenSequence=null;
            if(mode==WHEEL_SEQUENCE){
                int index=sequenceChoice.getSelectedItemPosition()-1;if(index<0||index>=sequences.size())throw new IllegalArgumentException("Choose a saved sequence");
                chosenSequence=WheelSequence.definition(this,sequences.get(index).optString("id"));if(chosenSequence==null)throw new IllegalArgumentException("This sequence was deleted");
            }
            if(isWheel&&mode!=WHEEL_SEQUENCE){
                minSpins=number(spinMin,1,100);maxSpins=selected(spinMode)==0?minSpins:number(spinMax,1,100);
                if(minSpins>maxSpins)throw new IllegalArgumentException("Minimum spins exceeds maximum");
            }
            if(mode==2){for(String line:Chance.lines(tasks))Templates.validate(line);}
            if(mode==1){lo=number(low,-1000000000,1000000000);hi=number(high,-1000000000,1000000000);if(lo>hi)throw new IllegalArgumentException("Minimum exceeds maximum");Templates.validate(val(label));}
            long[] taskTimes=timedTask.isChecked()?taskTime.values():new long[]{300000,300000};
            long[] runTimes=selected(runEndMode)==1?runTime.values():new long[]{43200000,43200000};
            if(timedTask.isChecked()&&!consequences.raw().isEmpty())for(String line:Chance.lines(consequences.raw()))Templates.validate(line);
            if(mode==1&&(Templates.hasTracked(val(label))||Templates.hasQuota(val(label))))throw new IllegalArgumentException("Use ordinary ranges in the number label");
            boolean tracked=Templates.hasTracked(tasks)||(timedTask.isChecked()&&Templates.hasTracked(consequences.raw()));
            if(tracked&&!limit.isChecked())throw new IllegalArgumentException("Enable Limit mode to use tracked ranges");
            if(limit.isChecked()&&mode!=1&&!tracked)throw new IllegalArgumentException("Choose a random number or add a tracked task or consequence range");
            boolean quotaTracked=Templates.hasQuota(tasks)||(timedTask.isChecked()&&Templates.hasQuota(consequences.raw()));
            if(quotaTracked&&!quota.isChecked())throw new IllegalArgumentException("Enable Total quota to use quota-marked ranges");
            if(quota.isChecked()&&mode!=1&&!isWheel&&!quotaTracked)throw new IllegalArgumentException("Choose a random number or add a quota-marked task or consequence range");
            if(mode==1&&limit.isChecked()&&quota.isChecked())throw new IllegalArgumentException("Choose running balance or total quota for direct numbers, not both");
            if(!TimerStore.notifications(this)){requestNotifications();error("Enable notifications, then press Start again");return;}
            ArrayList<JSONObject> list=TimerStore.timers(this);if(old==null&&list.size()>=100)throw new IllegalArgumentException("Maximum 100 saved timers");
            JSONObject item=new JSONObject();String id=t.optString("id",UUID.randomUUID().toString());
            TimerStore.put(item,"id",id);TimerStore.put(item,"wheelMode",isWheel);TimerStore.put(item,"wheelSpecific",mode==WHEEL_SPECIFIC);TimerStore.put(item,"wheels",chosenWheels);TimerStore.put(item,"spinMin",minSpins);TimerStore.put(item,"spinMax",maxSpins);TimerStore.put(item,"name",val(name));TimerStore.put(item,"minMs",times[0]);TimerStore.put(item,"maxMs",times[1]);TimerStore.put(item,"repeat",repeat.isChecked());TimerStore.put(item,"wait",!timedTask.isChecked()&&wait.isChecked());TimerStore.put(item,"hidden",hidden.isChecked());TimerStore.put(item,"silent",silent.isChecked());TimerStore.put(item,"strictRing",strict.isChecked()&&!silent.isChecked()&&(timedTask.isChecked()||wait.isChecked()));TimerStore.put(item,"number",mode==1);TimerStore.put(item,"low",lo);TimerStore.put(item,"high",hi);TimerStore.put(item,"label",val(label));TimerStore.put(item,"routine",tasks);TimerStore.put(item,"timedTask",timedTask.isChecked());TimerStore.put(item,"taskHidden",taskHidden.isChecked());TimerStore.put(item,"taskMinMs",taskTimes[0]);TimerStore.put(item,"taskMaxMs",taskTimes[1]);TimerStore.put(item,"consequences",consequences.raw());
            if(chosenSequence!=null){TimerStore.put(item,"sequenceId",chosenSequence.optString("id"));TimerStore.put(item,"sequenceConfig",chosenSequence);}
            TimerStore.put(item,"scheduledStart",scheduledStart.isChecked());TimerStore.put(item,"startMinute",startMinute[0]);TimerStore.put(item,"startDate",scheduledStart.isChecked()?startDate[0].toString():"");
            TimerStore.put(item,"runLimited",selected(runEndMode)!=0);TimerStore.put(item,"runClockEnd",selected(runEndMode)==2);TimerStore.put(item,"endMinute",endMinute[0]);TimerStore.put(item,"endDate",selected(runEndMode)==2?endDate[0].toString():"");TimerStore.put(item,"runMinMs",runTimes[0]);TimerStore.put(item,"runMaxMs",runTimes[1]);TimerStore.put(item,"runAdaptive",adaptive.isChecked());TimerStore.put(item,"runFinalAlert",finalAlarm.isChecked());
            JSONObject current=TimerStore.find(list,id);
            if(old!=null&&current==null)throw new IllegalArgumentException("This timer was deleted");
            if(current!=null&&!TimerStore.editableRun(current))throw new IllegalArgumentException("A round became active. Complete it before editing the timer.");
            if(mode==OTHER_TOOL)toolEditor.save(item,current);
            if(current!=null)for(String k:new String[]{"lastOutcome","lastTask","lastConsequence","lastOutcomeStatus","lastTaskEvent","lastOutcomeEvent","lastOutcomeAt","lastAlarmAt"})if(current.has(k))TimerStore.put(item,k,current.opt(k));
            TimerStore.put(item,"limit",limit.isChecked());
            if(limit.isChecked()){
                long lower=number(totalMin,-Balance.MAX,Balance.MAX),upper=number(totalMax,-Balance.MAX,Balance.MAX),start=number(startBalance,-Balance.MAX,Balance.MAX);
                Balance.validateTotal(lower,upper,start);
                long balance=current!=null&&current.has("balance")&&!resetBalance.isChecked()?current.optLong("balance"):start;
                if(balance<lower||balance>upper)throw new IllegalArgumentException("Saved balance is outside the new limits. Reset to starting balance.");
                Balance.validateTotal(lower,upper,balance);if(mode==1)Balance.validateChange(lo,hi);
                TimerStore.put(item,"totalMin",lower);TimerStore.put(item,"totalMax",upper);TimerStore.put(item,"startBalance",start);TimerStore.put(item,"balance",balance);
            }else if(current!=null&&current.has("balance")){
                for(String key:new String[]{"totalMin","totalMax","startBalance","balance"})TimerStore.put(item,key,current.optLong(key));
            }
            TimerStore.put(item,"quota",quota.isChecked());
            if(quota.isChecked()){
                long max=number(quotaMax,1,Quota.MAX),used=current!=null&&current.has("quotaUsed")&&!resetQuota.isChecked()?current.optLong("quotaUsed"):0;
                if(used>max)throw new IllegalArgumentException("Used quota exceeds the new maximum. Reset used total or increase maximum.");
                Quota.validate(max,used);
                TimerStore.put(item,"quotaMax",max);TimerStore.put(item,"quotaUsed",used);TimerStore.put(item,"quotaRefill",quotaRefill.isChecked());TimerStore.put(item,"quotaPartial",quotaPartial.isChecked());
            }else if(current!=null&&current.has("quotaUsed")){
                TimerStore.put(item,"quotaMax",current.optLong("quotaMax"));TimerStore.put(item,"quotaUsed",current.optLong("quotaUsed"));TimerStore.put(item,"quotaRefill",current.optBoolean("quotaRefill"));TimerStore.put(item,"quotaPartial",current.optBoolean("quotaPartial",true));
            }
            scheduleEditor.save(item,times[1],timedTask.isChecked()?taskTimes[1]:0);
            long editNow=System.currentTimeMillis();
            if(current!=null){
                TimerStore.applyEdit(current,item,editNow,WheelStore.read(this));
                TimerStore.cancel(this,current);list.set(list.indexOf(current),item);
            }else{
                TimerStore.validateStartPlan(item,editNow);
                if(TimerStore.quotaExhausted(item))TimerStore.stopRunning(item);else if(TimerStore.finiteWheelExhausted(this,item))TimerStore.endWheelRun(item);else if(TimerTool.exhausted(item))TimerStore.endToolRun(item);else TimerStore.startRun(item,editNow);
                list.add(item);
            }
            TimerStore.save(this,list);TimerStore.schedule(this,item);show("Timers");
        });
        secondary(content,"Cancel",()->show("Timers"));
    }
    private void spaceHorizontal(LinearLayout r){r.addView(new View(this),new LinearLayout.LayoutParams(dp(9),1));}
    private EditText decimalField(LinearLayout parent,String title,String value){
        return field(parent,title,value,InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL,false);
    }
    private long scaled(String value,int places){
        try{return new BigDecimal(value).movePointRight(places).longValueExact();}
        catch(ArithmeticException|NumberFormatException e){throw new IllegalArgumentException("Use valid numbers matching the decimal precision");}
    }
    private void numberTool(){
        heading(content,"Number generator","Whole numbers or fixed decimal precision.");LinearLayout c=card(content);signHint(c);
        EditText lo=decimalField(c,"Minimum / change",saved("num.lo","1")),hi=decimalField(c,"Maximum / change",saved("num.hi","100"));
        Spinner places=choice(c,"Decimal places",new String[]{"0","1","2","3","4"},Integer.parseInt(saved("num.places","0")));
        CheckBox limit=check(c,"Limit running total",Boolean.parseBoolean(saved("num.limit","false")));
        CheckBox quota=check(c,"Set an all-time maximum",Boolean.parseBoolean(saved("num.quota","false")));
        LinearLayout normal=col();c.addView(normal);EditText qty=num(normal,"How many?",saved("num.qty","1"));CheckBox unique=check(normal,"Only unique results",false);
        LinearLayout tracked=col();c.addView(tracked);
        tracked.addView(text("Each draw adds or removes from a saved balance. Use signed changes, e.g. -5 to 5. At either limit, a draw must move inward if possible.",14,MUTED,false));
        EditText lower=decimalField(tracked,"Lowest total",saved("num.balance.min","0")),upper=decimalField(tracked,"Highest total",saved("num.balance.max","10")),initial=decimalField(tracked,"Starting balance",saved("num.balance.start","0"));
        TextView balanceLabel=text("",18,accent,true);tracked.addView(balanceLabel);
        Runnable refreshBalance=()->{String current=saved("num.balance.current","");balanceLabel.setText("Current balance: "+(current.isEmpty()?"Not started":current));};refreshBalance.run();
        Runnable saveSettings=()->{remember("num.balance.min",val(lower));remember("num.balance.max",val(upper));remember("num.balance.start",val(initial));};
        secondary(tracked,"Reset to starting balance",()->{
            int p=places.getSelectedItemPosition();long a=scaled(val(lower),p),b=scaled(val(upper),p),first=scaled(val(initial),p);Balance.validateTotal(a,b,first);
            saveSettings.run();remember("num.balance.current",Chance.decimal(first,p));refreshBalance.run();
        });
        LinearLayout quotaPanel=col();c.addView(quotaPanel);
        quotaPanel.addView(text("Positive draws spend your supply. Enable returns to let negative draws replenish it.",14,MUTED,false));
        EditText quotaMax=decimalField(quotaPanel,"Maximum total",saved("num.quota.max","100"));
        CheckBox refill=check(quotaPanel,"Negative results return items to the quota",Boolean.parseBoolean(saved("num.quota.refill","false")));
        CheckBox partial=check(quotaPanel,"Allow a smaller final draw",Boolean.parseBoolean(saved("num.quota.partial","true")));
        TextView quotaLabel=text("",18,accent,true);quotaPanel.addView(quotaLabel);
        Runnable refreshQuota=()->quotaLabel.setText("Used total: "+saved("num.quota.used","0")+" / "+saved("num.quota.max","100"));refreshQuota.run();
        secondary(quotaPanel,"Reset used total",()->{int p=places.getSelectedItemPosition();Quota.validate(scaled(val(quotaMax),p),0);if(!prefs().edit().putString("tool.num.quota.max",val(quotaMax)).putString("tool.num.quota.used","0").commit())throw new IllegalStateException("Could not save quota");refreshQuota.run();});
        refill.setOnCheckedChangeListener((v,checked)->remember("num.quota.refill",Boolean.toString(checked)));
        partial.setOnCheckedChangeListener((v,checked)->remember("num.quota.partial",Boolean.toString(checked)));
        Runnable visibility=()->{normal.setVisibility(limit.isChecked()||quota.isChecked()?View.GONE:View.VISIBLE);tracked.setVisibility(limit.isChecked()?View.VISIBLE:View.GONE);quotaPanel.setVisibility(quota.isChecked()?View.VISIBLE:View.GONE);};
        limit.setOnCheckedChangeListener((v,checked)->{if(checked)quota.setChecked(false);remember("num.limit",Boolean.toString(checked));visibility.run();});
        quota.setOnCheckedChangeListener((v,checked)->{if(checked)limit.setChecked(false);remember("num.quota",Boolean.toString(checked));visibility.run();});visibility.run();
        TextView result=resultBox(c);action(c,"Generate",()->{
            int p=places.getSelectedItemPosition();long x=scaled(val(lo),p),y=scaled(val(hi),p);
            String output;
            if(quota.isChecked()){
                long max=scaled(val(quotaMax),p),used=scaled(saved("num.quota.used","0"),p);Quota.validate(max,used);
                Quota.Draw draw=Quota.next(max,used,x,y,refill.isChecked(),partial.isChecked());
                if(!prefs().edit().putString("tool.num.quota.max",val(quotaMax)).putString("tool.num.quota.used",Chance.decimal(draw.used,p)).commit())throw new IllegalStateException("Could not save quota");refreshQuota.run();
                output=Chance.decimal(draw.change,p)+"\nQuota: "+Chance.decimal(draw.used,p)+" / "+Chance.decimal(max,p)+" used • "+Chance.decimal(max-draw.used,p)+" left"+(draw.partial?"\nRemainder used":"")+(draw.blocked?"\nNo valid draw. Reset or change quota.":"");
            }else if(limit.isChecked()){
                long a=scaled(val(lower),p),b=scaled(val(upper),p),first=scaled(val(initial),p);Balance.validateTotal(a,b,first);
                String savedBalance=saved("num.balance.current","");long current=savedBalance.isEmpty()?first:scaled(savedBalance,p);
                if(current<a||current>b)throw new IllegalArgumentException("Saved balance is outside the new limits. Reset to starting balance.");
                Balance.Draw draw=Balance.next(a,b,current,x,y);String updated=Chance.decimal(draw.total,p);
                saveSettings.run();remember("num.balance.current",updated);refreshBalance.run();
                output=Balance.signed(draw.change,p)+"\nBalance: "+updated+" ("+Chance.decimal(a,p)+" to "+Chance.decimal(b,p)+")"+(draw.blocked?"\nNo valid change in this range":"");
            }else{
                List<Long> generated=Chance.numbers(x,y,count(qty,1000),unique.isChecked());ArrayList<String> out=new ArrayList<>();for(long n:generated)out.add(Chance.decimal(n,p));output=String.join(", ",out);
            }
            remember("num.lo",val(lo));remember("num.hi",val(hi));remember("num.qty",val(qty));remember("num.places",""+p);result(result,"Numbers",output);
        });
    }
    private final class DieTile extends View {
        final long face;final int sides;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        DieTile(long face,int sides){super(MainActivity.this);this.face=face;this.sides=sides;setContentDescription("Die result "+face);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight(),s=Math.min(w,h)-dp(6),x=(w-s)/2,y=(h-s)/2;
            p.setColor(0xffdce8f5);c.drawRoundRect(x,y+dp(2),x+s,y+s,dp(13),dp(13),p);
            p.setColor(0xfff7fbff);c.drawRoundRect(x,y,x+s,y+s-dp(3),dp(13),dp(13),p);p.setColor(BG);
            if(sides==6){
                float a=x+s*.25f,b=x+s*.5f,d=x+s*.75f,top=y+s*.24f,mid=y+s*.48f,bottom=y+s*.72f,r=s*.076f;
                if(face%2==1)c.drawCircle(b,mid,r,p);
                if(face>=2){c.drawCircle(a,top,r,p);c.drawCircle(d,bottom,r,p);}
                if(face>=4){c.drawCircle(d,top,r,p);c.drawCircle(a,bottom,r,p);}
                if(face==6){c.drawCircle(a,mid,r,p);c.drawCircle(d,mid,r,p);}
            }else{
                p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);String value=Long.toString(face);p.setTextSize(Math.min(dp(27),s*.8f/Math.max(1,value.length())*1.4f));c.drawText(value,x+s/2,y+s/2-(p.ascent()+p.descent())/2,p);
            }
        }
    }
    private void displayDice(LinearLayout grid,List<Long> faces,int sides){
        grid.removeAllViews();for(int i=0;i<Math.min(faces.size(),24);i+=4){
            LinearLayout r=row();grid.addView(r);for(int j=0;j<4;j++){int k=i+j;
                View die=k<Math.min(faces.size(),24)?new DieTile(faces.get(k),sides):new View(this);
                r.addView(die,new LinearLayout.LayoutParams(0,dp(66),1));
            }
        }
    }
    private void diceTool(){
        heading(content,"Dice roller","");LinearLayout setup=card(content);
        setup.addView(text("Choose dice",18,TEXT,true));space(setup,10);
        int lastSides;try{lastSides=widgetDiceSides>0?widgetDiceSides:Integer.parseInt(saved("dice.sides","6"));}catch(NumberFormatException e){lastSides=6;}
        int[] common={4,6,8,10,12,20,100};boolean standard=false;for(int s:common)if(lastSides==s)standard=true;
        final int[] chosen={standard?lastSides:0};ArrayList<Button> presets=new ArrayList<>();
        LinearLayout first=row(),second=row();setup.addView(first);space(setup,7);setup.addView(second);space(setup,12);
        LinearLayout custom=col();setup.addView(custom);EditText sides=num(custom,"Custom sides",String.valueOf(lastSides));
        Runnable paintPresets=()->{for(int i=0;i<presets.size();i++){int side=i<common.length?common[i]:0;Button b=presets.get(i);boolean active=side==chosen[0];b.setTextColor(active?BG:TEXT);b.setBackground(ripple(active?accent:SECONDARY,12));b.setSelected(active);}custom.setVisibility(chosen[0]==0?View.VISIBLE:View.GONE);};
        for(int i=0;i<8;i++){final int s=i<common.length?common[i]:0;LinearLayout r=i<4?first:second;if(i%4!=0)spaceHorizontal(r);Button b=button(s==0?"Custom":"D"+s,false,()->{chosen[0]=s;paintPresets.run();});presets.add(b);weight(r,b);}paintPresets.run();
        setup.addView(text("Number of dice",13,MUTED,true));space(setup,5);LinearLayout countRow=row();setup.addView(countRow);
        EditText qty=new EditText(this);qty.setTextColor(TEXT);qty.setTextSize(20);qty.setGravity(Gravity.CENTER);qty.setSingleLine(true);qty.setInputType(InputType.TYPE_CLASS_NUMBER);qty.setText(widgetDiceCount>0?Integer.toString(widgetDiceCount):saved("dice.qty","2"));qty.setBackground(bg(FIELD,12));qty.setContentDescription("Number of dice");
        Button minus=button("−",false,()->{int n=count(qty,100);if(n>1)qty.setText(""+(n-1));});minus.setContentDescription("Remove one die");countRow.addView(minus,new LinearLayout.LayoutParams(dp(52),dp(48)));spaceHorizontal(countRow);countRow.addView(qty,new LinearLayout.LayoutParams(0,dp(48),1));spaceHorizontal(countRow);Button plus=button("+",false,()->{int n=count(qty,100);if(n<100)qty.setText(""+(n+1));});plus.setContentDescription("Add one die");countRow.addView(plus,new LinearLayout.LayoutParams(dp(52),dp(48)));
        secondary(setup,"Add this dice setup to home screen",()->{int n=count(qty,100),s=chosen[0]==0?(int)number(sides,2,1000000):chosen[0];addWidget(ShortcutTarget.dice(n,s));});
        LinearLayout outcome=card(content);TextView total=text("—",40,accent,true);total.setGravity(Gravity.CENTER);outcome.addView(total);
        TextView label=text("Total",14,MUTED,true);label.setGravity(Gravity.CENTER);outcome.addView(label);
        LinearLayout grid=col();outcome.addView(grid);TextView individual=text("Roll to see results",15,MUTED,false);individual.setGravity(Gravity.CENTER);individual.setTextIsSelectable(true);outcome.addView(individual);
        final String[] last={""};
        Button roll=button("Roll dice",true,()->{});space(outcome,12);outcome.addView(roll);
        secondary(outcome,"Copy result",()->{if(last[0].isEmpty())error("Roll first");else copy(last[0]);});
        roll.setOnClickListener(v->{try{
            final int n=count(qty,100),s=chosen[0]==0?(int)number(sides,2,1000000):chosen[0];
            if(widgetDiceCount>0){widgetDiceCount=n;widgetDiceSides=s;}
            remember("dice.qty",val(qty));remember("dice.sides",""+s);List<Long> finalRoll=Chance.numbers(1,s,n,false);roll.setEnabled(false);
            Runnable animate=new Runnable(){int frame=0;public void run(){
                if(!"Dice".equals(screen)||!visible||!outcome.isAttachedToWindow()){roll.setEnabled(true);return;}
                if(frame++<6){displayDice(grid,Chance.numbers(1,s,n,false),s);total.setText("…");handler.postDelayed(this,55+frame*20);}
                else{
                    displayDice(grid,finalRoll,s);long sum=0;ArrayList<String> values=new ArrayList<>();for(long value:finalRoll){sum+=value;values.add(Long.toString(value));}
                    total.setText(""+sum);individual.setText(String.join(" · ",values));last[0]=n+" × D"+s+": "+String.join(", ",values)+"\nTotal: "+sum;TimerStore.history(MainActivity.this,"Dice",last[0]);
                    if(prefs().getBoolean("haptics",true))roll.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);roll.setEnabled(true);
                }
            }};animate.run();
        }catch(IllegalArgumentException e){error(e.getMessage());}});
    }
    private static final int[] WHEEL_COLORS={0xff267fbe,0xff4ba6aa,0xffab667d,0xff9174bc,0xffc18c45,0xff527ab1,0xff8c9f64,0xffb96b45};
    private class WheelView extends View {
        private List<String> names=Arrays.asList("A","B","C");private List<Double> weights=Arrays.asList(1.0,1.0,1.0);private List<Boolean> selectable=Arrays.asList(true,true,true);float rotation=0;private final Paint p=new Paint(3);
        WheelView(){super(MainActivity.this);setContentDescription("Random selection wheel");}
        void setSegments(WheelModel.Options options){
            names=options.displayNames.isEmpty()?Collections.singletonList("No options"):options.displayNames;
            weights=options.displayWeights.isEmpty()?Collections.singletonList(1.0):options.displayWeights;
            selectable=options.selectable.isEmpty()?Collections.singletonList(false):options.selectable;
            setContentDescription("Selection wheel: "+options.names.size()+" eligible options, "+options.inactive()+" grey unavailable");invalidate();
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float midX=getWidth()/2f,midY=getHeight()/2f+dp(4),radius=Math.min(getWidth(),getHeight())/2f-dp(16);
            if(radius<=0)return;RectF box=new RectF(midX-radius,midY-radius,midX+radius,midY+radius);
            c.save();c.rotate(rotation,midX,midY);double total=0;for(double w:weights)total+=w;float start=-90;
            for(int i=0;i<names.size();i++){float sweep=(float)(weights.get(i)/total*360);p.setColor(selectable.get(i)?WHEEL_COLORS[i%WHEEL_COLORS.length]:0xff596575);c.drawArc(box,start,sweep,true,p);
                if(names.size()<=16&&sweep>=12){c.save();c.rotate(start+sweep/2,midX,midY);p.setColor(selectable.get(i)?Color.WHITE:0xffd0d5dd);p.setTextSize(dp(12));p.setTypeface(Typeface.DEFAULT_BOLD);String label=names.get(i);while(label.length()>1&&p.measureText(label)>radius*.70f)label=label.substring(0,label.length()-1);if(!label.equals(names.get(i)))label+="…";c.drawText(label,midX+radius*.24f,midY+dp(4),p);c.restore();}
                start+=sweep;
            }p.setColor(BG);c.drawCircle(midX,midY,dp(13),p);p.setColor(TEXT);c.drawCircle(midX,midY,dp(5),p);c.restore();
            p.setColor(accent);Path pointer=new Path();pointer.moveTo(midX-dp(11),midY-radius-dp(6));pointer.lineTo(midX+dp(11),midY-radius-dp(6));pointer.lineTo(midX,midY-radius+dp(18));pointer.close();c.drawPath(pointer,p);
        }
    }
    private WheelModel.Options draftOptions(String raw,Set<Integer> removed){try{return WheelModel.regular(raw,removed);}catch(IllegalArgumentException e){return new WheelModel.Options();}}
    private void wheelWaitPanel(LinearLayout parent,JSONObject state,Runnable finished){
        if(!WheelWait.has(state))return;
        TextView countdown=text(WheelWait.status(state,System.currentTimeMillis()),20,accent,true);countdown.setGravity(Gravity.CENTER);parent.addView(countdown);
        String page=screen;wheelWaitRefresh=()->{if(!page.equals(screen)||wheelAnimating)return;long now=System.currentTimeMillis();if(!WheelWait.active(state,now)){wheelWaitRefresh=null;finished.run();}else countdown.setText(WheelWait.status(state,now));};
    }
    private void wheelTool(){
        heading(content,"Spin the wheel","Grey options cannot win. Reset removed options to reuse the wheel.");action(content,"Saved wheels & linked collections",()->show("Saved wheels"));secondary(content,"Wheel sequences",()->show("Wheel sequences"));space(content,12);LinearLayout c=card(content);
        EntryEditor entries=new EntryEditor(c,saved("wheel.entries","Option A\nOption B\nOption C"),"option",false,true,100);
        Set<Integer> removed=WheelModel.decodeRemoved(saved("wheel.removed",""));entries.grey=removed::contains;entries.render();
        c.addView(text("Editing the options resets their removed state.",13,MUTED,false));
        CheckBox remove=check(c,"Remove winner after spin",Boolean.parseBoolean(saved("wheel.remove","false")));
        Button save=button("Save this wheel",false,()->nameDraftWheel(entries.raw(),remove.isChecked(),new HashSet<>(removed)));c.addView(save);
        Button load=button("Load saved list",false,()->loadReusableEntries(entries));space(c,6);c.addView(load);
        WheelView wheel=new WheelView();c.addView(wheel,new LinearLayout.LayoutParams(-1,dp(270)));
        TextView status=text("",14,MUTED,true);status.setGravity(Gravity.CENTER);c.addView(status);
        TextView outcome=resultBox(c);Button spin=button("Spin",true,()->{});space(c,10);c.addView(spin);
        Button reset=button("Reset removed options",false,()->{});space(c,8);c.addView(reset);
        JSONObject waitState=WheelWait.single(this,"scratch");
        wheelWaitPanel(c,waitState,()->show("Wheel"));if(WheelWait.has(waitState))outcome.setText(waitState.optString("wheelWaitResult"));
        final boolean[] busy={false};final String[] oldRaw={entries.raw()};
        Runnable persist=()->{if(!prefs().edit().putString("tool.wheel.entries",entries.raw()).putString("tool.wheel.removed",WheelModel.encodeRemoved(removed)).putString("tool.wheel.remove",Boolean.toString(remove.isChecked())).putString(WheelWait.SINGLE,WheelWait.withSingle(this,"scratch",waitState)).commit())throw new IllegalStateException("Could not save wheel");WheelWait.schedule(this);};
        Runnable refresh=()->{WheelModel.Options options=draftOptions(entries.raw(),removed);wheel.setSegments(options);status.setText(options.names.size()+" available • "+options.inactive()+" grey");boolean ready=!busy[0]&&!WheelWait.has(waitState);spin.setEnabled(ready&&options.ready());reset.setEnabled(ready&&!removed.isEmpty());remove.setEnabled(ready);save.setEnabled(ready);load.setEnabled(ready);entries.setEnabled(ready);};
        entries.changed=()->{if(!oldRaw[0].equals(entries.raw())){removed.clear();oldRaw[0]=entries.raw();wheel.rotation=0;}persist.run();refresh.run();};
        remove.setOnCheckedChangeListener((b,checked)->persist.run());
        reset.setOnClickListener(v->{removed.clear();persist.run();wheel.rotation=0;refresh.run();});
        refresh.run();
        spin.setOnClickListener(v->{try{
            if(WheelWait.has(waitState))throw new IllegalArgumentException("Wait for the wheel timer to finish");
            WheelModel.Options options=WheelModel.regular(entries.raw(),removed);int winner=options.winner(Chance.RNG);String value=options.waitHidden.get(winner)?options.names.get(winner):WheelModel.resolveLabel(options.names.get(winner),Chance.RNG);
            // Save the removed option and result before animation; closing cannot reroll it.
            WheelStore.Spin draw=new WheelStore.Spin(value,options,winner,value);WheelWait.arm(waitState,draw,System.currentTimeMillis()+WheelWait.REVEAL_DELAY_MS);TimerStore.put(waitState,"wheelName","Wheel");
            if(remove.isChecked())removed.add(options.indices.get(winner));persist.run();TimerStore.history(this,"Wheel",draw.result);
            busy[0]=true;spin.setEnabled(false);reset.setEnabled(false);remove.setEnabled(false);save.setEnabled(false);load.setEnabled(false);entries.setEnabled(false);
            animateSpin(wheel,draw,()->{if(WheelWait.has(waitState)){show("Wheel");return;}outcome.setText(draw.displayResult());if(prefs().getBoolean("haptics",true))outcome.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);busy[0]=false;remove.setEnabled(true);save.setEnabled(true);load.setEnabled(true);entries.setEnabled(true);refresh.run();});
        }catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());}});
    }
    private void nameDraftWheel(String raw,boolean removeWinner,Set<Integer> removed){
        LinearLayout body=col();body.setPadding(dp(20),dp(10),dp(20),dp(10));EditText name=str(body,"Wheel name","");
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Save wheel").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.show();styleEditorDialog(d);
        d.getButton(-1).setOnClickListener(v->{try{WheelStore.upsert(this,UUID.randomUUID().toString(),val(name),false,raw,Collections.emptyList(),removeWinner,removed);d.dismiss();show("Saved wheels");}catch(IllegalArgumentException e){name.setError(e.getMessage());}});
    }
    private void savedWheelsPage(){
        heading(content,"Saved wheels","Use a saved wheel directly or include it in a random timer.");
        action(content,"Wheel sequences",()->show("Wheel sequences"));space(content,8);
        LinearLayout actions=row();content.addView(actions);weight(actions,button("+ New wheel",true,()->editSavedWheel(null)));spaceHorizontal(actions);weight(actions,button("+ Linked collection",false,()->editCollection(null)));space(content,12);
        JSONArray a=WheelStore.read(this);
        if(a.length()==0){LinearLayout c=card(content);c.addView(text("No saved wheels yet",18,TEXT,true));c.addView(text("A linked collection automatically creates an Add wheel and a Remove wheel from the same quantities.",14,MUTED,false));}
        for(int i=0;i<a.length();i++){JSONObject r=a.optJSONObject(i);if(r==null)continue;boolean linked=r.optBoolean("collection");LinearLayout c=card(content);
            c.addView(text(r.optString("name"),20,TEXT,true));space(c,5);
            if(linked){
                List<WheelModel.Item> items=WheelStore.items(r);
                c.addView(text(WheelModel.stockSummary(items),14,accent,true));
                c.addView(text(collectionMode(r),13,MUTED,false));
                for(WheelModel.Item item:items.subList(0,Math.min(4,items.size())))c.addView(text(item.name+"  •  "+WheelModel.stockText(item),14,TEXT,false));
                secondary(c,"View stock ("+items.size()+")",()->showCollectionStock(r.optString("id")));
                LinearLayout pair=row();space(c,8);c.addView(pair);
                for(boolean add:new boolean[]{true,false}){WheelStore.Choice w=new WheelStore.Choice(r,add);Button b=button(add?"Open Add":"Open Remove",true,()->{savedWheelId=w.id;show("Saved spin");});if(!add)spaceHorizontal(pair);weight(pair,b);}
                secondary(c,"Random Add / Remove",()->{JSONArray records=WheelStore.read(this);WheelStore.Choice chosen=WheelStore.chooseAlarm(records,new JSONArray().put(WheelAlarmChoice.id(r.optString("id"),WheelAlarmChoice.BOTH)),Chance.RNG);if(chosen==null){error("No eligible options remain");return;}savedWheelId=chosen.id;show("Saved spin");});
            }else{WheelStore.Choice w=new WheelStore.Choice(r,true);c.addView(text(w.options().names.size()+" available • "+w.options().inactive()+" grey"+(w.removeWinner()?" • Remove winners":""),14,MUTED,false));action(c,"Open wheel",()->{savedWheelId=w.id;show("Saved spin");});}
            LinearLayout tools=row();space(c,8);c.addView(tools);weight(tools,button("Edit",false,()->{if(linked)editCollection(r);else editSavedWheel(r);}));spaceHorizontal(tools);
            weight(tools,button("Delete",false,()->new AlertDialog.Builder(this).setTitle("Delete "+r.optString("name")+"?").setMessage("Timers will skip this wheel after deletion.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{WheelStore.delete(this,r.optString("id"));show("Saved wheels");}).show()));
        }
    }
    private void sequencesPage(){
        heading(content,"Wheel sequences","Spin wheels in order. Earlier results can unlock different wheels.");
        JSONObject run=WheelSequence.manual(this);
        if(run!=null&&!run.optBoolean("done"))action(content,"Resume "+run.optString("name"),()->show("Sequence run"));
        action(content,"+ New sequence",()->editSequence(null));secondary(content,"Manage saved wheels",()->show("Saved wheels"));space(content,12);
        for(JSONObject cfg:WheelSequence.rows(WheelSequence.read(this))){
            LinearLayout c=card(content);c.addView(text(cfg.optString("name"),21,TEXT,true));
            List<JSONObject> stages=WheelSequence.rows(WheelSequence.arr(cfg,"stages"));List<String> names=new ArrayList<>();
            for(int i=0;i<stages.size();i++)names.add(WheelSequence.stageName(stages.get(i),i));
            c.addView(text(String.join(" → ",names),14,MUTED,false));
            action(c,"Start sequence",()->startSequence(cfg));secondary(c,"Add to home screen",()->addWidget(new ShortcutTarget("sequence",cfg.optString("id"),cfg.optString("name"))));
            LinearLayout actions=row();space(c,8);c.addView(actions);weight(actions,button("Edit",false,()->editSequence(cfg)));spaceHorizontal(actions);
            weight(actions,button("Delete",false,()->new AlertDialog.Builder(this).setTitle("Delete sequence?").setMessage("Future timer rounds using this sequence will stop. An already open round can finish.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,b)->{WheelSequence.delete(this,cfg.optString("id"));show("Wheel sequences");}).show()));
        }
        if(run!=null&&run.optBoolean("done"))secondary(content,"View last sequence result",()->show("Sequence run"));
    }
    private void startSequence(JSONObject cfg){
        Runnable start=()->{JSONArray records=WheelStore.read(this);WheelSequence.saveManual(this,WheelSequence.begin(cfg,records,Long.MAX_VALUE,true,Chance.RNG),records);show("Sequence run");};
        JSONObject old=WheelSequence.manual(this);
        if(old!=null&&!old.optBoolean("done"))new AlertDialog.Builder(this).setTitle("Sequence in progress").setMessage("Starting a new sequence ends the previous run. Its completed spins and stock changes are kept.").setNegativeButton("Cancel",null).setNeutralButton("Resume",(d,b)->show("Sequence run")).setPositiveButton("Start new",(d,b)->start.run()).show();else start.run();
    }
    private void manualSequencePage(){
        JSONObject run=WheelSequence.manual(this);if(run==null){heading(content,"No sequence in progress","Choose a saved sequence to start.");action(content,"Wheel sequences",()->show("Wheel sequences"));return;}
        if(run.optBoolean("done")){
            heading(content,"Sequence complete",run.optString("name"));LinearLayout c=card(content);TextView summary=text(WheelSequence.summary(run),20,TEXT,true);summary.setGravity(Gravity.CENTER);c.addView(summary);
            action(c,"Copy result",()->copy(WheelSequence.summary(run)));secondary(c,"Back to sequences",()->show("Wheel sequences"));return;
        }
        JSONArray records=WheelStore.read(this);WheelStore.Choice w=WheelStore.choice(records,run.optString("pendingWheel"));
        heading(content,run.optString("wheelName"),run.optString("name")+" • "+WheelSequence.position(run)+" • "+run.optInt("spinsLeft")+" spins left");
        LinearLayout c=card(content);WheelView wheel=wheelPreview(c,w==null?new WheelModel.Options():w.options());
        TextView outcome=text(WheelWait.has(run)?run.optString("wheelWaitResult"):WheelSequence.summary(run),20,TEXT,true);outcome.setGravity(Gravity.CENTER);c.addView(outcome);
        Button spin=button("Spin",true,()->{});c.addView(spin);spin.setEnabled(WheelSequence.canSpin(run,records,Long.MAX_VALUE));
        Button skip=button("Skip this wheel",false,()->{JSONObject fresh=WheelSequence.manual(this);if(!sameSequenceRun(run,fresh))return;JSONArray a=WheelStore.read(this);WheelSequence.skip(fresh,a,Long.MAX_VALUE,true,Chance.RNG);saveManualSequence(fresh,a);show("Sequence run");});space(c,8);c.addView(skip);
        Button finish=button("Finish sequence",false,()->{JSONObject fresh=WheelSequence.manual(this);if(!sameSequenceRun(run,fresh))return;WheelSequence.finish(fresh);saveManualSequence(fresh,WheelStore.read(this));show("Sequence run");});space(c,8);c.addView(finish);
        if(WheelWait.has(run)){skip.setEnabled(false);finish.setEnabled(false);wheelWaitPanel(c,run,()->show("Sequence run"));}
        else if(!spin.isEnabled())c.addView(text("No eligible options remain. Skip this wheel to continue.",14,MUTED,false));
        Button next=button("Continue",true,()->show("Sequence run"));next.setVisibility(View.GONE);c.addView(next);
        spin.setOnClickListener(v->{try{
            JSONObject fresh=WheelSequence.manual(this);if(!sameSequenceRun(run,fresh))throw new IllegalArgumentException("This sequence has moved on");
            JSONArray a=WheelStore.read(this);String wheelName=fresh.optString("wheelName");WheelStore.Spin draw=WheelSequence.spin(fresh,a,Long.MAX_VALUE,true,Chance.RNG,System.currentTimeMillis()+WheelWait.REVEAL_DELAY_MS);
            saveManualSequence(fresh,a);TimerStore.history(this,run.optString("name")+" — "+wheelName,draw.result);
            spin.setEnabled(false);skip.setEnabled(false);finish.setEnabled(false);
            animateSpin(wheel,draw,()->{if(WheelWait.has(fresh)){show("Sequence run");return;}outcome.setText(draw.displayResult());boolean changed=fresh.optInt("stageIndex")!=run.optInt("stageIndex")||fresh.optInt("queueIndex")!=run.optInt("queueIndex");
                next.setText(fresh.optBoolean("done")?"View results":changed?"Next wheel: "+fresh.optString("wheelName"):draw.respin?"Respin this wheel":"Next spin ("+fresh.optInt("spinsLeft")+" left)");
                next.setVisibility(View.VISIBLE);spin.setVisibility(View.GONE);skip.setVisibility(View.GONE);finish.setVisibility(View.GONE);});
        }catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());show("Sequence run");}});
    }
    private boolean sameSequenceRun(JSONObject expected,JSONObject fresh){return fresh!=null&&!fresh.optBoolean("done")&&expected.optString("session").equals(fresh.optString("session"))&&expected.optInt("total")==fresh.optInt("total")&&expected.optInt("stageIndex")==fresh.optInt("stageIndex")&&expected.optInt("queueIndex")==fresh.optInt("queueIndex");}
    private void saveManualSequence(JSONObject run,JSONArray records){WheelSequence.saveManual(this,run,records);if(run.optBoolean("done"))TimerStore.history(this,run.optString("name"),WheelSequence.summary(run));}
    private void editSequence(JSONObject original){
        if(WheelStore.alarmTargets(WheelStore.read(this)).isEmpty()){error("Create saved wheels before building a sequence");show("Saved wheels");return;}
        show("Edit sequence");heading(content,original==null?"New wheel sequence":"Edit wheel sequence","");
        LinearLayout details=card(content);EditText name=str(details,"Sequence name",original==null?"":original.optString("name"));
        List<JSONObject> stages=original==null?new ArrayList<>():WheelSequence.rows(WheelSequence.arr(WheelSequence.copy(original),"stages"));
        LinearLayout list=col();content.addView(list);Runnable[] render=new Runnable[1];
        render[0]=()->{
            list.removeAllViews();
            for(int i=0;i<stages.size();i++){
                final int index=i;JSONObject stage=stages.get(i);
                LinearLayout c=card(list);c.addView(text((i+1)+". "+WheelSequence.stageName(stage,i),20,TEXT,true));
                c.addView(text(stage.optBoolean("all")?"Run every unlocked wheel in order":"Randomly choose one unlocked wheel",14,MUTED,false));
                LinearLayout controls=row();space(c,6);c.addView(controls);weight(controls,button("Settings",false,()->stageSettings(stage,render[0])));spaceHorizontal(controls);
                Button up=button("↑",false,()->{Collections.swap(stages,index,index-1);render[0].run();});up.setEnabled(i>0);up.setContentDescription("Move stage up");weight(controls,up);spaceHorizontal(controls);
                Button down=button("↓",false,()->{Collections.swap(stages,index,index+1);render[0].run();});down.setEnabled(i+1<stages.size());down.setContentDescription("Move stage down");weight(controls,down);spaceHorizontal(controls);
                weight(controls,button("×",false,()->new AlertDialog.Builder(this).setTitle("Delete stage?").setMessage("Conditions referring to this stage must be updated before saving.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,b)->{stages.remove(index);render[0].run();}).show()));
                List<JSONObject> candidates=WheelSequence.rows(WheelSequence.arr(stage,"choices"));List<JSONObject> prior=new ArrayList<>(stages.subList(0,index));
                for(int j=0;j<candidates.size();j++){
                    final int n=j;JSONObject candidate=candidates.get(j);LinearLayout entry=col();entry.setPadding(dp(12),dp(10),dp(12),dp(10));entry.setBackground(bg(FIELD,12));space(c,8);c.addView(entry);
                    entry.addView(text(sequenceTargetLabel(candidate.optString("target"),candidate.optString("label")),17,TEXT,true));
                    int min=candidate.optInt("min",1),max=candidate.optInt("max",1);
                    entry.addView(text((min==max?Integer.toString(min):min+"–"+max)+" spins",13,MUTED,false));
                    List<JSONObject> rules=WheelSequence.rows(WheelSequence.arr(candidate,"rules"));
                    if(rules.isEmpty())entry.addView(text("Always eligible if wheel has stock",13,MUTED,false));
                    else for(JSONObject rule:rules)entry.addView(text("If "+sequenceRuleLabel(rule,stages),13,accent,false));
                    LinearLayout buttons=row();entry.addView(buttons);
                    weight(buttons,button("Edit",false,()->sequenceChoiceDialog(candidate,prior,chosen->{candidates.set(n,chosen);TimerStore.put(stage,"choices",WheelSequence.json(candidates));render[0].run();})));spaceHorizontal(buttons);
                    if(stage.optBoolean("all")&&n>0){weight(buttons,button("↑",false,()->{Collections.swap(candidates,n,n-1);TimerStore.put(stage,"choices",WheelSequence.json(candidates));render[0].run();}));spaceHorizontal(buttons);}
                    if(stage.optBoolean("all")&&n+1<candidates.size()){weight(buttons,button("↓",false,()->{Collections.swap(candidates,n,n+1);TimerStore.put(stage,"choices",WheelSequence.json(candidates));render[0].run();}));spaceHorizontal(buttons);}
                    weight(buttons,button("×",false,()->{candidates.remove(n);TimerStore.put(stage,"choices",WheelSequence.json(candidates));render[0].run();}));
                }
                if(candidates.size()<WheelSequence.MAX_CHOICES)secondary(c,"+ Add wheel",()->sequenceChoiceDialog(null,prior,chosen->{candidates.add(chosen);TimerStore.put(stage,"choices",WheelSequence.json(candidates));render[0].run();}));
            }
        };
        render[0].run();
        secondary(content,"+ Add stage",()->{if(stages.size()>=WheelSequence.MAX_STAGES)throw new IllegalArgumentException("Maximum 20 stages");stages.add(WheelSequence.stage());render[0].run();});
        action(content,"Save sequence",()->{
            JSONObject cfg=WheelSequence.obj("id",original==null?UUID.randomUUID().toString():original.optString("id"),"name",val(name),"stages",WheelSequence.json(stages));
            WheelSequence.saveDefinition(this,cfg);show("Wheel sequences");
        });
    }
    private LinearLayout sequenceDialogBody(){LinearLayout body=col();body.setPadding(dp(20),dp(12),dp(20),dp(12));return body;}
    private AlertDialog sequenceDialog(String title,LinearLayout body,Runnable save){
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        d.show();styleEditorDialog(d);d.getButton(-1).setOnClickListener(v->{try{save.run();d.dismiss();}catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());}});return d;
    }
    private void stageSettings(JSONObject stage,Runnable refresh){
        LinearLayout body=sequenceDialogBody();EditText name=str(body,"Stage name (optional)",stage.optString("name"));
        RadioGroup mode=options(body,new String[]{"Randomly choose one unlocked wheel","Run all unlocked wheels in order"},stage.optBoolean("all")?1:0);
        sequenceDialog("Stage settings",body,()->{TimerStore.put(stage,"name",val(name));TimerStore.put(stage,"all",selected(mode)==1);refresh.run();});
    }
    private String sequenceTargetLabel(String id,String fallback){for(WheelStore.AlarmTarget target:WheelStore.alarmTargets(WheelStore.read(this)))if(target.id.equals(id))return target.label;return fallback+" (deleted)";}
    private String sequenceStageLabel(String id,List<JSONObject> stages){for(int i=0;i<stages.size();i++)if(stages.get(i).optString("id").equals(id))return WheelSequence.stageName(stages.get(i),i);return "Missing stage";}
    private String sequenceRuleLabel(JSONObject rule,List<JSONObject> stages){
        String source=rule.optString("source");
        if("result".equals(rule.optString("kind")))return sequenceStageLabel(source,stages)+" rolled “"+rule.optString("value")+"”";
        JSONObject collection=WheelStore.find(WheelStore.read(this),rule.optString("collection"));
        return (collection==null?"Missing collection":collection.optString("name"))+" has "+rule.optString("item")+" "+(rule.optBoolean("owned")?"owned":"available")+(rule.optString("item").contains("{result}")?" (from "+sequenceStageLabel(source,stages)+")":"");
    }
    private void sequenceChoiceDialog(JSONObject original,List<JSONObject> prior,java.util.function.Consumer<JSONObject> accept){
        List<WheelStore.AlarmTarget> targets=WheelStore.alarmTargets(WheelStore.read(this));
        if(targets.isEmpty()){error("Create a saved wheel first");return;}
        LinearLayout body=sequenceDialogBody();List<String> names=new ArrayList<>();names.add("Choose a wheel");int index=0;
        for(WheelStore.AlarmTarget target:targets){names.add(target.label);if(original!=null&&target.id.equals(original.optString("target")))index=names.size()-1;}
        Spinner wheel=choice(body,"Wheel",names.toArray(new String[0]),index);
        int oldMin=original==null?1:original.optInt("min",1),oldMax=original==null?1:original.optInt("max",1);
        RadioGroup mode=options(body,new String[]{"Fixed spins","Random spin count"},oldMin==oldMax?0:1);
        EditText min=num(body,"Spins / minimum",Integer.toString(oldMin)),max=num(body,"Maximum spins",Integer.toString(oldMax));
        Runnable visibility=()->max.setVisibility(selected(mode)==1?View.VISIBLE:View.GONE);mode.setOnCheckedChangeListener((g,id)->visibility.run());visibility.run();
        body.addView(text("Unlock conditions (optional)",18,TEXT,true));body.addView(text("All conditions must match. With no conditions, the wheel is always eligible when it has stock.",13,MUTED,false));
        List<JSONObject> rules=original==null?new ArrayList<>():WheelSequence.rows(WheelSequence.arr(WheelSequence.copy(original),"rules"));
        LinearLayout list=col();body.addView(list);Runnable[] render=new Runnable[1];
        render[0]=()->{list.removeAllViews();for(int k=0;k<rules.size();k++){
            int n=k;JSONObject rule=rules.get(k);LinearLayout row=row();list.addView(row);TextView label=text(sequenceRuleLabel(rule,prior),14,TEXT,false);weight(row,label);spaceHorizontal(row);Button remove=button("×",false,()->{rules.remove(n);render[0].run();});row.addView(remove,new LinearLayout.LayoutParams(dp(48),dp(48)));
        }};
        render[0].run();
        if(!prior.isEmpty())secondary(body,"+ Previous result",()->{if(rules.size()>=WheelSequence.MAX_RULES)throw new IllegalArgumentException("Maximum 12 conditions");resultRuleDialog(prior,r->{rules.add(r);render[0].run();});});
        secondary(body,"+ Stock condition",()->{if(rules.size()>=WheelSequence.MAX_RULES)throw new IllegalArgumentException("Maximum 12 conditions");stockRuleDialog(prior,r->{rules.add(r);render[0].run();});});
        sequenceDialog(original==null?"Add wheel to stage":"Edit wheel in stage",body,()->{
            int i=wheel.getSelectedItemPosition()-1;if(i<0||i>=targets.size())throw new IllegalArgumentException("Choose a saved wheel");
            int lo=count(min,100),hi=selected(mode)==0?lo:count(max,100);if(lo>hi)throw new IllegalArgumentException("Minimum exceeds maximum");
            WheelStore.AlarmTarget target=targets.get(i);accept.accept(WheelSequence.obj("target",target.id,"label",target.label,"min",lo,"max",hi,"rules",WheelSequence.json(rules)));
        });
    }
    private void resultRuleDialog(List<JSONObject> prior,java.util.function.Consumer<JSONObject> accept){
        LinearLayout body=sequenceDialogBody();List<String> names=new ArrayList<>();for(int i=0;i<prior.size();i++)names.add(WheelSequence.stageName(prior.get(i),i));
        Spinner stage=choice(body,"Earlier stage",names.toArray(new String[0]),prior.size()-1);
        EditText value=str(body,"Required result","");value.setHint("e.g. Red");
        secondary(body,"Choose result from wheel options",()->{
            JSONObject s=prior.get(stage.getSelectedItemPosition());Set<String> values=new LinkedHashSet<>();JSONArray wheels=WheelStore.read(this);
            for(JSONObject c:WheelSequence.rows(WheelSequence.arr(s,"choices"))){
                String target=c.optString("target");
                for(WheelStore.Choice w:WheelStore.choices(wheels))if(w.id.equals(target)||w.linked&&target.equals(w.record.optString("id")+":both"))values.addAll(w.options().displayNames);
            }
            if(values.isEmpty()){error("No options available. Type the result instead.");return;}
            String[] entries=values.toArray(new String[0]);AlertDialog d=new AlertDialog.Builder(this).setTitle("Required result").setItems(entries,(dialog,n)->value.setText(entries[n])).setNegativeButton("Cancel",null).create();d.show();styleEditorDialog(d);
        });
        body.addView(text("Matches any completed spin from that stage, ignoring capitalization. For random number templates, enter the resolved result.",13,MUTED,false));
        sequenceDialog("Previous result condition",body,()->{if(val(value).isEmpty())throw new IllegalArgumentException("Enter a result");accept.accept(WheelSequence.obj("kind","result","source",prior.get(stage.getSelectedItemPosition()).optString("id"),"value",val(value)));});
    }
    private void stockRuleDialog(List<JSONObject> prior,java.util.function.Consumer<JSONObject> accept){
        List<JSONObject> collections=new ArrayList<>();for(JSONObject c:WheelSequence.rows(WheelStore.read(this)))if(c.optBoolean("collection"))collections.add(c);
        if(collections.isEmpty()){error("Create a linked collection first");return;}
        LinearLayout body=sequenceDialogBody();List<String> names=new ArrayList<>();for(JSONObject c:collections)names.add(c.optString("name"));
        Spinner collection=choice(body,"Linked collection",names.toArray(new String[0]),0);EditText item=str(body,"Required item","");
        secondary(body,"Choose stock item",()->{JSONObject c=collections.get(collection.getSelectedItemPosition());List<WheelModel.Item> items=WheelStore.items(c);if(items.isEmpty()){error("Collection is empty");return;}String[] labels=new String[items.size()];for(int i=0;i<items.size();i++)labels[i]=items.get(i).name;AlertDialog d=new AlertDialog.Builder(this).setTitle("Required item").setItems(labels,(dialog,n)->item.setText(labels[n])).setNegativeButton("Cancel",null).create();d.show();styleEditorDialog(d);});
        RadioGroup stock=options(body,new String[]{"Available to add","Currently owned"},0);
        List<String> stages=new ArrayList<>();stages.add("Exact item name");for(int i=0;i<prior.size();i++)stages.add(WheelSequence.stageName(prior.get(i),i));
        Spinner source=choice(body,"Optional result in item name",stages.toArray(new String[0]),0);
        body.addView(text("Example: {result} Skittles uses the selected earlier stage's result, such as Red Skittles. This checks stock without spending it.",13,MUTED,false));
        sequenceDialog("Stock condition",body,()->{String pattern=val(item);int i=source.getSelectedItemPosition()-1;if(pattern.isEmpty())throw new IllegalArgumentException("Enter a stock item");if(pattern.contains("{result}")&&i<0)throw new IllegalArgumentException("Choose the earlier stage for {result}");
            accept.accept(WheelSequence.obj("kind","stock","collection",collections.get(collection.getSelectedItemPosition()).optString("id"),"item",pattern,"owned",selected(stock)==1,"source",i<0?"":prior.get(i).optString("id")));});
    }
    private void editSavedWheel(JSONObject r){
        show("Edit wheel");heading(content,r==null?"New saved wheel":"Edit saved wheel","Each option can have its own weight.");LinearLayout c=card(content);
        EditText name=str(c,"Wheel name",r==null?"":r.optString("name"));EntryEditor editor=new EntryEditor(c,r==null?"":r.optString("entries"),"option",false,true,100);
        secondary(c,"Load saved list",()->loadReusableEntries(editor));
        CheckBox remove=check(c,"Remove winner after spin (including timer spins)",r!=null&&r.optBoolean("removeWinner"));
        c.addView(text("Changing the option list resets its removed options. Changing its name or removal mode preserves them.",13,MUTED,false));
        action(c,"Save wheel",()->{Set<Integer> removed=r!=null&&r.optString("entries").equals(editor.raw())?WheelModel.decodeRemoved(r.optString("removed")):Collections.emptySet();
            WheelStore.upsert(this,r==null?UUID.randomUUID().toString():r.optString("id"),val(name),false,editor.raw(),Collections.emptyList(),remove.isChecked(),removed);show("Saved wheels");});
    }
    private String collectionMode(JSONObject r){return r.optBoolean("returnToStock",true)?"Remove returns copies to Add stock":"Remove uses copies up";}
    private void showCollectionStock(String id){
        JSONObject r=WheelStore.find(WheelStore.read(this),id);if(r==null){error("Collection no longer available");return;}
        LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(12));
        List<WheelModel.Item> items=WheelStore.items(r);body.addView(text(WheelModel.stockSummary(items),15,accent,true));body.addView(text(collectionMode(r),14,MUTED,false));space(body,10);
        for(WheelModel.Item item:items){body.addView(text(item.name,16,TEXT,true));body.addView(text(WheelModel.stockText(item),14,MUTED,false));space(body,10);}
        ScrollView sc=new ScrollView(this);sc.addView(body);AlertDialog d=new AlertDialog.Builder(this).setTitle(r.optString("name")+" stock").setView(sc).setNegativeButton("Done",null).create();d.show();styleEditorDialog(d);
    }
    private void editCollection(JSONObject r){
        show("Edit collection");heading(content,r==null?"New linked collection":"Edit linked collection","Owned copies can be removed; available copies can be added.");
        LinearLayout c=card(content);EditText name=str(c,"Collection name",r==null?"":r.optString("name"));ArrayList<WheelModel.Item> items=r==null?new ArrayList<>():WheelStore.items(r);
        String originalStock=r==null?null:WheelStore.itemsJson(items).toString();
        CheckBox returns=check(c,"Return removed items to Add stock",r==null||r.optBoolean("returnToStock",true));
        c.addView(text("Off: removed copies are used up until you restore them.",13,MUTED,false));space(c,10);
        TextView summary=text("",14,accent,true);c.addView(summary);space(c,8);
        LinearLayout rows=col();c.addView(rows);LinearLayout actions=row();c.addView(actions);
        Runnable[] render={null};Button add=button("+ Add item",false,()->collectionItemDialog(items,-1,render[0]));weight(actions,add);spaceHorizontal(actions);Button paste=button("Paste items",false,()->collectionPasteDialog(items,render[0]));weight(actions,paste);
        if(r==null)secondary(c,"Load saved list",()->chooseReusableList(source->{List<WheelModel.Item> next=source.collection();items.clear();items.addAll(next);render[0].run();}));
        Button restore=button("Restore used copies to stock",false,()->new AlertDialog.Builder(this).setTitle("Restore used copies?").setMessage("Used copies become available to Add again. Your owned quantities stay the same. Save linked wheels to apply.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{List<WheelModel.Item> next=WheelModel.restoreUsed(items);items.clear();items.addAll(next);render[0].run();}).show());c.addView(restore);
        render[0]=()->{
            rows.removeAllViews();
            summary.setText(items.size()+" items • "+WheelModel.stockSummary(items));
            restore.setVisibility(WheelModel.hasUsed(items)?View.VISIBLE:View.GONE);
            if(items.isEmpty())rows.addView(text("No items yet",14,MUTED,false));
            for(int i=0;i<Math.min(items.size(),4);i++){int index=i;WheelModel.Item item=items.get(i);LinearLayout line=row();line.setPadding(dp(10),dp(5),dp(5),dp(5));line.setBackground(bg(FIELD,12));LinearLayout label=col();label.addView(text(item.name,16,TEXT,true));label.addView(text(WheelModel.stockText(item),13,MUTED,false));weight(line,label);
                Button edit=button("Edit",false,()->collectionItemDialog(items,index,render[0]));line.addView(edit,new LinearLayout.LayoutParams(dp(65),dp(48)));spaceHorizontal(line);Button del=button("×",false,()->{items.remove(index);render[0].run();});del.setContentDescription("Remove "+item.name);line.addView(del,new LinearLayout.LayoutParams(dp(48),dp(48)));rows.addView(line);space(rows,6);
            }
            if(items.size()>4){Button more=button("Manage all ("+items.size()+")",false,()->collectionManage(items,render[0]));rows.addView(more);space(rows,6);}
            add.setEnabled(items.size()<WheelModel.MAX);paste.setEnabled(items.size()<WheelModel.MAX);
        };render[0].run();
        action(c,"Save linked wheels",()->{WheelStore.upsertCollection(this,r==null?UUID.randomUUID().toString():r.optString("id"),val(name),items,returns.isChecked(),originalStock);show("Saved wheels");});
    }
    private void collectionManage(ArrayList<WheelModel.Item> items,Runnable changed){
        String[] labels=items.stream().map(i->i.name+"  •  "+WheelModel.stockText(i)).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle("Manage items").setItems(labels,(d,w)->new AlertDialog.Builder(this).setTitle(items.get(w).name).setItems(new String[]{"Edit","Remove"},(dd,choice)->{if(choice==0)collectionItemDialog(items,w,changed);else{items.remove(w);changed.run();}}).show()).setNegativeButton("Done",null).show();
    }
    private void collectionPasteDialog(ArrayList<WheelModel.Item> items,Runnable changed){
        LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(4));
        body.addView(text("One item per line. Optional: item | total | owned",14,MUTED,false));space(body,8);
        EditText input=multiline(body,"Items","");input.setHint("Black string | 6 | 0\nYellow\nWhite | 2 | 1");ScrollView sc=new ScrollView(this);sc.addView(body);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Paste items").setView(sc).setNegativeButton("Cancel",null).setPositiveButton("Add all",null).create();dlg.show();styleEditorDialog(dlg);
        dlg.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{try{List<WheelModel.Item> next=CollectionEntries.append(items,val(input));items.clear();items.addAll(next);changed.run();dlg.dismiss();}catch(IllegalArgumentException e){input.setError(e.getMessage());}});
        focusPromptField(dlg,input,false);
    }
    private void collectionItemDialog(ArrayList<WheelModel.Item> items,int index,Runnable changed){
        boolean adding=index<0;if(adding&&items.size()>=WheelModel.MAX)throw new IllegalArgumentException("Collection is full");
        WheelModel.Item old=adding?null:items.get(index);LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText name=str(body,"Item name",adding?"":old.name);name.setHint("Enter a name");
        LinearLayout quantities=row();body.addView(quantities);LinearLayout left=col(),right=col();weight(quantities,left);spaceHorizontal(quantities);weight(quantities,right);
        EditText total=num(left,"Total copies",adding?"1":Long.toString(old.total)),owned=num(right,"Already owned",adding?"0":Long.toString(old.owned));total.setSelectAllOnFocus(true);owned.setSelectAllOnFocus(true);
        EditText used=adding?null:num(body,"Used up",Long.toString(old.used));if(used!=null)used.setSelectAllOnFocus(true);
        TextView status=text(adding?"Add keeps this prompt open for the next item.":"Owned plus used cannot exceed total copies.",13,MUTED,false);body.addView(status);space(body,6);
        ScrollView sc=new ScrollView(this);sc.addView(body);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(adding?"Add items":"Edit item").setView(sc).setNegativeButton(adding?"Done":"Cancel",null).setPositiveButton(adding?"Add":"Save",null).create();
        int[] added={0};
        Runnable submit=()->{
            name.setError(null);total.setError(null);owned.setError(null);if(used!=null)used.setError(null);
            long a,b,u=0;
            try{a=number(total,1,Picker.MAX_STOCK);}catch(IllegalArgumentException e){total.setError(e.getMessage());focusPromptField(dlg,total,true);return;}
            try{b=number(owned,0,Picker.MAX_STOCK);}catch(IllegalArgumentException e){owned.setError(e.getMessage());focusPromptField(dlg,owned,true);return;}
            if(b>a){owned.setError("Cannot exceed total copies");focusPromptField(dlg,owned,true);return;}
            if(used!=null){try{u=number(used,0,a-b);}catch(IllegalArgumentException e){used.setError("Owned plus used cannot exceed total copies");focusPromptField(dlg,used,true);return;}}
            try{
                WheelModel.Item item=new WheelModel.Item(val(name),a,b,u);
                List<WheelModel.Item> next=CollectionEntries.put(items,index,item);items.clear();items.addAll(next);changed.run();
                if(!adding){dlg.dismiss();return;}
                if(items.size()>=WheelModel.MAX){dlg.dismiss();error("Collection is full");return;}
                added[0]++;name.setText("");total.setText("1");owned.setText("0");status.setText(added[0]+" added • Ready for the next item");
                sc.smoothScrollTo(0,0);focusPromptField(dlg,name,false);
            }catch(IllegalArgumentException e){name.setError(e.getMessage());focusPromptField(dlg,name,false);}
        };
        name.setImeOptions(EditorInfo.IME_ACTION_NEXT|EditorInfo.IME_FLAG_NO_EXTRACT_UI);total.setImeOptions(EditorInfo.IME_ACTION_NEXT|EditorInfo.IME_FLAG_NO_EXTRACT_UI);owned.setImeOptions((adding?EditorInfo.IME_ACTION_DONE:EditorInfo.IME_ACTION_NEXT)|EditorInfo.IME_FLAG_NO_EXTRACT_UI);if(adding)owned.setImeActionLabel("Add",EditorInfo.IME_ACTION_DONE);else{used.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);used.setImeActionLabel("Save",EditorInfo.IME_ACTION_DONE);}
        TextView.OnEditorActionListener listener=(v,actionId,event)->{
            if(!promptEnter(actionId,event))return false;if(event!=null&&(event.getAction()!=KeyEvent.ACTION_DOWN||event.getRepeatCount()!=0))return true;
            if(v==name)focusPromptField(dlg,total,true);else if(v==total)focusPromptField(dlg,owned,true);else if(v==owned&&used!=null)focusPromptField(dlg,used,true);else submit.run();return true;
        };
        name.setOnEditorActionListener(listener);total.setOnEditorActionListener(listener);owned.setOnEditorActionListener(listener);if(used!=null)used.setOnEditorActionListener(listener);
        dlg.show();styleEditorDialog(dlg);dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dlg.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->submit.run());focusPromptField(dlg,name,false);
    }
    private void animateSpin(WheelView wheel,WheelStore.Spin spin,Runnable done){
        wheelAnimating=true;
        float target=(float)spin.options.winnerRotation(spin.winner),delta=(target-wheel.rotation%360+360)%360;
        wheel.setSegments(spin.options);android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofFloat(wheel.rotation,wheel.rotation+1440+delta);anim.setDuration(WheelWait.REVEAL_DELAY_MS);anim.setInterpolator(new DecelerateInterpolator());anim.addUpdateListener(a->{wheel.rotation=(float)a.getAnimatedValue();wheel.invalidate();});
        anim.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){wheelAnimating=false;done.run();}});anim.start();
    }
    private WheelView wheelPreview(LinearLayout c,WheelModel.Options o){
        WheelView wheel=new WheelView();wheel.setSegments(o);c.addView(wheel,new LinearLayout.LayoutParams(-1,dp(270)));return wheel;
    }
    private void spinAvailability(Button b,WheelStore.Choice w){
        boolean ready=w!=null&&w.options().ready();b.setEnabled(ready);b.setText(ready?"Spin":w!=null&&w.linked?(w.add?"Nothing to add":"Nothing to remove"):"No eligible options");
        b.setBackground(ripple(ready?accent:SECONDARY,12));b.setTextColor(ready?BG:MUTED);
    }
    private String wheelStatus(WheelStore.Choice w){WheelModel.Options o=w.options();if(w.linked){String status=o.names.size()+(w.add?" available item types":" owned item types");return o.inactive()>0?status+" • "+o.inactive()+" used up":status;}return o.names.size()+" available • "+o.inactive()+" grey";}
    private void savedSpinPage(){
        final String wheelId=savedWheelId;
        WheelStore.Choice w=WheelStore.choice(WheelStore.read(this),wheelId);if(w==null){heading(content,"Wheel unavailable","");secondary(content,"Back to saved wheels",()->show("Saved wheels"));return;}
        heading(content,w.name,w.linked?collectionMode(w.record):"Grey options are excluded from spins.");LinearLayout c=card(content);WheelView wheel=wheelPreview(c,w.options());
        TextView status=text(wheelStatus(w),14,MUTED,true);status.setGravity(Gravity.CENTER);c.addView(status);
        TextView inventory=text(w.linked?WheelModel.stockSummary(WheelStore.items(w.record)):"",14,accent,true);inventory.setGravity(Gravity.CENTER);if(w.linked)c.addView(inventory);
        TextView outcome=text(w.options().ready()?"Ready":"No eligible items",24,TEXT,true);outcome.setGravity(Gravity.CENTER);c.addView(outcome);
        Button spin=button("Spin",true,()->{});space(c,10);c.addView(spin);spinAvailability(spin,w);
        CheckBox remove=w.linked?null:check(c,"Remove winner after spin",w.removeWinner());
        Button reset=w.linked?null:button("Reset removed options",false,()->{});
        if(remove!=null){
            remove.setOnCheckedChangeListener((b,checked)->{JSONArray a=WheelStore.read(this);WheelStore.Choice current=WheelStore.choice(a,wheelId);if(current==null)return;TimerStore.put(current.record,"removeWinner",checked);WheelStore.save(this,a);});
            c.addView(reset);reset.setEnabled(!w.removed().isEmpty());reset.setOnClickListener(v->{JSONArray a=WheelStore.read(this);WheelStore.Choice current=WheelStore.choice(a,wheelId);if(current==null)return;TimerStore.put(current.record,"removed","");WheelStore.save(this,a);show("Saved spin");});
            c.addView(text("Removal mode and reset apply to this saved wheel in timers too.",13,MUTED,false));
        }
        LinearLayout greyList=col();c.addView(greyList);
        java.util.function.Consumer<WheelStore.Choice> greyRows=current->{greyList.removeAllViews();WheelModel.Options o=current.options();List<WheelModel.Item> items=current.linked?WheelStore.items(current.record):Collections.emptyList();int count=0;
            for(int i=0;i<o.displayNames.size();i++)if(!o.selectable.get(i)){if(current.linked&&count++>=4)continue;String detail=current.linked?WheelModel.stockText(items.get(o.displayIndices.get(i))):"unavailable";greyList.addView(text(o.displayNames.get(i)+" • "+detail,13,MUTED,false));}
            if(current.linked&&count>4)greyList.addView(text("+"+(count-4)+" more grey items • View stock",13,MUTED,false));};
        greyRows.accept(w);
        Button opposite=w.linked?button(w.add?"Open Remove wheel":"Open Add wheel",false,()->{savedWheelId=new WheelStore.Choice(w.record,!w.add).id;show("Saved spin");}):null;
        if(opposite!=null){space(c,8);c.addView(opposite);secondary(c,"View collection stock",()->showCollectionStock(w.record.optString("id")));}
        JSONObject waitState=WheelWait.single(this,wheelId);wheelWaitPanel(c,waitState,()->show("Saved spin"));
        if(WheelWait.has(waitState)){spin.setEnabled(false);outcome.setText(waitState.optString("wheelWaitResult"));if(remove!=null){remove.setEnabled(false);reset.setEnabled(false);}}
        spin.setOnClickListener(v->{try{JSONObject wait=WheelWait.single(this,wheelId);if(WheelWait.has(wait))throw new IllegalArgumentException("Wait for the wheel timer to finish");JSONArray a=WheelStore.read(this);WheelStore.Choice fresh=WheelStore.choice(a,wheelId);if(fresh==null)throw new IllegalArgumentException("Wheel was deleted");WheelStore.Spin draw=WheelStore.spin(fresh,Chance.RNG);WheelWait.arm(wait,draw,System.currentTimeMillis()+WheelWait.REVEAL_DELAY_MS);TimerStore.put(wait,"wheelName",fresh.name);WheelWait.saveSingle(this,wheelId,wait,a);TimerStore.history(this,fresh.name,draw.result);spin.setEnabled(false);if(remove!=null){remove.setEnabled(false);reset.setEnabled(false);}if(opposite!=null)opposite.setEnabled(false);
            animateSpin(wheel,draw,()->{if(WheelWait.has(wait)){show("Saved spin");return;}outcome.setText(draw.result);WheelStore.Choice current=WheelStore.choice(WheelStore.read(this),wheelId);spinAvailability(spin,current);if(current==null)return;WheelModel.Options updated=current.options();wheel.setSegments(updated);if(current.linked)wheel.rotation=0;wheel.invalidate();status.setText(wheelStatus(current));greyRows.accept(current);if(current.linked){inventory.setText(WheelModel.stockSummary(WheelStore.items(current.record)));opposite.setEnabled(true);}if(remove!=null){remove.setEnabled(true);reset.setEnabled(!current.removed().isEmpty());}});
        }catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());}});
        secondary(c,"Back to saved wheels",()->show("Saved wheels"));
    }
    private void alarmWheelPage(){
        final String id=alarmTimerId,event=alarmEvent;JSONObject timer=TimerStore.find(TimerStore.timers(this),id);
        if(timer==null||!"wheel".equals(timer.optString("state"))||!event.equals(timer.optString("event"))){heading(content,"Round finished","Check your timer or history for the saved result.");action(content,"Back to timers",()->show("Timers"));return;}
        JSONObject sequence=timer.optJSONObject("sequenceRun");
        WheelStore.Choice w=WheelStore.choice(WheelStore.read(this),timer.optString("pendingWheel"));heading(content,w==null?timer.optString("wheelName"):w.name,timer.optInt("spinsLeft")+" spins remaining • "+(sequence==null?timer.optString("name"):sequence.optString("name")+" • "+WheelSequence.position(sequence)));
        LinearLayout c=card(content);WheelView wheel=wheelPreview(c,w==null?new WheelModel.Options():w.options());
        TextView inventory=text(w!=null&&w.linked?WheelModel.stockSummary(WheelStore.items(w.record))+"\n"+collectionMode(w.record):"",14,accent,true);inventory.setGravity(Gravity.CENTER);if(w!=null&&w.linked)c.addView(inventory);
        JSONObject waitState=WheelWait.state(timer);
        TextView outcome=text(WheelWait.has(waitState)?waitState.optString("wheelWaitResult"):sequence==null?WheelRoundSummary.progress(timer):WheelSequence.summary(sequence),20,TEXT,true);outcome.setGravity(Gravity.CENTER);c.addView(outcome);
        Button spin=button("Spin",true,()->{});c.addView(spin);spinAvailability(spin,w);if(sequence!=null)spin.setEnabled(WheelSequence.canSpin(sequence,WheelStore.read(this),WheelSequence.quota(timer)));Button next=button("Continue",true,()->show("Alarm wheel"));next.setVisibility(View.GONE);c.addView(next);
        Button finish=button(sequence==null?"Finish round":"Finish sequence",false,()->{TimerStore.command(this,id,event,"finishWheel");JSONObject after=TimerStore.find(TimerStore.timers(this),id);if(after!=null&&TimerStore.needsAttention(after))openAlarm(after);else show("Timers");});space(c,8);c.addView(finish);
        Button skipSequence=sequence==null?null:button("Skip this wheel",false,()->{
            TimerStore.command(this,id,event,"skipSequenceWheel");JSONObject after=TimerStore.find(TimerStore.timers(this),id);
            if(after!=null&&"wheel".equals(after.optString("state")))show("Alarm wheel");else if(after!=null&&TimerStore.needsAttention(after))openAlarm(after);else show("Timers");
        });
        if(skipSequence!=null){space(c,8);c.addView(skipSequence);}
        if(WheelWait.has(waitState)){
            spin.setEnabled(false);finish.setEnabled(false);if(skipSequence!=null)skipSequence.setEnabled(false);
            wheelWaitPanel(c,waitState,()->{JSONObject now=TimerStore.find(TimerStore.timers(this),id);if(now!=null&&"wheel".equals(now.optString("state")))show("Alarm wheel");else if(now!=null&&TimerStore.needsAttention(now))openAlarm(now);else show("Timers");});
        }
        else if(!spin.isEnabled())c.addView(text(sequence==null?"No eligible options remain. Finish this round to continue.":"This wheel is no longer eligible. Skip it to continue.",14,MUTED,false));
        spin.setOnClickListener(v->{try{WheelStore.Spin draw=TimerStore.spinWheel(this,id,event);spin.setEnabled(false);finish.setEnabled(false);if(skipSequence!=null)skipSequence.setEnabled(false);wheelAnimating=true;animateSpin(wheel,draw,()->{
            wheelAnimating=false;JSONObject afterSpin=TimerStore.find(TimerStore.timers(this),id);if(afterSpin!=null&&WheelWait.has(WheelWait.state(afterSpin))){show("Alarm wheel");return;}outcome.setText(draw.displayResult());WheelStore.Choice updated=WheelStore.choice(WheelStore.read(this),timer.optString("pendingWheel"));if(updated!=null){wheel.setSegments(updated.options());if(updated.linked){wheel.rotation=0;inventory.setText(WheelModel.stockSummary(WheelStore.items(updated.record))+"\n"+collectionMode(updated.record));}wheel.invalidate();}
            JSONObject now=TimerStore.find(TimerStore.timers(this),id);boolean more=now!=null&&"wheel".equals(now.optString("state"))&&event.equals(now.optString("event"));
            boolean task=now!=null&&"task".equals(now.optString("state"));
            JSONObject nextRun=more?now.optJSONObject("sequenceRun"):null;
            boolean changedWheel=sequence!=null&&nextRun!=null&&(sequence.optInt("stageIndex")!=nextRun.optInt("stageIndex")||sequence.optInt("queueIndex")!=nextRun.optInt("queueIndex"));
            if(sequence!=null&&!more&&now!=null)outcome.setText(now.optString("result",draw.label));
            next.setText(more?(changedWheel?"Next wheel: "+now.optString("wheelName"):draw.respin?"Respin this wheel":"Next spin ("+now.optInt("spinsLeft")+" left)"):task?"Open task":"Back to timers");next.setOnClickListener(b->{if(more)show("Alarm wheel");else if(task)openTask(id,now.optString("event"));else show("Timers");});next.setVisibility(View.VISIBLE);spin.setVisibility(View.GONE);finish.setVisibility(View.GONE);if(skipSequence!=null)skipSequence.setVisibility(View.GONE);
        });}catch(IllegalArgumentException|IllegalStateException e){error(e.getMessage());show("Alarm wheel");}});
        action(c,"Silence alarm",()->TimerStore.command(this,id,event,"silence"));
    }
    private JSONArray pickerJson(List<Picker.Item> items){
        JSONArray a=new JSONArray();for(Picker.Item i:items){JSONObject o=new JSONObject();TimerStore.put(o,"label",i.label);TimerStore.put(o,"weight",i.weight);TimerStore.put(o,"stock",i.stock);TimerStore.put(o,"initial",i.initial);a.put(o);}return a;
    }
    private ArrayList<Picker.Item> pickerItems(JSONArray a){
        ArrayList<Picker.Item> out=new ArrayList<>();
        if(a!=null)for(int i=0;i<Math.min(a.length(),Picker.MAX_ITEMS);i++){
            JSONObject o=a.optJSONObject(i);if(o==null)continue;
            try{long stock=o.optLong("stock",1L);out.add(new Picker.Item(o.optString("label"),o.optDouble("weight",1),stock,o.optLong("initial",stock)));}catch(IllegalArgumentException ignored){}
        }
        return out;
    }
    private ArrayList<Picker.Item> legacyPickerItems(String raw){
        ArrayList<Picker.Item> out=new ArrayList<>();for(String line:raw.split("\r?\n"))if(!line.trim().isEmpty()&&out.size()<Picker.MAX_ITEMS)out.add(new Picker.Item(line.trim()));return out;
    }
    private JSONObject pickerState(List<Picker.Item> items,int mode){
        JSONObject o=new JSONObject();TimerStore.put(o,"mode",mode);TimerStore.put(o,"items",pickerJson(items));return o;
    }
    private JSONObject loadPickerState(){
        String raw=saved("picker.state","");
        try{if(!raw.isEmpty())return new JSONObject(raw);}catch(JSONException ignored){}
        return pickerState(legacyPickerItems(saved("list.entries","")),Picker.EQUAL);
    }
    private JSONObject pickerLists(){
        String raw=prefs().getString("picker.lists","");
        try{if(!raw.isEmpty())return new JSONObject(raw);}catch(JSONException ignored){}
        JSONObject old=readLists(),out=new JSONObject();old.keys().forEachRemaining(key->TimerStore.put(out,key,pickerState(legacyPickerItems(old.optString(key)),Picker.EQUAL)));
        return out;
    }
    private void savePickerLists(JSONObject lists){
        if(!prefs().edit().putString("picker.lists",lists.toString()).commit())throw new IllegalStateException("Could not save lists");
    }
    private interface PickerAccepted {void accept(Picker.Item item);}
    private void pickerItemDialog(String title,Picker.Item original,int mode,BooleanSupplier canAddMore,PickerAccepted accepted){
        boolean adding=original==null;
        LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(12));
        EditText entry=str(body,"Item",adding?"":original.label);entry.setHint("Enter an item");entry.setSelection(entry.length());
        EditText value=mode==Picker.WEIGHTED?field(body,"Relative weight",adding?"1":Picker.weightText(original.weight),InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,false)
            :mode==Picker.STOCK?num(body,"Stock quantity",adding?"1":Long.toString(original.stock)):null;
        if(value!=null)value.setSelectAllOnFocus(true);
        if(mode==Picker.WEIGHTED)body.addView(text("Higher weight = more likely. Zero disables an item.",13,MUTED,false));
        if(mode==Picker.STOCK)body.addView(text("Changing stock sets a new restock amount.",13,MUTED,false));
        TextView status=text(adding?(value==null?"Press Enter to add another item.":"Enter a label and value, then press Add."):"",13,MUTED,false);if(adding)body.addView(status);
        ScrollView sc=new ScrollView(this);sc.addView(body);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(title).setView(sc).setNegativeButton(adding?"Done":"Cancel",null).setPositiveButton(adding?"Add":"Save",null).create();
        int[] added={0};
        Runnable submit=()->{try{
            String label=val(entry);double w=adding?1:original.weight;long stock=adding?1:original.stock,initial=adding?1:original.initial;
            if(mode==Picker.WEIGHTED)w=Picker.weight(val(value));else if(mode==Picker.STOCK){long newStock=Picker.stock(val(value));if(adding||newStock!=stock)initial=newStock;stock=newStock;}
            Picker.Item item=new Picker.Item(label,w,stock,initial);accepted.accept(item);
            if(!adding){dlg.dismiss();return;}if(!canAddMore.getAsBoolean()){dlg.dismiss();error("List is full");return;}
            added[0]++;entry.setText("");entry.setError(null);if(value!=null){value.setText("1");value.setError(null);}
            status.setText(added[0]+" added • Enter another, or tap Done");entry.requestFocus();sc.smoothScrollTo(0,0);
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(entry,InputMethodManager.SHOW_IMPLICIT);
        }catch(IllegalArgumentException|IllegalStateException e){entry.setError(e.getMessage());}};
        entry.setImeOptions((value==null?EditorInfo.IME_ACTION_DONE:EditorInfo.IME_ACTION_NEXT)|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        if(value==null)entry.setImeActionLabel(adding?"Add":"Save",EditorInfo.IME_ACTION_DONE);
        TextView.OnEditorActionListener listener=(view,id,event)->{
            if(event!=null){if(event.getKeyCode()!=KeyEvent.KEYCODE_ENTER&&event.getKeyCode()!=KeyEvent.KEYCODE_NUMPAD_ENTER)return false;if(event.getAction()!=KeyEvent.ACTION_DOWN||event.getRepeatCount()!=0)return true;}
            else if(id!=EditorInfo.IME_ACTION_DONE&&id!=EditorInfo.IME_ACTION_GO&&id!=EditorInfo.IME_ACTION_NEXT&&id!=EditorInfo.IME_NULL)return false;
            if(view==entry&&value!=null){value.requestFocus();value.selectAll();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(value,InputMethodManager.SHOW_IMPLICIT);}
            else submit.run();return true;
        };
        entry.setOnEditorActionListener(listener);
        if(value!=null){value.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);value.setImeActionLabel(adding?"Add":"Save",EditorInfo.IME_ACTION_DONE);value.setOnEditorActionListener(listener);}
        dlg.show();styleEditorDialog(dlg);dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dlg.getButton(-1).setOnClickListener(v->submit.run());entry.requestFocus();
        entry.post(()->{if(dlg.isShowing())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(entry,InputMethodManager.SHOW_IMPLICIT);});
    }
    private final class PickerEditor {
        final ArrayList<Picker.Item> items=new ArrayList<>();final LinearLayout rows;int mode;Runnable changed=()->{};
        PickerEditor(LinearLayout parent,List<Picker.Item> initial,int mode){this.mode=mode;items.addAll(initial);rows=col();parent.addView(rows);render();}
        void replace(List<Picker.Item> next){items.clear();items.addAll(next);render();changed.run();}
        void switchMode(int next){mode=next;render();changed.run();}
        String display(Picker.Item item){
            if(mode==Picker.STOCK)return item.label+"  •  "+item.stock+" left • "+Picker.percentage(Picker.probability(item,items,mode));
            if(mode==Picker.WEIGHTED)return item.label+"  •  Weight "+Picker.weightText(item.weight)+" • "+Picker.percentage(Picker.probability(item,items,mode));
            return item.label;
        }
        void edit(int index){
            Picker.Item old=index<0?null:items.get(index);
            pickerItemDialog(index<0?"Add item":"Edit item",old,mode,index<0?()->items.size()<Picker.MAX_ITEMS:null,item->{
                if(index<0){if(items.size()>=Picker.MAX_ITEMS)throw new IllegalArgumentException("List is full");items.add(item);}else items.set(index,item);
                render();changed.run();
            });
        }
        void remove(int index){items.remove(index);render();changed.run();}
        void manage(){
            String[] labels=items.stream().map(this::display).toArray(String[]::new);
            new AlertDialog.Builder(MainActivity.this).setTitle("Manage items").setItems(labels,(d,i)->new AlertDialog.Builder(MainActivity.this).setTitle(items.get(i).label).setItems(new String[]{"Edit","Remove"},(dd,w)->{if(w==0)edit(i);else remove(i);}).show()).setNegativeButton("Close",null).show();
        }
        void bulk(){
            ArrayList<String> lines=new ArrayList<>();
            for(Picker.Item i:items)lines.add(i.label+(mode==Picker.WEIGHTED?" | "+Picker.weightText(i.weight):mode==Picker.STOCK?" | "+i.stock:""));
            LinearLayout body=col();body.setPadding(dp(20),dp(8),dp(20),dp(12));
            EditText input=multiline(body,mode==Picker.WEIGHTED?"One per line: item | weight":mode==Picker.STOCK?"One per line: item | quantity":"One item per line",String.join("\n",lines));
            AlertDialog dlg=new AlertDialog.Builder(MainActivity.this).setTitle("Edit list").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();dlg.show();styleEditorDialog(dlg);
            dlg.getButton(-1).setOnClickListener(v->{try{
                ArrayList<Picker.Item> next=new ArrayList<>(),unmatched=new ArrayList<>(items);
                for(String raw:val(input).split("\r?\n")){
                    String label=raw.trim(),value=null;if(label.isEmpty())continue;
                    if(next.size()>=Picker.MAX_ITEMS)throw new IllegalArgumentException("Too many items");
                    if(mode!=Picker.EQUAL){int split=label.lastIndexOf('|');if(split>=0){value=label.substring(split+1).trim();label=label.substring(0,split).trim();}}
                    Picker.Item old=null;for(int i=0;i<unmatched.size();i++)if(unmatched.get(i).label.equals(label)){old=unmatched.remove(i);break;}
                    if(old==null)old=new Picker.Item(label);
                    double w=old.weight;long stock=old.stock,initial=old.initial;
                    if(value!=null&&mode==Picker.WEIGHTED)w=Picker.weight(value);
                    if(value!=null&&mode==Picker.STOCK){long q=Picker.stock(value);if(q!=stock)initial=q;stock=q;}
                    next.add(new Picker.Item(label,w,stock,initial));
                }
                replace(next);dlg.dismiss();
            }catch(IllegalArgumentException|IllegalStateException e){input.setError(e.getMessage());}});
        }
        void render(){
            rows.removeAllViews();if(items.isEmpty())rows.addView(text("No items added",14,MUTED,false));
            for(int i=0;i<Math.min(items.size(),4);i++){
                final int idx=i;Picker.Item item=items.get(i);
                LinearLayout r=row();r.setPadding(dp(10),dp(5),dp(5),dp(5));r.setBackground(bg(FIELD,12));LinearLayout labels=col();
                TextView label=text(item.label,15,TEXT,false);label.setMaxLines(2);labels.addView(label);
                if(mode!=Picker.EQUAL){
                    String detail=mode==Picker.WEIGHTED?"Weight "+Picker.weightText(item.weight):item.stock+" / "+item.initial+" in stock";
                    labels.addView(text(detail+" • "+Picker.percentage(Picker.probability(item,items,mode)),12,MUTED,false));
                }
                weight(r,labels);Button edit=button("Edit",false,()->edit(idx));r.addView(edit,new LinearLayout.LayoutParams(dp(65),dp(48)));spaceHorizontal(r);
                Button del=button("×",false,()->remove(idx));del.setContentDescription("Remove "+item.label);r.addView(del,new LinearLayout.LayoutParams(dp(48),dp(48)));rows.addView(r);space(rows,6);
            }
            if(items.size()>4)rows.addView(button("Manage all ("+items.size()+")",false,this::manage));
            if(mode==Picker.STOCK)rows.addView(text("Total remaining: "+Picker.stockTotal(items),15,accent,true));
            LinearLayout actions=row();rows.addView(actions);Button add=button("+ Add item",false,()->edit(-1));add.setEnabled(items.size()<Picker.MAX_ITEMS);weight(actions,add);spaceHorizontal(actions);weight(actions,button("Edit list",false,this::bulk));
        }
    }
    private void pickerTool(){
        heading(content,"Item picker","");
        JSONObject state=loadPickerState();int startMode=Math.max(0,Math.min(Picker.STOCK,state.optInt("mode",Picker.EQUAL)));
        LinearLayout c=card(content);Spinner mode=choice(c,"Selection mode",new String[]{"Equal chance","Weighted chance","Stock quantities"},startMode);
        TextView help=text("",13,MUTED,false);c.addView(help);space(c,8);
        PickerEditor editor=new PickerEditor(c,pickerItems(state.optJSONArray("items")),startMode);
        Runnable persist=()->{if(!prefs().edit().putString("tool.picker.state",pickerState(editor.items,editor.mode).toString()).commit())throw new IllegalStateException("Could not save picker");};
        editor.changed=persist;
        Button reset=button("Restock all items",false,()->new AlertDialog.Builder(this).setTitle("Restock all items?").setMessage("Restore each item to its last set stock quantity.").setNegativeButton("Cancel",null).setPositiveButton("Restock",(d,w)->{ArrayList<Picker.Item> next=new ArrayList<>();for(Picker.Item i:editor.items)next.add(i.reset());editor.replace(next);}).show());
        space(c,8);c.addView(reset);
        EditText preset=str(c,"Save snapshot as (optional)","");
        secondary(c,"Save named list",()->{if(editor.items.isEmpty())throw new IllegalArgumentException("Add an item first");if(val(preset).isEmpty())throw new IllegalArgumentException("Enter a list name");JSONObject lists=pickerLists();TimerStore.put(lists,val(preset),pickerState(editor.items,editor.mode));savePickerLists(lists);error("List saved");});
        secondary(c,"Load saved list",()->chooseReusableList(source->{source.validateSize(Picker.MAX_ITEMS);editor.mode=source.mode;editor.replace(source.items);mode.setSelection(source.mode);preset.setText("");}));
        secondary(c,"Manage saved picker lists",()->{JSONObject lists=pickerLists();ArrayList<String> keys=new ArrayList<>();lists.keys().forEachRemaining(keys::add);Collections.sort(keys);if(keys.isEmpty()){error("No saved lists yet");return;}
            new AlertDialog.Builder(this).setTitle("Saved lists").setItems(keys.toArray(new String[0]),(d,w)->new AlertDialog.Builder(this).setTitle(keys.get(w)).setItems(new String[]{"Load","Delete"},(dd,ww)->{
                if(ww==0){JSONObject savedList=lists.optJSONObject(keys.get(w));if(savedList==null)return;int m=Math.max(0,Math.min(Picker.STOCK,savedList.optInt("mode")));editor.mode=m;editor.replace(pickerItems(savedList.optJSONArray("items")));mode.setSelection(m);preset.setText(keys.get(w));}
                else{lists.remove(keys.get(w));savePickerLists(lists);}
            }).show()).show();
        });
        space(c,10);EditText amount=num(c,"Number to pick",saved("picker.amount","1"));CheckBox unique=check(c,"Without replacement (within this pick)",Boolean.parseBoolean(saved("picker.unique","true")));
        Runnable visibility=()->{int m=editor.mode;help.setText(m==Picker.STOCK?"Each pick removes one unit and saves the remaining stock.":m==Picker.WEIGHTED?"Edit weights to change each item's next-pick chance. Weights and stock are separate.":"Each item has the same chance.");reset.setVisibility(m==Picker.STOCK?View.VISIBLE:View.GONE);unique.setVisibility(m==Picker.STOCK?View.GONE:View.VISIBLE);};
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int position,long id){if(editor.mode!=position)editor.switchMode(position);visibility.run();}public void onNothingSelected(AdapterView<?> p){}});
        unique.setOnCheckedChangeListener((v,checked)->remember("picker.unique",Boolean.toString(checked)));
        visibility.run();persist.run();if(prefs().getString("picker.lists","").isEmpty())savePickerLists(pickerLists());
        TextView outcome=resultBox(c);
        action(c,"Pick items",()->{
            int n=count(amount,Picker.MAX_ITEMS);Picker.Result draw=Picker.draw(editor.items,n,editor.mode,unique.isChecked());
            if(editor.mode==Picker.STOCK)editor.replace(draw.items);
            remember("picker.amount",val(amount));String output=String.join("\n",draw.labels);
            if(editor.mode==Picker.STOCK)output+="\n\nStock remaining: "+Picker.stockTotal(editor.items);
            result(outcome,"Picker",output);
        });
    }
    private void listTool(String tool){
        heading(content,tool.equals("Shuffle")?"List shuffler":"Team generator","");
        LinearLayout c=card(content);EntryEditor entries=new EntryEditor(c,saved("list.entries",""),"item",false,false,500);entries.changed=()->remember("list.entries",entries.raw());EditText presetName=str(c,"Save as (optional)","");
        secondary(c,"Save named list",()->{Chance.lines(entries.raw());if(val(presetName).isEmpty())throw new IllegalArgumentException("Enter a list name");JSONObject lists=readLists();TimerStore.put(lists,val(presetName),entries.raw());prefs().edit().putString("lists",lists.toString()).commit();error("List saved");});
        secondary(c,"Load saved list",()->loadReusableEntries(entries));
        secondary(c,"Manage Teams / Shuffle lists",()->{JSONObject lists=readLists();ArrayList<String> keys=new ArrayList<>();lists.keys().forEachRemaining(keys::add);Collections.sort(keys);if(keys.isEmpty()){error("No saved lists yet");return;}new AlertDialog.Builder(this).setTitle("Saved lists").setItems(keys.toArray(new String[0]),(d,w)->new AlertDialog.Builder(this).setTitle(keys.get(w)).setItems(new String[]{"Load","Delete"},(dd,ww)->{if(ww==0){entries.set(lists.optString(keys.get(w)));entries.changed.run();presetName.setText(keys.get(w));}else{lists.remove(keys.get(w));prefs().edit().putString("lists",lists.toString()).commit();}}).show()).show();});
        space(c,10);EditText amount=tool.equals("Shuffle")?null:num(c,"Number of teams","2");
        TextView result=resultBox(c);action(c,tool.equals("Teams")?"Make teams":"Shuffle",()->{
            List<String> items=Chance.lines(entries.raw());remember("list.entries",entries.raw());Collections.shuffle(items,Chance.RNG);
            ArrayList<String> output=new ArrayList<>();
            if(tool.equals("Shuffle"))output.addAll(items);
            else{int n=count(amount,100);if(n>items.size())throw new IllegalArgumentException("More teams than people");ArrayList<ArrayList<String>> groups=new ArrayList<>();for(int i=0;i<n;i++)groups.add(new ArrayList<>());for(int i=0;i<items.size();i++)groups.get(i%n).add(items.get(i));for(int i=0;i<n;i++)output.add("Team "+(i+1)+": "+String.join(", ",groups.get(i)));}
            result(result,tool,String.join("\n",output));
        });
    }
    private List<ReusableLists.Source> reusableLists(){
        ArrayList<ReusableLists.Source> sources=new ArrayList<>();
        JSONObject plain=readLists();plain.keys().forEachRemaining(name->{try{sources.add(ReusableLists.plain(name,plain.optString(name)));}catch(IllegalArgumentException ignored){}});
        JSONObject picker=pickerLists();picker.keys().forEachRemaining(name->{JSONObject r=picker.optJSONObject(name);if(r!=null)sources.add(new ReusableLists.Source(name,"Picker list",Math.max(0,Math.min(Picker.STOCK,r.optInt("mode"))),pickerItems(r.optJSONArray("items"))));});
        JSONArray wheels=WheelStore.read(this);for(int i=0;i<wheels.length();i++){JSONObject r=wheels.optJSONObject(i);if(r==null)continue;try{sources.add(r.optBoolean("collection")?ReusableLists.collection(r.optString("name"),WheelStore.items(r)):ReusableLists.wheel(r.optString("name"),r.optString("entries")));}catch(IllegalArgumentException ignored){}}
        sources.removeIf(source->source.items.isEmpty());sources.sort(Comparator.comparing(ReusableLists.Source::label,String.CASE_INSENSITIVE_ORDER));return sources;
    }
    private void chooseReusableList(java.util.function.Consumer<ReusableLists.Source> accept){
        List<ReusableLists.Source> all=reusableLists();if(all.isEmpty()){error("No saved lists yet");return;}
        String[] labels=all.stream().map(ReusableLists.Source::label).toArray(String[]::new);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Load a saved list (copy)").setItems(labels,(dialog,index)->{try{accept.accept(all.get(index));}catch(IllegalArgumentException|IllegalStateException ex){error(ex.getMessage());}}).setNegativeButton("Cancel",null).create();d.show();styleEditorDialog(d);
    }
    private void loadReusableEntries(EntryEditor entries){
        chooseReusableList(source->{entries.set(entries.weighted?source.wheel():source.plain(entries.limit));entries.changed.run();});
    }
    private JSONObject readLists(){try{return new JSONObject(prefs().getString("lists","{}"));}catch(JSONException e){return new JSONObject();}}
    private void coinTool(){
        heading(content,"Coin toss","A fair coin, as many times as you like.");LinearLayout c=card(content);EditText qty=num(c,"Tosses",saved("coin.qty","1"));TextView result=resultBox(c);
        action(c,"Flip",()->{int n=count(qty,1000),heads=0;ArrayList<String> values=new ArrayList<>();for(int i=0;i<n;i++){boolean h=Chance.RNG.nextBoolean();if(h)heads++;values.add(h?"Heads":"Tails");}remember("coin.qty",val(qty));result(result,"Coin",String.join(", ",values)+"\nHeads: "+heads+" • Tails: "+(n-heads));});
    }
    private void colourTool(){
        heading(content,"Colour generator","Generate and copy a random hex palette.");LinearLayout c=card(content);EditText qty=num(c,"Colours","5");LinearLayout swatches=col();c.addView(swatches);TextView result=resultBox(c);
        action(c,"Generate palette",()->{int n=count(qty,20);swatches.removeAllViews();ArrayList<String> codes=new ArrayList<>();for(int i=0;i<n;i++){int rgb=Chance.RNG.nextInt(0x1000000),colour=rgb|0xff000000;String hex=String.format(Locale.ROOT,"#%06X",rgb);codes.add(hex);TextView sw=text(hex,18,((Color.red(colour)*299+Color.green(colour)*587+Color.blue(colour)*114)/1000)>140?Color.BLACK:Color.WHITE,true);sw.setGravity(Gravity.CENTER);sw.setBackground(bg(colour,10));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.bottomMargin=dp(6);swatches.addView(sw,lp);sw.setOnClickListener(v->copy(hex));}result(result,"Colours",String.join("  ",codes));});
    }
    private void cardTool(){
        heading(content,"Card draw","Draw without replacement. Your deck is saved until you reshuffle.");LinearLayout c=card(content);EditText qty=num(c,"Cards to draw",saved("cards.qty","1"));CheckBox jokers=check(c,"Include jokers",Boolean.parseBoolean(saved("cards.jokers","false")));TextView remaining=text("",15,MUTED,true);c.addView(remaining);TextView outcome=resultBox(c);
        ArrayList<String> deck=new ArrayList<>();
        Runnable update=()->remaining.setText(deck.size()+" cards remaining");
        Runnable persist=()->{if(!prefs().edit().putString("tool.cards.deck",String.join("\n",deck)).putString("tool.cards.jokers",Boolean.toString(jokers.isChecked())).putString("tool.cards.qty",val(qty)).commit())throw new IllegalStateException("Could not save deck");update.run();};
        Runnable reset=()->{deck.clear();deck.addAll(Deck.shuffled(jokers.isChecked(),Chance.RNG));persist.run();};
        if(prefs().contains("tool.cards.deck")){try{deck.addAll(Deck.restore(saved("cards.deck",""),jokers.isChecked()));update.run();}catch(IllegalArgumentException e){reset.run();}}
        else reset.run();
        jokers.setOnCheckedChangeListener((b,checked)->reset.run());action(c,"Draw",()->{List<String> cards=Deck.draw(deck,count(qty,54));persist.run();result(outcome,"Cards",String.join("  ",cards));});
        secondary(c,"Reshuffle deck",()->new AlertDialog.Builder(this).setTitle("Reshuffle the entire deck?").setMessage("All drawn cards will return to the deck.").setNegativeButton("Cancel",null).setPositiveButton("Reshuffle",(d,w)->reset.run()).show());
    }
    private void historyPage(){
        heading(content,"History","Your latest 200 results, stored only on this phone.");action(content,"Task history & consequences",()->{taskHistoryFilter=0;taskHistoryLimit=50;show("Task history");});space(content,8);JSONArray a=TimerStore.array(prefs().getString("history","[]"));
        if(a.length()==0)content.addView(text("Nothing generated yet.",15,MUTED,false));
        else secondary(content,"Clear history",()->new AlertDialog.Builder(this).setTitle("Clear all result history?").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{prefs().edit().remove("history").commit();show("History");}).show());
        space(content,10);
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;LinearLayout c=card(content);c.addView(text(o.optString("tool"),16,accent,true));c.addView(text(o.optString("result"),17,TEXT,false));c.addView(text(DateFormat.getDateTimeInstance().format(new Date(o.optLong("time"))),12,MUTED,false));c.setOnLongClickListener(v->{copy(o.optString("result"));return true;});}
    }
    private void taskHistoryPage(){
        heading(content,"Task history","Completed and failed tasks, including the consequence actually issued.");
        JSONArray history=TimerStore.taskHistory(this);int completed=0,failed=0;for(int i=0;i<history.length();i++){JSONObject e=history.optJSONObject(i);if(e!=null){if("failed".equals(e.optString("status")))failed++;else completed++;}}
        LinearLayout summary=card(content);summary.addView(text(completed+" completed   •   "+failed+" failed",19,TEXT,true));
        RadioGroup filter=options(summary,new String[]{"All tasks","Completed","Failed & consequences"},taskHistoryFilter);filter.setOnCheckedChangeListener((g,id)->{taskHistoryFilter=selected(filter);taskHistoryLimit=50;show("Task history");});
        int matches=0,shown=0;for(int i=0;i<history.length();i++){JSONObject e=history.optJSONObject(i);if(e==null)continue;boolean failure="failed".equals(e.optString("status"));if(taskHistoryFilter==1&&failure||taskHistoryFilter==2&&!failure)continue;matches++;if(shown>=taskHistoryLimit)continue;shown++;
            LinearLayout c=card(content);c.addView(text(failure?"FAILED":"COMPLETED",16,failure?0xffffa6a9:0xff9af0bb,true));space(c,5);c.addView(text(e.optString("name"),16,MUTED,true));c.addView(text(e.optString("task"),20,TEXT,true));
            if(failure){space(c,9);c.addView(text("Consequence",14,MUTED,true));c.addView(text(e.optString("consequence").isEmpty()?"None configured":e.optString("consequence"),22,TEXT,true));}
            c.addView(text(DateFormat.getDateTimeInstance().format(new Date(e.optLong("time"))),12,MUTED,false));
            c.setOnLongClickListener(v->{copy(e.optString("task")+(failure?"\nConsequence: "+e.optString("consequence"):""));return true;});
        }
        if(matches==0)content.addView(text("No matching tasks yet.",15,MUTED,false));if(matches>shown)secondary(content,"Show more ("+shown+" of "+matches+")",()->{taskHistoryLimit+=50;show("Task history");});
        if(history.length()>0)secondary(content,"Clear task history",()->new AlertDialog.Builder(this).setTitle("Clear all task outcomes?").setMessage("General result history will remain.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{prefs().edit().putString("task.history","[]").commit();show("Task history");}).show());
    }
    private String appVersion(){try{android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);return "Build "+info.versionCode+" • "+info.versionName;}catch(android.content.pm.PackageManager.NameNotFoundException e){return "FW Chance";}}
    private void settingsPage(){
        heading(content,"Settings","Personalise FW Chance.");permissionCard();LinearLayout c=card(content);
        secondary(c,"Home-screen widgets",()->show("Widgets"));
        c.addView(text("Appearance",18,TEXT,true));CheckBox red=check(c,"Mustang Red accent",prefs().getBoolean("red",false));red.setOnCheckedChangeListener((b,v)->{prefs().edit().putBoolean("red",v).apply();show("Settings");});
        CheckBox haptic=check(c,"Haptic feedback",prefs().getBoolean("haptics",true));haptic.setOnCheckedChangeListener((b,v)->prefs().edit().putBoolean("haptics",v).apply());
        LinearLayout sound=card(content);sound.addView(text("Alarm sound",18,TEXT,true));space(sound,8);
        String[] ringLabels={"30 seconds","1 minute","2 minutes","5 minutes","10 minutes"};int[] ringSeconds={30,60,120,300,600};int selectedRing=2;for(int i=0;i<ringSeconds.length;i++)if(ringSeconds[i]==AlarmSoundService.seconds(this))selectedRing=i;
        Spinner timeout=choice(sound,"Automatically silence after",ringLabels,selectedRing);timeout.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int i,long id){prefs().edit().putString("ring.seconds",Integer.toString(ringSeconds[i])).apply();}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        CheckBox fullScreen=check(sound,"Full-screen alarm controls",TimerStore.fullScreenEnabled(this));fullScreen.setOnCheckedChangeListener((b,v)->prefs().edit().putBoolean("alarm.fullscreen",v).apply());
        if(Build.VERSION.SDK_INT>=34&&!TimerStore.fullScreenAllowed(this)){sound.addView(text("Allow full-screen alarm access to show controls when the phone is locked.",14,MUTED,false));secondary(sound,"Allow full-screen alarms",()->{try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){error("Open Android app settings for full-screen alarm access");}});}
        CheckBox vibration=check(sound,"Vibrate while ringing",prefs().getBoolean("ring.vibrate",true));vibration.setOnCheckedChangeListener((b,v)->prefs().edit().putBoolean("ring.vibrate",v).apply());
        sound.addView(text("Uses your phone's alarm sound and alarm volume. Keep-ringing mode overrides this timeout for unresolved tasks.",14,MUTED,false));
        action(sound,"Test ringing alarm",()->{if(!TimerStore.notifications(this)){requestNotifications();return;}if(AlarmSoundService.test(this))error("Test alarm: stops automatically after 15 seconds");else error("Android blocked alarm playback; check system settings");});
        secondary(sound,"Test in 10 seconds (background)",()->{if(!TimerStore.notifications(this)){requestNotifications();return;}TimerStore.scheduleTest(this);error("Test scheduled. You can close the app now.");});
        secondary(sound,"Silence all alarms",()->AlarmSoundService.stopAll(this));secondary(sound,"Alarm volume / sound settings",()->startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        LinearLayout d=card(content);d.addView(text("Alarm reliability",18,TEXT,true));space(d,8);d.addView(text("Exact alarm access: "+(TimerStore.exact(this)?"Allowed":"Not allowed")+"\nNotifications: "+(TimerStore.notifications(this)?"Enabled":"Disabled"),15,TEXT,false));
        d.addView(text("Swiping away the app does not cancel scheduled alarms. After reboot, alarms resume once Android delivers the boot event. Force-stop and some battery restrictions can prevent delivery. Short repeating intervals may be delayed in power-saving modes.",14,MUTED,false));
        secondary(d,"Notification settings",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
        secondary(d,"App battery & system settings",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        LinearLayout e=card(content);e.addView(text("FW Chance",18,TEXT,true));e.addView(text("Offline • No accounts • No ads\n"+appVersion(),14,MUTED,false));
    }
}

