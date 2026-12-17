package nz.co.fordwalls.chance;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.DateFormat;
import java.math.BigDecimal;

public class MainActivity extends Activity {
    private final int BG=0xff101925, CARD=0xff19283a, TEXT=0xfff4f7ff, MUTED=0xff9eafc6;
    private int accent=0xff62b9ff;
    private LinearLayout root,content,nav;
    private String screen="Home";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<String,TextView> statusViews=new HashMap<>();
    private boolean visible=false;
    private String timerSnapshot="";
    private final Runnable ticker=new Runnable(){public void run(){
        if(!visible)return;
        if("Timers".equals(screen)){List<JSONObject> list=TimerStore.timers(MainActivity.this);
            String snapshot=list.toString();if(!snapshot.equals(timerSnapshot)){show("Timers");}
            for(JSONObject t:list){TextView v=statusViews.get(t.optString("id"));if(v!=null)v.setText(timerStatus(t));}
        }
        handler.postDelayed(this,1000);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        TimerStore.createChannels(this);
        if(b!=null)screen=b.getString("screen","Home");
        if(getIntent().getData()!=null)screen="Timers";
        if(!Arrays.asList("Home","Timers","History","Settings").contains(screen))screen="Home";
        show(screen);
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("screen",screen);super.onSaveInstanceState(b);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);show("Timers");}
    @Override protected void onResume(){super.onResume();visible=true;TimerStore.restore(this,false);if("Timers".equals(screen)||"Settings".equals(screen))show(screen);handler.removeCallbacks(ticker);handler.post(ticker);}
    @Override protected void onPause(){visible=false;handler.removeCallbacks(ticker);super.onPause();}
    @Override public void onBackPressed(){if(!"Home".equals(screen))show("Home");else super.onBackPressed();}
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
    private Button button(String s,boolean primary,Runnable click){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?BG:TEXT);
        b.setMinHeight(dp(48));b.setPadding(dp(10),dp(5),dp(10),dp(5));b.setBackground(bg(primary?accent:0xff2a3d52,12));
        b.setOnClickListener(v->{try{click.run();}catch(IllegalArgumentException e){error(e.getMessage());}catch(IllegalStateException e){error(e.getMessage());}});return b;
    }
    private void action(LinearLayout l,String s,Runnable click){space(l,10);l.addView(button(s,true,click));}
    private void secondary(LinearLayout l,String s,Runnable click){space(l,8);l.addView(button(s,false,click));}
    private void error(String message){Toast.makeText(this,message==null?"Check the inputs":message,Toast.LENGTH_LONG).show();}
    private LinearLayout card(LinearLayout p){LinearLayout l=col();l.setPadding(dp(16),dp(16),dp(16),dp(16));l.setBackground(bg(CARD,18));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);p.addView(l,lp);return l;}
    private void heading(LinearLayout p,String title,String subtitle){p.addView(text(title,23,TEXT,true));if(!subtitle.isEmpty()){space(p,4);p.addView(text(subtitle,14,MUTED,false));}space(p,12);}
    private EditText field(LinearLayout p,String label,String value,int type,boolean multi){
        p.addView(text(label,13,MUTED,true));EditText e=new EditText(this);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTextSize(16);
        e.setInputType(type|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));e.setSingleLine(!multi);
        if(multi){e.setMinLines(3);e.setMaxLines(8);e.setGravity(Gravity.TOP);}
        e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setBackground(bg(0xff101c2a,11));e.setText(value);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(5);lp.bottomMargin=dp(12);p.addView(e,lp);return e;
    }
    private EditText str(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_TEXT,false);}
    private EditText num(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED,false);}
    private EditText multiline(LinearLayout p,String label,String value){return field(p,label,value,InputType.TYPE_CLASS_TEXT,true);}
    private CheckBox check(LinearLayout p,String label,boolean value){CheckBox c=new CheckBox(this);c.setText(label);c.setTextColor(TEXT);c.setChecked(value);p.addView(c);return c;}
    private Spinner choice(LinearLayout p,String label,String[] options,int selected){
        p.addView(text(label,13,MUTED,true));Spinner s=new Spinner(this);
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,options);
        s.setAdapter(a);s.setSelection(Math.max(0,Math.min(selected,options.length-1)));s.setBackground(bg(0xff101c2a,10));s.setPadding(dp(9),dp(8),dp(9),dp(8));p.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));space(p,10);return s;
    }
    private String val(EditText e){return e.getText().toString().trim();}
    private long number(EditText e,long min,long max){try{long n=Long.parseLong(val(e));if(n<min||n>max)throw new NumberFormatException();return n;}catch(NumberFormatException ex){throw new IllegalArgumentException("Enter a whole number from "+min+" to "+max);}}
    private int count(EditText e,int max){return (int)number(e,1,max);}
    private String saved(String key,String fallback){return prefs().getString("tool."+key,fallback);}
    private void remember(String key,String value){prefs().edit().putString("tool."+key,value).apply();}
    private void copy(String s){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("FW Chance",s));error("Copied");}
    private void result(TextView t,String tool,String s){t.setText(s);TimerStore.history(this,tool,s);if(prefs().getBoolean("haptics",true))t.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
    private TextView resultBox(LinearLayout l){TextView t=text("Ready",30,TEXT,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(22),dp(12),dp(22));t.setTextIsSelectable(true);l.addView(t,new LinearLayout.LayoutParams(-1,-2));secondary(l,"Copy result",()->copy(t.getText().toString()));return t;}
    private void show(String destination){
        screen=destination;statusViews.clear();accent=prefs().getBoolean("red",false)?0xffff7c85:0xff62b9ff;
        root=col();root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});}
        LinearLayout header=row();header.setPadding(dp(18),dp(10),dp(18),dp(10));
        TextView brand=text("FW",19,accent,true);header.addView(brand);TextView title=text(" CHANCE",19,TEXT,true);header.addView(title);
        View filler=new View(this);header.addView(filler,new LinearLayout.LayoutParams(0,1,1));TextView sub=text(destination,13,MUTED,true);header.addView(sub);root.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=col();content.setPadding(dp(18),dp(10),dp(18),dp(16));scroll.addView(content,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        nav=row();nav.setPadding(dp(8),dp(7),dp(8),dp(7));nav.setBackgroundColor(CARD);
        for(String tab:new String[]{"Home","Timers","History","Settings"}){
            TextView v=text(tab,13,tab.equals(destination)?accent:MUTED,true);v.setGravity(Gravity.CENTER);v.setPadding(0,dp(13),0,dp(13));v.setOnClickListener(w->show(tab));weight(nav,v);
        }root.addView(nav);setContentView(root);
        root.requestApplyInsets();
        switch(destination){
            case "Home":home();break;case "Timers":timersPage();break;case "History":historyPage();break;case "Settings":settingsPage();break;
            case "Number":numberTool();break;case "Dice":diceTool();break;case "Wheel":wheelTool();break;
            case "Picker":listTool("Picker");break;case "Shuffle":listTool("Shuffle");break;case "Teams":listTool("Teams");break;
            case "Coin":coinTool();break;case "Colours":colourTool();break;case "Cards":cardTool();break;
        }
    }
    private void home(){
        heading(content,"Leave it to chance.","Your offline randomness toolbox.");
        LinearLayout hero=card(content);hero.setBackground(bg(0xff203b53,20));
        hero.addView(text("RANDOM TIMERS",12,accent,true));space(hero,8);
        hero.addView(text("A little surprise in your day",24,TEXT,true));space(hero,6);
        int active=0;for(JSONObject t:TimerStore.timers(this))if("running".equals(t.optString("state"))||"waiting".equals(t.optString("state"))||"task".equals(t.optString("state")))active++;
        hero.addView(text(active+" active • Works in the background",14,MUTED,false));action(hero,"Manage timers",()->show("Timers"));
        String[][] items={{"#","Number","Any range, any quantity"},{"⚄","Dice","Roll different-sided dice"},{"◉","Wheel","Spin a weighted wheel"},{"✓","Picker","Pick from a saved list"},{"◒","Coin","Heads or tails"},{"↝","Shuffle","Randomise a list"},{"♟","Teams","Split into groups"},{"◈","Colours","Generate palettes"},{"♠","Cards","Draw from a deck"}};
        for(String[] item:items){
            LinearLayout c=card(content),r=row();TextView mark=text(item[0],18,accent,true);mark.setGravity(Gravity.CENTER);mark.setBackground(bg(0xff233d54,12));r.addView(mark,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout words=col();words.setPadding(dp(13),0,0,0);words.addView(text(item[1],18,TEXT,true));words.addView(text(item[2],13,MUTED,false));weight(r,words);
            r.addView(text("›",25,accent,true));c.addView(r);c.setOnClickListener(v->show(item[1]));c.setContentDescription(item[1]+": "+item[2]);
        }
    }
    private String duration(long ms){long s=Math.max(0,ms/1000),d=s/86400,h=(s/3600)%24,m=(s/60)%60;return (d>0?d+"d ":"")+(h>0?h+"h ":"")+(m>0?m+"m ":"")+(s%60)+"s";}
    private String timerStatus(JSONObject t){
        String state=t.optString("state");if("running".equals(state)){
            return t.optBoolean("hidden")?"Running • Countdown hidden":"Next alert in "+duration(t.optLong("due")-System.currentTimeMillis());
        }
        if("task".equals(state))return "Task in progress • "+duration(t.optLong("due")-System.currentTimeMillis())+" left";
        if("waiting".equals(state))return "Awaiting acknowledgement • "+t.optString("result");
        if("paused".equals(state))return "Paused • "+duration(t.optLong("remaining"));
        return "Stopped";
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
        List<JSONObject> list=TimerStore.timers(this);timerSnapshot=list.toString();if(list.isEmpty()){LinearLayout c=card(content);c.addView(text("No timers yet",18,TEXT,true));c.addView(text("Create a random reminder, activity or routine.",14,MUTED,false));}
        for(JSONObject t:list){
            String id=t.optString("id"),state=t.optString("state");LinearLayout c=card(content);
            c.addView(text(t.optString("name"),20,TEXT,true));space(c,4);TextView status=text(timerStatus(t),15,accent,true);c.addView(status);statusViews.put(id,status);
            c.addView(text(duration(t.optLong("minMs"))+" – "+duration(t.optLong("maxMs"))+(t.optBoolean("repeat",true)?" • Repeats":" • One-shot"),13,MUTED,false));
            if(!t.optString("result").isEmpty()){space(c,5);c.addView(text("Last: "+t.optString("result"),15,TEXT,false));}
            LinearLayout r=row();space(c,9);c.addView(r);
            if("task".equals(state)){
                weight(r,button("Silence",false,()->timerCommand(id,"silence")));weight(r,button("Task completed",true,()->timerCommand(id,"done")));
            }else if("waiting".equals(state)){weight(r,button("Done",true,()->timerCommand(id,"done")));weight(r,button("Skip",false,()->timerCommand(id,"skip")));weight(r,button("Snooze",false,()->timerCommand(id,"snooze")));}
            else if("running".equals(state))weight(r,button("Pause",true,()->timerCommand(id,"pause")));
            else weight(r,button("Start",true,()->{if(!TimerStore.notifications(this)){requestNotifications();return;}timerCommand(id,"resume");}));
            if(!"stopped".equals(state)&&!"task".equals(state))weight(r,button("Stop",false,()->timerCommand(id,"stop")));
            if("task".equals(state))secondary(c,"Mark task failed",()->new AlertDialog.Builder(this).setTitle("Mark this task failed?").setNegativeButton("Cancel",null).setPositiveButton("Fail task",(d,w)->timerCommand(id,"fail")).show());
            LinearLayout rr=row();space(c,8);c.addView(rr);weight(rr,button("Edit",false,()->timerEditor(t)));weight(rr,button("Delete",false,()->new AlertDialog.Builder(this).setTitle("Delete timer?").setMessage(t.optString("name")).setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->timerCommand(id,"delete")).show()));
        }
    }
    private void timerCommand(String id,String command){TimerStore.command(this,id,null,command);show("Timers");}
    private void timerEditor(JSONObject old){
        show("Edit timer");heading(content,old==null?"New random timer":"Edit timer","Choose the interval and what happens at each alert.");
        JSONObject t=old==null?new JSONObject():old;
        LinearLayout c=card(content);EditText name=str(c,"Name",t.optString("name","Random reminder"));
        String[] units={"Seconds","Minutes","Hours","Days"};long[] factors={1000,60000,3600000,86400000};
        long oldMin=t.optLong("minMs",600000),oldMax=t.optLong("maxMs",1200000);
        int minIndex=0,maxIndex=0;for(int i=0;i<factors.length;i++){if(oldMin%factors[i]==0)minIndex=i;if(oldMax%factors[i]==0)maxIndex=i;}
        LinearLayout r=row();c.addView(r);LinearLayout a=col(),b=col();weight(r,a);spaceHorizontal(r);weight(r,b);
        EditText min=num(a,"Minimum interval",String.valueOf(oldMin/factors[minIndex]));Spinner minUnit=choice(a,"Unit",units,minIndex);
        EditText max=num(b,"Maximum interval",String.valueOf(oldMax/factors[maxIndex]));Spinner maxUnit=choice(b,"Unit",units,maxIndex);
        CheckBox repeat=check(c,"Repeat automatically",t.optBoolean("repeat",true)),wait=check(c,"Wait for Done before next interval",t.optBoolean("wait")),hidden=check(c,"Hide countdown",t.optBoolean("hidden",true)),silent=check(c,"Silent notifications",t.optBoolean("silent"));
        LinearLayout q=card(content);heading(q,"Optional random result","");
        CheckBox useNumber=check(q,"Generate a number",t.optBoolean("number",true));EditText label=str(q,"Result label",t.optString("label",""));
        LinearLayout nr=row();q.addView(nr);LinearLayout nl=col(),nh=col();weight(nr,nl);spaceHorizontal(nr);weight(nr,nh);
        EditText low=num(nl,"Minimum",t.optString("low","1")),high=num(nh,"Maximum",t.optString("high","10"));
        EditText routine=multiline(q,"Random routine (optional)",t.optString("routine"));
        q.addView(text("One activity per line. Use Activity | min | max for an activity-specific quantity. A routine overrides the number above.",13,MUTED,false));
        LinearLayout taskCard=card(content);heading(taskCard,"Task time limit","Optional. The next random interval starts after completion or failure.");
        CheckBox timedTask=check(taskCard,"Require task completion before deadline",t.optBoolean("timedTask"));
        long oldTaskMin=t.optLong("taskMinMs",300000),oldTaskMax=t.optLong("taskMaxMs",300000);
        int tMinIndex=0,tMaxIndex=0;for(int i=0;i<factors.length;i++){if(oldTaskMin%factors[i]==0)tMinIndex=i;if(oldTaskMax%factors[i]==0)tMaxIndex=i;}
        LinearLayout tr=row();taskCard.addView(tr);LinearLayout tl=col(),th=col();weight(tr,tl);spaceHorizontal(tr);weight(tr,th);
        EditText taskMin=num(tl,"Minimum time",String.valueOf(oldTaskMin/factors[tMinIndex]));Spinner taskMinUnit=choice(tl,"Unit",units,tMinIndex);
        EditText taskMax=num(th,"Maximum time",String.valueOf(oldTaskMax/factors[tMaxIndex]));Spinner taskMaxUnit=choice(th,"Unit",units,tMaxIndex);
        taskCard.addView(text("Use matching values for a fixed time, or different values for a random deadline.",13,MUTED,false));
        EditText consequences=multiline(taskCard,"Optional consequences (one per line)",t.optString("consequences"));
        action(content,old==null?"Start timer":"Save & restart",()->{
            if(val(name).isEmpty())throw new IllegalArgumentException("Enter a timer name");
            long mn=Math.multiplyExact(number(min,1,2592000),factors[minUnit.getSelectedItemPosition()]),mx=Math.multiplyExact(number(max,1,2592000),factors[maxUnit.getSelectedItemPosition()]);
            if(mn>mx||mx>2592000000L)throw new IllegalArgumentException("Use a valid interval up to 30 days");
            long lo=0,hi=0;if(useNumber.isChecked()&&val(routine).isEmpty()){lo=number(low,-1000000000,1000000000);hi=number(high,-1000000000,1000000000);if(lo>hi)throw new IllegalArgumentException("Minimum exceeds maximum");}
            if(!val(routine).isEmpty())for(String line:Chance.lines(val(routine))){
                String[] bits=line.split("\\|",-1);
                if(bits.length==1)continue;
                if(bits.length!=3||bits[0].trim().isEmpty())throw new IllegalArgumentException("Use Activity | min | max");
                try{long x=Long.parseLong(bits[1].trim()),y=Long.parseLong(bits[2].trim());if(x>y||x<-1000000000||y>1000000000)throw new NumberFormatException();}catch(NumberFormatException e){throw new IllegalArgumentException("Invalid routine number range: "+line);}
            }
            long taskMn=300000,taskMx=300000;
            if(timedTask.isChecked()){
                taskMn=number(taskMin,1,2592000)*factors[taskMinUnit.getSelectedItemPosition()];
                taskMx=number(taskMax,1,2592000)*factors[taskMaxUnit.getSelectedItemPosition()];
                if(taskMn>taskMx||taskMx>2592000000L)throw new IllegalArgumentException("Use a valid completion time up to 30 days");
                if(!val(consequences).isEmpty())Chance.lines(val(consequences));
            }
            if(!TimerStore.notifications(this)){requestNotifications();error("Enable notifications, then press Start again");return;}
            ArrayList<JSONObject> list=TimerStore.timers(this);if(old==null&&list.size()>=100)throw new IllegalArgumentException("Maximum 100 saved timers");
            JSONObject item=new JSONObject();String id=t.optString("id",UUID.randomUUID().toString());
            TimerStore.put(item,"id",id);TimerStore.put(item,"name",val(name));TimerStore.put(item,"minMs",mn);TimerStore.put(item,"maxMs",mx);TimerStore.put(item,"repeat",repeat.isChecked());TimerStore.put(item,"wait",wait.isChecked());TimerStore.put(item,"hidden",hidden.isChecked());TimerStore.put(item,"silent",silent.isChecked());TimerStore.put(item,"number",useNumber.isChecked());TimerStore.put(item,"low",lo);TimerStore.put(item,"high",hi);TimerStore.put(item,"label",val(label));TimerStore.put(item,"routine",val(routine));TimerStore.put(item,"timedTask",timedTask.isChecked());TimerStore.put(item,"taskMinMs",taskMn);TimerStore.put(item,"taskMaxMs",taskMx);TimerStore.put(item,"consequences",val(consequences));TimerStore.setRunning(item,TimerStore.duration(item));
            JSONObject current=TimerStore.find(list,id);if(current!=null){TimerStore.cancel(this,current);TimerStore.clearEvent(this,current);list.set(list.indexOf(current),item);}else list.add(item);
            TimerStore.save(this,list);TimerStore.schedule(this,item);show("Timers");
        });
        secondary(content,"Cancel",()->show("Timers"));
    }
    private void spaceHorizontal(LinearLayout r){r.addView(new View(this),new LinearLayout.LayoutParams(dp(9),1));}
    private void numberTool(){
        heading(content,"Number generator","Whole numbers or fixed decimal precision.");LinearLayout c=card(content);
        EditText lo=str(c,"Minimum",saved("num.lo","1")),hi=str(c,"Maximum",saved("num.hi","100"));
        EditText qty=num(c,"How many?",saved("num.qty","1"));Spinner places=choice(c,"Decimal places",new String[]{"0","1","2","3","4"},Integer.parseInt(saved("num.places","0")));CheckBox unique=check(c,"Only unique results",false);
        TextView result=resultBox(c);action(c,"Generate",()->{
            int p=places.getSelectedItemPosition();long x,y;
            try{x=new BigDecimal(val(lo)).movePointRight(p).longValueExact();y=new BigDecimal(val(hi)).movePointRight(p).longValueExact();}catch(ArithmeticException|NumberFormatException e){throw new IllegalArgumentException("Use valid numbers matching the decimal precision");}
            List<Long> generated=Chance.numbers(x,y,count(qty,1000),unique.isChecked());ArrayList<String> out=new ArrayList<>();for(long n:generated)out.add(Chance.decimal(n,p));
            remember("num.lo",val(lo));remember("num.hi",val(hi));remember("num.qty",val(qty));remember("num.places",""+p);result(result,"Numbers",String.join(", ",out));
        });
    }
    private void diceTool(){
        heading(content,"Dice roller","Roll one or more dice with custom sides.");LinearLayout c=card(content);
        EditText qty=num(c,"Number of dice",saved("dice.qty","2")),sides=num(c,"Sides per die",saved("dice.sides","6"));
        TextView result=resultBox(c);Button roll=button("Roll dice",true,()->{});space(c,10);c.addView(roll);
        roll.setOnClickListener(v->{try{
            int n=count(qty,100),s=(int)number(sides,2,1000000);remember("dice.qty",val(qty));remember("dice.sides",val(sides));
            List<Long> finalRoll=Chance.numbers(1,s,n,false);roll.setEnabled(false);
            Runnable animate=new Runnable(){int frame=0;public void run(){
                if(!"Dice".equals(screen)||!visible){roll.setEnabled(true);return;}
                if(frame++<7){result.setText(diceFaces(Chance.numbers(1,s,n,false),s));handler.postDelayed(this,50+frame*15);}
                else{long total=0;for(long x:finalRoll)total+=x;result(result,"Dice",diceFaces(finalRoll,s)+"\nTotal: "+total);roll.setEnabled(true);}
            }};animate.run();
        }catch(IllegalArgumentException e){error(e.getMessage());}});
    }
    private String diceFaces(List<Long> values,int sides){ArrayList<String> out=new ArrayList<>();String[] faces={"⚀","⚁","⚂","⚃","⚄","⚅"};for(long x:values)out.add(sides==6?faces[(int)x-1]:String.valueOf(x));return String.join("  ",out);}
    private static final int[] WHEEL_COLORS={0xff267fbe,0xff4ba6aa,0xffab667d,0xff9174bc,0xffc18c45,0xff527ab1,0xff8c9f64,0xffb96b45};
    private class WheelView extends View {
        private List<String> names=Arrays.asList("A","B","C");private List<Double> weights=Arrays.asList(1.0,1.0,1.0);float rotation=0;private final Paint p=new Paint(3);
        WheelView(){super(MainActivity.this);setContentDescription("Random selection wheel");}
        void setSegments(List<String> n,List<Double>w){names=n;weights=w;invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float midX=getWidth()/2f,midY=getHeight()/2f+dp(4),radius=Math.min(getWidth(),getHeight())/2f-dp(16);
            if(radius<=0)return;RectF box=new RectF(midX-radius,midY-radius,midX+radius,midY+radius);
            c.save();c.rotate(rotation,midX,midY);double total=0;for(double w:weights)total+=w;float start=-90;
            for(int i=0;i<names.size();i++){float sweep=(float)(weights.get(i)/total*360);p.setColor(WHEEL_COLORS[i%WHEEL_COLORS.length]);c.drawArc(box,start,sweep,true,p);
                if(names.size()<=16&&sweep>=12){c.save();c.rotate(start+sweep/2,midX,midY);p.setColor(Color.WHITE);p.setTextSize(dp(12));p.setTypeface(Typeface.DEFAULT_BOLD);String label=names.get(i);while(label.length()>1&&p.measureText(label)>radius*.70f)label=label.substring(0,label.length()-1);if(!label.equals(names.get(i)))label+="…";c.drawText(label,midX+radius*.24f,midY+dp(4),p);c.restore();}
                start+=sweep;
            }p.setColor(BG);c.drawCircle(midX,midY,dp(13),p);p.setColor(TEXT);c.drawCircle(midX,midY,dp(5),p);c.restore();
            p.setColor(accent);Path pointer=new Path();pointer.moveTo(midX-dp(11),midY-radius-dp(6));pointer.lineTo(midX+dp(11),midY-radius-dp(6));pointer.lineTo(midX,midY-radius+dp(18));pointer.close();c.drawPath(pointer,p);
        }
    }
    private void wheelTool(){
        heading(content,"Spin the wheel","Let the pointer make the decision.");LinearLayout c=card(content);
        EditText entries=multiline(c,"Entries (name or name | weight)",saved("wheel.entries","Option A\nOption B\nOption C"));
        CheckBox remove=check(c,"Remove winner after spin",false);WheelView wheel=new WheelView();c.addView(wheel,new LinearLayout.LayoutParams(-1,dp(270)));
        TextView outcome=resultBox(c);Button spin=button("Spin",true,()->{});space(c,10);c.addView(spin);
        spin.setOnClickListener(v->{try{
            List<String> raw=Chance.lines(val(entries));if(raw.size()>100)throw new IllegalArgumentException("Maximum 100 wheel entries");
            ArrayList<String> names=new ArrayList<>();ArrayList<Double> weights=new ArrayList<>();
            for(String item:raw){String[] p=item.split("\\|",-1);if(p.length>2||p[0].trim().isEmpty())throw new IllegalArgumentException("Use name | weight");names.add(p[0].trim());try{weights.add(p.length==2?Double.parseDouble(p[1].trim()):1.0);}catch(NumberFormatException e){throw new IllegalArgumentException("Invalid weight");}}
            int winner=Chance.weighted(weights);double total=0,before=0;for(int i=0;i<weights.size();i++){if(i<winner)before+=weights.get(i);total+=weights.get(i);}
            float target=(float)(360-(before+weights.get(winner)/2)/total*360);float current=wheel.rotation%360;float delta=(target-current+360)%360;
            wheel.setSegments(names,weights);spin.setEnabled(false);entries.setEnabled(false);
            android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofFloat(wheel.rotation,wheel.rotation+1440+delta);anim.setDuration(2200);anim.setInterpolator(new DecelerateInterpolator());anim.addUpdateListener(a->{wheel.rotation=(float)a.getAnimatedValue();wheel.invalidate();});
            anim.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){result(outcome,"Wheel",names.get(winner));if(remove.isChecked()){raw.remove(winner);entries.setText(String.join("\n",raw));}remember("wheel.entries",entries.getText().toString());spin.setEnabled(true);entries.setEnabled(true);}});anim.start();
        }catch(IllegalArgumentException e){error(e.getMessage());}});
    }
    private void listTool(String tool){
        heading(content,tool.equals("Picker")?"Item picker":tool.equals("Shuffle")?"List shuffler":"Team generator","One item per line. Save lists to reuse them across tools.");
        LinearLayout c=card(content);EditText entries=multiline(c,"Items",saved("list.entries",""));EditText presetName=str(c,"List name","");
        secondary(c,"Save named list",()->{Chance.lines(val(entries));if(val(presetName).isEmpty())throw new IllegalArgumentException("Enter a list name");JSONObject lists=readLists();TimerStore.put(lists,val(presetName),val(entries));prefs().edit().putString("lists",lists.toString()).commit();error("List saved");});
        secondary(c,"Load or delete saved list",()->{JSONObject lists=readLists();ArrayList<String> keys=new ArrayList<>();lists.keys().forEachRemaining(keys::add);Collections.sort(keys);if(keys.isEmpty()){error("No saved lists yet");return;}new AlertDialog.Builder(this).setTitle("Saved lists").setItems(keys.toArray(new String[0]),(d,w)->new AlertDialog.Builder(this).setTitle(keys.get(w)).setItems(new String[]{"Load","Delete"},(dd,ww)->{if(ww==0){entries.setText(lists.optString(keys.get(w)));presetName.setText(keys.get(w));}else{lists.remove(keys.get(w));prefs().edit().putString("lists",lists.toString()).commit();}}).show()).show();});
        space(c,10);EditText amount=tool.equals("Shuffle")?null:num(c,tool.equals("Teams")?"Number of teams":"Number to pick","2");
        CheckBox unique=tool.equals("Picker")?check(c,"Without replacement",true):null;
        TextView result=resultBox(c);action(c,tool.equals("Picker")?"Pick items":tool.equals("Teams")?"Make teams":"Shuffle",()->{
            List<String> items=Chance.lines(val(entries));remember("list.entries",val(entries));Collections.shuffle(items,Chance.RNG);
            ArrayList<String> output=new ArrayList<>();
            if(tool.equals("Shuffle"))output.addAll(items);
            else if(tool.equals("Picker")){int n=count(amount,500);if(unique.isChecked()&&n>items.size())throw new IllegalArgumentException("Not enough items");for(int i=0;i<n;i++)output.add(unique.isChecked()?items.get(i):items.get((int)Chance.integer(0,items.size()-1)));}
            else{int n=count(amount,100);if(n>items.size())throw new IllegalArgumentException("More teams than people");ArrayList<ArrayList<String>> groups=new ArrayList<>();for(int i=0;i<n;i++)groups.add(new ArrayList<>());for(int i=0;i<items.size();i++)groups.get(i%n).add(items.get(i));for(int i=0;i<n;i++)output.add("Team "+(i+1)+": "+String.join(", ",groups.get(i)));}
            result(result,tool,String.join("\n",output));
        });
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
        heading(content,"Card draw","Draw from a shuffled standard deck.");LinearLayout c=card(content);EditText qty=num(c,"Cards to draw","1");CheckBox jokers=check(c,"Include jokers",false);TextView remaining=text("",15,MUTED,true);c.addView(remaining);TextView outcome=resultBox(c);
        ArrayList<String> deck=new ArrayList<>();
        Runnable reset=()->{deck.clear();for(String suit:new String[]{"♠","♥","♦","♣"})for(String rank:new String[]{"A","2","3","4","5","6","7","8","9","10","J","Q","K"})deck.add(rank+suit);if(jokers.isChecked()){deck.add("Red Joker");deck.add("Black Joker");}Collections.shuffle(deck,Chance.RNG);remaining.setText(deck.size()+" cards remaining");};
        reset.run();jokers.setOnCheckedChangeListener((b,checked)->reset.run());action(c,"Draw",()->{int n=count(qty,54);if(n>deck.size())throw new IllegalArgumentException("Not enough cards — reshuffle first");ArrayList<String> out=new ArrayList<>();for(int i=0;i<n;i++)out.add(deck.remove(deck.size()-1));remaining.setText(deck.size()+" cards remaining");result(outcome,"Cards",String.join("  ",out));});secondary(c,"Reshuffle deck",reset);
    }
    private void historyPage(){
        heading(content,"History","Your latest 200 results, stored only on this phone.");JSONArray a=TimerStore.array(prefs().getString("history","[]"));
        if(a.length()==0)content.addView(text("Nothing generated yet.",15,MUTED,false));
        else secondary(content,"Clear history",()->new AlertDialog.Builder(this).setTitle("Clear all result history?").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{prefs().edit().remove("history").commit();show("History");}).show());
        space(content,10);
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;LinearLayout c=card(content);c.addView(text(o.optString("tool"),16,accent,true));c.addView(text(o.optString("result"),17,TEXT,false));c.addView(text(DateFormat.getDateTimeInstance().format(new Date(o.optLong("time"))),12,MUTED,false));c.setOnLongClickListener(v->{copy(o.optString("result"));return true;});}
    }
    private void settingsPage(){
        heading(content,"Settings","Personalise FW Chance.");permissionCard();LinearLayout c=card(content);
        c.addView(text("Appearance",18,TEXT,true));CheckBox red=check(c,"Mustang Red accent",prefs().getBoolean("red",false));red.setOnCheckedChangeListener((b,v)->{prefs().edit().putBoolean("red",v).apply();show("Settings");});
        CheckBox haptic=check(c,"Haptic feedback",prefs().getBoolean("haptics",true));haptic.setOnCheckedChangeListener((b,v)->prefs().edit().putBoolean("haptics",v).apply());
        LinearLayout d=card(content);d.addView(text("Alarm reliability",18,TEXT,true));space(d,8);d.addView(text("Exact alarm access: "+(TimerStore.exact(this)?"Allowed":"Not allowed")+"\nNotifications: "+(TimerStore.notifications(this)?"Enabled":"Disabled"),15,TEXT,false));
        d.addView(text("Swiping away the app does not cancel scheduled alarms. After reboot, alarms resume once Android delivers the boot event. Force-stop and some battery restrictions can prevent delivery. Short repeating intervals may be delayed in power-saving modes.",14,MUTED,false));
        secondary(d,"Notification settings",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
        secondary(d,"App battery & system settings",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        LinearLayout e=card(content);e.addView(text("FW Chance",18,TEXT,true));e.addView(text("Offline • No accounts • No ads\nInitial alpha release",14,MUTED,false));
    }
}
