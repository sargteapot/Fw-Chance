package nz.co.fordwalls.chance;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.*;
import java.time.ZoneId;

final class TimerStore {
    static final String FIRE="nz.co.fordwalls.chance.FIRE", ACTION="nz.co.fordwalls.chance.ACTION";
    static final String LOUD="chance_alerts", QUIET="chance_silent";
    static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("chance",Context.MODE_PRIVATE);}
    static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException e){throw new IllegalStateException(e);}}
    static JSONArray array(String s){try{return new JSONArray(s);}catch(JSONException e){return new JSONArray();}}
    static ArrayList<JSONObject> timers(Context c){
        JSONArray a=array(prefs(c).getString("timers","[]"));ArrayList<JSONObject> out=new ArrayList<>();
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)out.add(o);}return out;
    }
    static void save(Context c,List<JSONObject> list){
        JSONArray a=new JSONArray();for(JSONObject o:list)a.put(o);
        if(!prefs(c).edit().putString("timers",a.toString()).commit())throw new IllegalStateException("Timer could not be saved");
    }
    static JSONObject find(List<JSONObject> list,String id){for(JSONObject o:list)if(o.optString("id").equals(id))return o;return null;}
    static void history(Context c,String tool,String value){
        JSONArray a=array(prefs(c).getString("history","[]")), b=new JSONArray();
        JSONObject o=new JSONObject();put(o,"time",System.currentTimeMillis());put(o,"tool",tool);put(o,"result",value);b.put(o);
        for(int i=0;i<Math.min(199,a.length());i++)b.put(a.optJSONObject(i));
        prefs(c).edit().putString("history",b.toString()).commit();
    }
    static boolean exact(Context c){return Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean notifications(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled();}
    static PendingIntent pending(Context c,JSONObject t){
        Intent i=new Intent(c,AlarmReceiver.class).setAction(FIRE).setData(Uri.parse("chance://alarm/"+t.optString("id")));
        i.putExtra("id",t.optString("id")).putExtra("generation",t.optString("generation"));
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void cancel(Context c,JSONObject t){c.getSystemService(AlarmManager.class).cancel(pending(c,t));}
    static ActiveHours hours(JSONObject t,ZoneId zone){
        return new ActiveHours(t.optBoolean("activeHours"),t.optInt("activeFrom",360),t.optInt("activeTo",1080),t.optInt("activeDays",127),zone);
    }
    static ActiveHours hours(JSONObject t){return hours(t,ZoneId.systemDefault());}
    static long activeRemaining(JSONObject t,long now){return hours(t).remaining(now,t.optLong("due"));}
    static boolean inHours(JSONObject t,long now){return hours(t).isActive(now);}
    static void setDue(JSONObject t,long now,long delay){
        put(t,"due",hours(t).advance(now,Math.max(1000,delay)));
        put(t,"dueZone",ZoneId.systemDefault().getId());
        put(t,"generation",UUID.randomUUID().toString());
    }
    static boolean rebaseZone(JSONObject t,long now){
        if(!t.optBoolean("activeHours")||!("running".equals(t.optString("state"))||"task".equals(t.optString("state"))))return false;
        ZoneId zone=ZoneId.systemDefault();String old=t.optString("dueZone",zone.getId());if(old.equals(zone.getId()))return false;
        long remaining=hours(t,ZoneId.of(old)).remaining(now,t.optLong("due"));
        put(t,"due",hours(t).advance(now,remaining));put(t,"dueZone",zone.getId());put(t,"generation",UUID.randomUUID().toString());return true;
    }
    static void schedule(Context c,JSONObject t){
        if(!"running".equals(t.optString("state"))&&!"task".equals(t.optString("state")))return;
        AlarmManager m=c.getSystemService(AlarmManager.class);PendingIntent p=pending(c,t);
        long due=hours(t).nextActive(Math.max(System.currentTimeMillis()+1000,t.optLong("due")));
        try{if(exact(c)){m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);return;}}catch(SecurityException ignored){}
        m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);
    }
    static long duration(JSONObject t){return Chance.integer(t.optLong("minMs")/1000,t.optLong("maxMs")/1000)*1000;}
    static void setRunning(JSONObject t,long delay){
        put(t,"state","running");setDue(t,System.currentTimeMillis(),delay);
    }
    static void clearEvent(Context c,JSONObject t){
        put(t,"event","");put(t,"pendingWheel","");put(t,"spinsLeft",0); c.getSystemService(NotificationManager.class).cancel(t.optString("id"),1);
    }
    static void restore(Context c,boolean boot){
        ArrayList<JSONObject> list=timers(c);boolean changed=false;long now=System.currentTimeMillis();
        for(JSONObject t:list)if(rebaseZone(t,now))changed=true;
        if(changed)save(c,list);
        for(JSONObject t:list){
            schedule(c,t);
            if(boot && ("waiting".equals(t.optString("state"))||"task".equals(t.optString("state"))||"wheel".equals(t.optString("state")))&&!t.optString("event").isEmpty())notifyAlert(c,t);
        }
    }
    static void createChannels(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel a=new NotificationChannel(LOUD,"Random timer alerts",NotificationManager.IMPORTANCE_HIGH);
        a.enableVibration(true);n.createNotificationChannel(a);
        NotificationChannel b=new NotificationChannel(QUIET,"Silent timer alerts",NotificationManager.IMPORTANCE_DEFAULT);
        b.setSound(null,null);b.enableVibration(false);n.createNotificationChannel(b);
    }
    static String balanceSummary(JSONObject t){
        return "Balance: "+t.optLong("balance")+" ("+t.optLong("totalMin")+" to "+t.optLong("totalMax")+")";
    }
    static String quotaSummary(JSONObject t){
        long max=t.optLong("quotaMax"),used=t.optLong("quotaUsed");
        return "Quota: "+used+" / "+max+" used • "+(max-used)+" left";
    }
    static boolean quotaExhausted(JSONObject t){
        if(!t.optBoolean("quota"))return false;
        try{
            long max=t.optLong("quotaMax"),used=t.optLong("quotaUsed");boolean refill=t.optBoolean("quotaRefill"),partial=t.optBoolean("quotaPartial",true);
            if(t.optBoolean("wheelMode"))return !Quota.canDraw(max,used,t.optInt("spinMin",1),t.optInt("spinMax",1),false,partial);
            if(used>=max&&!refill)return true;
            if(t.optBoolean("number")&&Quota.canDraw(max,used,t.optLong("low"),t.optLong("high"),refill,partial))return false;
            if(Templates.quotaCanDraw(t.optString("routine"),max,used,refill,partial))return false;
            if(t.optBoolean("timedTask")&&Templates.quotaCanDraw(t.optString("consequences"),max,used,refill,partial))return false;
            return true;
        }catch(IllegalArgumentException e){return true;}
    }
    static void stopRunning(JSONObject t){
        put(t,"state","stopped");put(t,"due",0);put(t,"generation",UUID.randomUUID().toString());
    }
    static void repeatOrStop(JSONObject t){
        if(t.optBoolean("repeat",true)&&!quotaExhausted(t))setRunning(t,duration(t));else stopRunning(t);
    }
    static String expandLimited(JSONObject t,String value){
        if(!Templates.hasTracked(value)&&!Templates.hasQuota(value))return Templates.safeExpand(value);
        try{
            Templates.BoundedResult r=Templates.expandBounded(value,t.optBoolean("limit"),t.optLong("totalMin"),t.optLong("totalMax"),t.optLong("balance"),t.optBoolean("quota"),t.optLong("quotaMax"),t.optLong("quotaUsed"),t.optBoolean("quotaRefill"),t.optBoolean("quotaPartial",true),Chance.RNG);
            if(r.balanceDraws>0)put(t,"balance",r.balance);if(r.quotaDraws>0)put(t,"quotaUsed",r.used);
            return r.text+(r.balanceDraws>0?"\n"+balanceSummary(t):"")+(r.quotaDraws>0?"\n"+quotaSummary(t):"")+(r.partial?" • Remainder used":"")+(r.blocked?" • No valid change for a tracked range":"");
        }catch(IllegalArgumentException e){return "Tracked range could not be drawn; totals unchanged";}
    }
    static String generate(JSONObject t){
        String routine=t.optString("routine");
        if(!routine.trim().isEmpty()){
            try {
                List<String> items=Chance.lines(routine);
                String selected=items.get((int)Chance.integer(0,items.size()-1));
                return expandLimited(t,Templates.legacyRoutine(selected));
            }catch(IllegalArgumentException ignored){return Templates.safeExpand(t.optString("name"));}
        }
        if(t.optBoolean("number")&&t.optBoolean("quota")){
            try{
                Quota.Draw d=Quota.next(t.optLong("quotaMax"),t.optLong("quotaUsed"),t.optLong("low"),t.optLong("high"),t.optBoolean("quotaRefill"),t.optBoolean("quotaPartial",true));
                put(t,"quotaUsed",d.used);
                return (d.change+" "+Templates.safeExpand(t.optString("label"))).trim()+"\n"+quotaSummary(t)+(d.partial?" • Remainder used":"")+(d.blocked?" • No valid change":"");
            }catch(IllegalArgumentException e){return "Invalid quota settings; total unchanged";}
        }
        if(t.optBoolean("number")&&t.optBoolean("limit")){
            try{
                Balance.Draw d=Balance.next(t.optLong("totalMin"),t.optLong("totalMax"),t.optLong("balance"),t.optLong("low"),t.optLong("high"));
                put(t,"balance",d.total);
                return (Balance.signed(d.change,0)+" "+Templates.safeExpand(t.optString("label"))).trim()+"\n"+balanceSummary(t)+(d.blocked?" • No valid change in this range":"");
            }catch(IllegalArgumentException e){return "Invalid balance settings; balance unchanged";}
        }
        if(t.optBoolean("number"))return (Chance.integer(t.optLong("low"),t.optLong("high"))+" "+Templates.safeExpand(t.optString("label"))).trim();
        return Templates.safeExpand(t.optString("name"));
    }
    static PendingIntent action(Context c,JSONObject t,String action){
        Intent i=new Intent(c,AlarmReceiver.class).setAction(ACTION)
          .setData(Uri.parse("chance://action/"+t.optString("id")+"/"+t.optString("event")+"/"+action))
          .putExtra("id",t.optString("id")).putExtra("event",t.optString("event")).putExtra("command",action);
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void notifyAlert(Context c,JSONObject t){
        createChannels(c);
        if(!notifications(c)||!inHours(t,System.currentTimeMillis()))return;
        boolean wheel="wheel".equals(t.optString("state"));
        Intent open=new Intent(c,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP)
          .setData(Uri.parse(wheel?"chance://wheel/"+t.optString("id")+"/"+t.optString("event"):"chance://timer/"+t.optString("id")));
        PendingIntent go=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        boolean task="task".equals(t.optString("state"));
        String body=t.optString("result")+(task?" • Complete by "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date(t.optLong("due"))):"");
        if("stopped".equals(t.optString("state"))&&quotaExhausted(t))body+=" • Quota limit reached; timer stopped";
        Notification.Builder b=new Notification.Builder(c,t.optBoolean("silent")||t.optBoolean("muted")?QUIET:LOUD)
          .setSmallIcon(R.drawable.ic_alarm).setContentTitle(t.optString("name"))
          .setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
          .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE)
          .setContentIntent(go).setAutoCancel(!wheel&&!task&&!t.optBoolean("wait"));
        if(wheel){
            b.setOngoing(true).addAction(new Notification.Action.Builder(null,"Open wheel",go).build())
                .addAction(new Notification.Action.Builder(null,"Silence",action(c,t,"silence")).build());
        }else if(task){
            b.setOngoing(true).addAction(new Notification.Action.Builder(null,"Silence",action(c,t,"silence")).build())
                .addAction(new Notification.Action.Builder(null,"Task completed",action(c,t,"done")).build());
        }else if(!t.optBoolean("failureNotice")&&!t.optBoolean("successNotice")){
            b.addAction(new Notification.Action.Builder(null,"Done",action(c,t,"done")).build())
             .addAction(new Notification.Action.Builder(null,"Snooze 5m",action(c,t,"snooze")).build())
             .addAction(new Notification.Action.Builder(null,"Pause",action(c,t,"pause")).build());
        }
        try{c.getSystemService(NotificationManager.class).notify(t.optString("id"),1,b.build());}catch(SecurityException ignored){}
    }
    static void finishTask(Context c,ArrayList<JSONObject> list,JSONObject t,boolean success){
        cancel(c,t);
        String task=t.optString("result");String result=success?"Task completed: "+task:"Task failed: "+task;
        if(!success && !t.optString("consequences").trim().isEmpty()){
            try {
                List<String> choices=Chance.lines(t.optString("consequences"));
                result+="\nConsequence: "+expandLimited(t,choices.get((int)Chance.integer(0,choices.size()-1)));
            }catch(IllegalArgumentException ignored){ /* Invalid legacy data must not prevent timeout. */ }
        }
        put(t,"lastOutcome",result);put(t,"result",result);put(t,"event",UUID.randomUUID().toString());
        put(t,"failureNotice",!success);put(t,"successNotice",success);put(t,"muted",success);
        repeatOrStop(t);
        save(c,list);schedule(c,t);history(c,t.optString("name"),result);
        c.getSystemService(NotificationManager.class).cancel(t.optString("id"),1);
        notifyAlert(c,t);
    }
    static void fire(Context c,String id,String generation){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null||generation==null||!generation.equals(t.optString("generation")))return;
        String state=t.optString("state");
        if(!"running".equals(state)&&!"task".equals(state))return;
        long now=System.currentTimeMillis();
        if(rebaseZone(t,now)){save(c,list);schedule(c,t);return;}
        if(!inHours(t,now)){
            // Android can deliver a delayed alarm after the active window closes.
            // Defer one event only; never replay a backlog or issue off-hours alerts.
            if(t.optLong("due")<=now){put(t,"due",hours(t).nextActive(now));put(t,"generation",UUID.randomUUID().toString());save(c,list);}
            schedule(c,t);return;
        }
        if(t.optLong("due")>now){schedule(c,t);return;}
        if("task".equals(state)){finishTask(c,list,t,false);return;}
        if(!t.optBoolean("snoozed")&&quotaExhausted(t)){stopRunning(t);save(c,list);return;}
        if(t.optBoolean("wheelMode")&&!t.optBoolean("snoozed")){
            WheelStore.Choice w=WheelModel.choose(WheelStore.eligible(WheelStore.read(c),t.optJSONArray("wheels")),Chance.RNG);
            if(w==null){
                put(t,"result","No eligible saved wheel — round skipped");put(t,"event",UUID.randomUUID().toString());put(t,"successNotice",true);put(t,"failureNotice",false);put(t,"muted",true);
                repeatOrStop(t);save(c,list);schedule(c,t);history(c,t.optString("name"),t.optString("result"));notifyAlert(c,t);return;
            }
            int count=WheelModel.roundCount(t.optInt("spinMin",1),t.optInt("spinMax",1),w.availableSpins(),t.optBoolean("quota")?t.optLong("quotaMax")-t.optLong("quotaUsed"):WheelModel.MAX,!t.optBoolean("quota")||t.optBoolean("quotaPartial",true),Chance.RNG);
            if(count==0){stopRunning(t);save(c,list);return;}
            put(t,"pendingWheel",w.id);put(t,"wheelName",w.name);put(t,"spinsLeft",count);put(t,"spinResults","");put(t,"state","wheel");put(t,"due",0);
            put(t,"result","Spin "+w.name+" • "+count+" remaining");put(t,"event",UUID.randomUUID().toString());
            put(t,"failureNotice",false);put(t,"successNotice",false);put(t,"muted",false);
            save(c,list);notifyAlert(c,t);return;
        }
        String value=t.optBoolean("snoozed")?t.optString("result"):generate(t);
        beginResult(t,value,false);
        save(c,list);schedule(c,t);history(c,t.optString("name"),value);notifyAlert(c,t);
    }
    static void beginResult(JSONObject t,String value,boolean muted){
        put(t,"snoozed",false);put(t,"result",value);put(t,"event",UUID.randomUUID().toString());
        put(t,"failureNotice",false);put(t,"successNotice",false);put(t,"muted",muted);
        put(t,"pendingWheel","");put(t,"spinsLeft",0);
        if(t.optBoolean("timedTask")){
            long seconds=Chance.integer(t.optLong("taskMinMs")/1000,t.optLong("taskMaxMs")/1000);
            put(t,"state","task");setDue(t,System.currentTimeMillis(),seconds*1000);
        }else if(t.optBoolean("wait")){put(t,"state","waiting");put(t,"due",0);}
        else repeatOrStop(t);
    }
    /** Each spin spends one unit, and is committed atomically with the remaining count. */
    static WheelStore.Spin spinWheel(Context c,String id,String event){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null||!"wheel".equals(t.optString("state"))||!t.optString("event").equals(event)||t.optInt("spinsLeft")<1)throw new IllegalArgumentException("This round is no longer active");
        JSONArray records=WheelStore.read(c);WheelStore.Choice w=WheelStore.choice(records,t.optString("pendingWheel"));
        if(w==null||!w.options().ready())throw new IllegalArgumentException("No eligible options remain. Finish the round.");
        if(t.optBoolean("quota")&&t.optLong("quotaUsed")>=t.optLong("quotaMax"))throw new IllegalArgumentException("Spin quota reached");
        WheelStore.Spin spin=WheelStore.spin(w,Chance.RNG);
        if(t.optBoolean("quota"))put(t,"quotaUsed",t.optLong("quotaUsed")+1);
        int left=t.optInt("spinsLeft")-1;
        String results=t.optString("spinResults");results+=(results.isEmpty()?"":"\n")+spin.result;put(t,"spinResults",results);
        if(left>0&&w.options().ready()&&(!t.optBoolean("quota")||t.optLong("quotaUsed")<t.optLong("quotaMax"))){
            put(t,"spinsLeft",left);put(t,"muted",true);put(t,"result","Spin "+w.name+" • "+left+" remaining");
        }else beginResult(t,w.name+"\n"+results+(left>0?"\nNo more eligible spins":""),true);
        JSONArray timers=new JSONArray();for(JSONObject timer:list)timers.put(timer);
        if(!prefs(c).edit().putString("timers",timers.toString()).putString(WheelStore.KEY,records.toString()).commit())throw new IllegalStateException("Could not save spin");
        schedule(c,t);history(c,t.optString("name")+" — "+w.name,spin.result);
        c.getSystemService(NotificationManager.class).cancel(id,1);notifyAlert(c,t);return spin;
    }
    static void command(Context c,String id,String event,String command){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null || (event!=null && (!event.equals(t.optString("event"))||event.isEmpty())))return;
        String state=t.optString("state");
        if("task".equals(state) && ("done".equals(command)||"silence".equals(command)||"fail".equals(command))){
            if(System.currentTimeMillis()>=t.optLong("due")||"fail".equals(command)){finishTask(c,list,t,false);return;}
            if("done".equals(command)){finishTask(c,list,t,true);return;}
            put(t,"muted",true);save(c,list);
            c.getSystemService(NotificationManager.class).cancel(id,1);notifyAlert(c,t);return;
        }
        if("wheel".equals(state)){
            if("silence".equals(command)){put(t,"muted",true);save(c,list);c.getSystemService(NotificationManager.class).cancel(id,1);notifyAlert(c,t);return;}
            if("skip".equals(command)||"finishWheel".equals(command)){
                String results=t.optString("spinResults");
                if(!results.isEmpty()){beginResult(t,t.optString("wheelName")+"\n"+results+"\nRound ended early",true);save(c,list);schedule(c,t);c.getSystemService(NotificationManager.class).cancel(id,1);notifyAlert(c,t);return;}
                clearEvent(c,t);repeatOrStop(t);save(c,list);schedule(c,t);return;
            }
            if(!"stop".equals(command)&&!"delete".equals(command))return;
        }
        if("task".equals(state)&&("pause".equals(command)||"snooze".equals(command)||"skip".equals(command)))return;
        switch(command){
            case "done": case "skip":
                if("waiting".equals(state))repeatOrStop(t);
                clearEvent(c,t);break;
            case "snooze":
                cancel(c,t);put(t,"snoozed",true);setRunning(t,300000);clearEvent(c,t);break;
            case "pause":
                cancel(c,t);put(t,"remaining","running".equals(state)?Math.max(1000,activeRemaining(t,System.currentTimeMillis())):duration(t));
                put(t,"state","paused");clearEvent(c,t);break;
            case "resetQuota":
                if(!t.optBoolean("quota")||"task".equals(state)||"waiting".equals(state))return;
                cancel(c,t);clearEvent(c,t);put(t,"quotaUsed",0);put(t,"snoozed",false);
                if(quotaExhausted(t))stopRunning(t);else setRunning(t,duration(t));break;
            case "resume":
                if(!"paused".equals(state)&&!"stopped".equals(state))return;
                if(quotaExhausted(t))return;
                setRunning(t,"paused".equals(state)?t.optLong("remaining",1000):duration(t));break;
            case "stop":
                cancel(c,t);put(t,"state","stopped");put(t,"snoozed",false);clearEvent(c,t);break;
            case "delete":
                cancel(c,t);clearEvent(c,t);list.remove(t);break;
            default:return;
        }
        save(c,list);if(!"delete".equals(command))schedule(c,t);
    }
}
