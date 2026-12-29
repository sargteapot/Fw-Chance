package nz.co.fordwalls.chance;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.*;
import java.time.ZoneId;

final class TimerStore {
    static final String FIRE="nz.co.fordwalls.chance.FIRE", ACTION="nz.co.fordwalls.chance.ACTION", NOTICE="nz.co.fordwalls.chance.RESTORE_NOTICE", TEST="nz.co.fordwalls.chance.TEST_ALARM";
    static final String LOUD="chance_alerts", QUIET="chance_silent", RINGING="chance_ringing";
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
    static JSONArray taskHistory(Context c){
        String stored=prefs(c).getString("task.history",null);if(stored!=null)return array(stored);
        JSONArray old=array(prefs(c).getString("history","[]")),out=new JSONArray();
        for(int i=0;i<old.length();i++){
            JSONObject entry=old.optJSONObject(i);if(entry==null)continue;
            TaskOutcome outcome=TaskOutcome.legacy(entry.optString("result"));if(outcome==null)continue;
            out.put(taskHistoryEntry(entry.optString("tool"),outcome.task,outcome.consequence,outcome.status,entry.optLong("time")));
        }
        prefs(c).edit().putString("task.history",out.toString()).commit();return out;
    }
    static JSONObject taskHistoryEntry(String name,String task,String consequence,String status,long time){
        JSONObject e=new JSONObject();put(e,"name",name);put(e,"task",task);put(e,"consequence",consequence);put(e,"status",status);put(e,"time",time);return e;
    }
    static void saveTaskOutcome(Context c,List<JSONObject> list,JSONObject timer){
        JSONArray a=taskHistory(c),b=new JSONArray(),all=new JSONArray();
        b.put(taskHistoryEntry(timer.optString("name"),timer.optString("lastTask"),timer.optString("lastConsequence"),timer.optString("lastOutcomeStatus"),timer.optLong("lastOutcomeAt")));
        for(int i=0;i<Math.min(999,a.length());i++)b.put(a.optJSONObject(i));
        for(JSONObject t:list)all.put(t);
        JSONArray old=array(prefs(c).getString("history","[]")),recent=new JSONArray();JSONObject entry=new JSONObject();
        put(entry,"time",timer.optLong("lastOutcomeAt"));put(entry,"tool",timer.optString("name"));put(entry,"result",timer.optString("lastOutcome"));recent.put(entry);
        for(int i=0;i<Math.min(199,old.length());i++)recent.put(old.optJSONObject(i));
        if(!prefs(c).edit().putString("timers",all.toString()).putString("task.history",b.toString()).putString("history",recent.toString()).commit())throw new IllegalStateException("Could not save task outcome");
    }
    static boolean exact(Context c){return Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean fullScreenEnabled(Context c){return prefs(c).getBoolean("alarm.fullscreen",true);}
    static boolean fullScreenAllowed(Context c){return Build.VERSION.SDK_INT<34||c.getSystemService(NotificationManager.class).canUseFullScreenIntent();}
    static boolean notifications(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled();}
    static void scheduleTest(Context c){
        if(!exact(c))throw new IllegalArgumentException("Allow exact alarms first so the background test can ring");
        PendingIntent p=PendingIntent.getBroadcast(c,0,new Intent(c,AlarmReceiver.class).setAction(TEST).setData(Uri.parse("chance://test/alarm")),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        try{c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+10000,p);}
        catch(SecurityException e){throw new IllegalArgumentException("Android blocked the exact alarm; check permissions");}
    }
    static PendingIntent pending(Context c,JSONObject t){
        Intent i=new Intent(c,AlarmReceiver.class).setAction(FIRE).setData(Uri.parse("chance://alarm/"+t.optString("id")));
        i.putExtra("id",t.optString("id")).putExtra("generation",t.optString("generation"));
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static PendingIntent pendingNotice(Context c,JSONObject t){
        Intent i=new Intent(c,AlarmReceiver.class).setAction(NOTICE).setData(Uri.parse("chance://notice/"+t.optString("id")))
            .putExtra("id",t.optString("id")).putExtra("event",t.optString("event"));
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void cancelNotice(Context c,JSONObject t){c.getSystemService(AlarmManager.class).cancel(pendingNotice(c,t));}
    static void cancel(Context c,JSONObject t){c.getSystemService(AlarmManager.class).cancel(pending(c,t));cancelNotice(c,t);}
    static long lastAlarmAt(JSONObject t){return t.optLong("lastAlarmAt",0);}
    static JSONObject newestAlarm(Context c,List<JSONObject> list,long now){
        JSONObject newest=null;
        for(JSONObject t:list){
            if(t.optString("event").isEmpty()||t.optBoolean("silent")||WheelWait.has(WheelWait.state(t))||!inHours(t,now))continue;
            boolean pending=needsAttention(t),ringing=AlarmSoundService.isRinging(t.optString("id"));
            long age=now-lastAlarmAt(t);
            boolean fresh=!t.optBoolean("muted")&&age>=0&&age<AlarmSoundService.seconds(c)*1000L;
            if(!pending&&!ringing&&!fresh)continue;
            if(newest==null||lastAlarmAt(t)>lastAlarmAt(newest))newest=t;
        }
        return newest;
    }
    static boolean needsAttention(JSONObject t){String state=t.optString("state");return !t.optString("event").isEmpty()&&("waiting".equals(state)||"task".equals(state)||"wheel".equals(state));}
    static void restoreNotice(Context c,String id,String event){
        JSONObject t=find(timers(c),id);if(t==null||!needsAttention(t)||!t.optString("event").equals(event))return;
        if(inHours(t,System.currentTimeMillis())){
            if("task".equals(t.optString("state"))&&t.optLong("due")<=System.currentTimeMillis()){schedule(c,t);return;}
            notifyAlert(c,t);return;
        }
        // Separate from the reminder/deadline so a quiet recovery cannot replace it.
        AlarmManager manager=c.getSystemService(AlarmManager.class);PendingIntent p=pendingNotice(c,t);
        long due=hours(t).nextActive(System.currentTimeMillis()+1000);
        try{if(exact(c)){manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);return;}}catch(SecurityException ignored){}
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);
    }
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
        if("running".equals(t.optString("state"))&&t.optBoolean("runAdaptive")&&t.optLong("runEnd")>0&&t.optLong("due")>=t.optLong("runEnd")){
            put(t,"dueZone",zone.getId());put(t,"generation",UUID.randomUUID().toString());return true;
        }
        long remaining=hours(t,ZoneId.of(old)).remaining(now,t.optLong("due"));
        put(t,"due",hours(t).advance(now,remaining));put(t,"dueZone",zone.getId());put(t,"generation",UUID.randomUUID().toString());
        if("running".equals(t.optString("state")))fitPendingRound(t,now,false);
        return true;
    }
    static boolean runExpired(JSONObject t,long now){return t.optBoolean("runLimited")&&RunDuration.expired(t.optLong("runEnd"),now);}
    static boolean clockEnd(JSONObject t){return t.optBoolean("runLimited")&&t.optBoolean("runClockEnd");}
    static long runRemaining(JSONObject t,long now){return "paused".equals(t.optString("state"))&&!clockEnd(t)?t.optLong("runRemaining"):RunDuration.remaining(t.optLong("runEnd"),now);}
    static boolean cutoffState(JSONObject t){return "running".equals(t.optString("state"))||("paused".equals(t.optString("state"))&&clockEnd(t));}
    static boolean finalEligible(JSONObject t,long now){
        long end=t.optLong("runEnd");
        return "running".equals(t.optString("state"))&&runExpired(t,now)&&t.optBoolean("runFinalAlert")&&!t.optBoolean("runFinalFired")&&inHours(t,end)&&inHours(t,now);
    }
    static boolean claimFinal(JSONObject t,long now){
        if(!finalEligible(t,now))return false;
        put(t,"runFinalFired",true);put(t,"runEnded",true);return true;
    }
    static void nextRound(JSONObject t,long now,Random rng){
        put(t,"state","running");
        long due=RunDuration.nextDue(now,t.optLong("minMs"),t.optLong("maxMs"),t.optBoolean("runLimited")?t.optLong("runEnd"):0,t.optBoolean("runAdaptive"),hours(t),rng);
        put(t,"due",due);put(t,"dueZone",ZoneId.systemDefault().getId());put(t,"generation",UUID.randomUUID().toString());
    }
    static boolean finiteWheelExhausted(JSONObject t,JSONArray records){return t.optBoolean("wheelMode")&&(WheelSequence.enabled(t)?WheelSequence.finiteExhausted(t.optJSONObject("sequenceConfig"),records):WheelStore.allSelectedFiniteExhausted(records,t.optJSONArray("wheels")));}
    static boolean finiteWheelExhausted(Context c,JSONObject t){return finiteWheelExhausted(t,WheelStore.read(c));}
    static void endToolRun(JSONObject t){stopRunning(t);put(t,"toolEnded",true);put(t,"snoozed",false);}
    static void endWheelRun(JSONObject t){stopRunning(t);put(t,"wheelEnded",true);put(t,"snoozed",false);}
    static boolean stopDepletedRunning(Context c,JSONObject t,JSONArray records){
        if(!"running".equals(t.optString("state"))||t.optBoolean("snoozed")||!finiteWheelExhausted(t,records))return false;
        cancel(c,t);endWheelRun(t);return true;
    }
    static void reconcileWheelStops(Context c,JSONArray records){
        ArrayList<JSONObject> list=timers(c);boolean changed=false;
        for(JSONObject t:list)if(stopDepletedRunning(c,t,records))changed=true;
        if(changed)save(c,list);
    }
    static long plannedStart(JSONObject t,long now){
        return t.optBoolean("scheduledStart")?RunDuration.resolveClock(t.optString("startDate"),now,t.optInt("startMinute",420),ZoneId.systemDefault(),"Choose a start date and time in the future"):now;
    }
    static long plannedClockEnd(JSONObject t,long start){
        return clockEnd(t)?RunDuration.resolveClock(t.optString("endDate"),start,t.optInt("endMinute",1080),ZoneId.systemDefault(),"End date and time must be after the start"):0;
    }
    static void validateStartPlan(JSONObject t,long now){plannedClockEnd(t,plannedStart(t,now));}
    static void startRun(JSONObject t,long now){
        // Validate before changing the current state, especially when rearming a dated timer.
        long start=plannedStart(t,now),end=plannedClockEnd(t,start);
        put(t,"runRemaining",0);put(t,"runEnded",false);put(t,"wheelEnded",false);put(t,"toolEnded",false);put(t,"runFinalFired",false);
        put(t,"snoozed",false);put(t,"pauseCutoff",false);put(t,"runEnd",0);put(t,"startAt",0);put(t,"plannedEndAt",0);
        if(t.optBoolean("scheduledStart")){
            // Explicit dates are resolved when armed, not again at delayed/background delivery.
            if(clockEnd(t)&&!t.optString("endDate").isEmpty())put(t,"plannedEndAt",end);
            put(t,"startAt",start);put(t,"state","scheduled");put(t,"due",start);put(t,"generation",UUID.randomUUID().toString());
        }else beginRun(t,now);
    }
    static void beginRun(JSONObject t,long start){
        long pinned=t.optLong("plannedEndAt");
        long end=clockEnd(t)?pinned>0?pinned:plannedClockEnd(t,start):
            t.optBoolean("runLimited")?RunDuration.end(start,RunDuration.draw(t.optLong("runMinMs"),t.optLong("runMaxMs"),Chance.RNG)):0;
        if(clockEnd(t)&&end<=start)throw new IllegalArgumentException("End date and time must be after the start");
        put(t,"runEnd",end);put(t,"startAt",0);put(t,"plannedEndAt",0);nextRound(t,start,Chance.RNG);
    }
    static boolean activateScheduled(JSONObject t,long now){
        if(!"scheduled".equals(t.optString("state"))||t.optLong("startAt")>now)return false;
        beginRun(t,t.optLong("startAt",now));return true;
    }
    static void pauseRun(JSONObject t,long now){
        put(t,"pauseCutoff",cutoffPlaceholder(t));
        put(t,"remaining","running".equals(t.optString("state"))?Math.max(1000,activeRemaining(t,now)):duration(t));
        put(t,"runRemaining",runRemaining(t,now));if(!clockEnd(t))put(t,"runEnd",0);
        put(t,"state","paused");put(t,"generation",UUID.randomUUID().toString());
    }
    static void resumeRun(JSONObject t,long now){
        if(t.optBoolean("runLimited")){
            long remaining=runRemaining(t,now);
            if(remaining<=0){endRun(t);return;}
            if(!clockEnd(t))put(t,"runEnd",RunDuration.end(now,remaining));
        }
        put(t,"runRemaining",0);put(t,"state","running");setDue(t,now,t.optLong("remaining",1000));
        fitPendingRound(t,now,t.optBoolean("pauseCutoff"));put(t,"pauseCutoff",false);
    }
    private static boolean cutoffPlaceholder(JSONObject t){return t.optBoolean("runLimited")&&t.optBoolean("runAdaptive")&&t.optLong("runEnd")>0&&t.optLong("due")>=t.optLong("runEnd")&&!t.optBoolean("snoozed");}
    static void fitPendingRound(JSONObject t,long now,boolean wasPlaceholder){
        if(!"running".equals(t.optString("state"))||t.optBoolean("snoozed"))return;
        if(runExpired(t,now))return;
        if(wasPlaceholder||cutoffPlaceholder(t))nextRound(t,now,Chance.RNG);
    }
    static boolean liveRun(JSONObject t){return !"stopped".equals(t.optString("state","stopped"));}
    static boolean editableRun(JSONObject t){return !needsAttention(t)&&!"wheel".equals(t.optString("state"))&&!"task".equals(t.optString("state"))&&!"waiting".equals(t.optString("state"));}
    private static boolean sameDate(JSONObject a,JSONObject b,String key,long resolved){
        String old=a.optString(key),next=b.optString(key);
        if(old.equals(next))return true;
        // Saving an unchanged migrated date displayed from the existing absolute timestamp
        // must not redraw a run or move a previously armed alarm.
        return old.isEmpty()&&resolved>0&&next.equals(RunDuration.dateAt(resolved,ZoneId.systemDefault()));
    }
    private static boolean sameStartSettings(JSONObject a,JSONObject b){
        return a.optInt("startMinute",420)==b.optInt("startMinute",420)&&sameDate(a,b,"startDate",a.optLong("startAt"));
    }
    static long displayedClockEnd(JSONObject t){
        long end=t.optLong("runEnd");if(end>0)return end;
        if(t.optLong("plannedEndAt")>0)return t.optLong("plannedEndAt");
        if(clockEnd(t)&&"scheduled".equals(t.optString("state"))&&t.optLong("startAt")>0)
            return plannedClockEnd(t,t.optLong("startAt"));
        return 0;
    }
    private static boolean sameEndSettings(JSONObject a,JSONObject b){
        if(a.optBoolean("runLimited")!=b.optBoolean("runLimited"))return false;
        if(!a.optBoolean("runLimited"))return true;
        if(clockEnd(a)!=clockEnd(b))return false;
        if(clockEnd(a))return a.optInt("endMinute",1080)==b.optInt("endMinute",1080)&&sameDate(a,b,"endDate",displayedClockEnd(a));
        return a.optLong("runMinMs")==b.optLong("runMinMs")&&a.optLong("runMaxMs")==b.optLong("runMaxMs");
    }
    private static boolean sameHours(JSONObject a,JSONObject b){
        if(a.optBoolean("activeHours")!=b.optBoolean("activeHours"))return false;
        return !a.optBoolean("activeHours")||(a.optInt("activeFrom",360)==b.optInt("activeFrom",360)&&a.optInt("activeTo",1080)==b.optInt("activeTo",1080)&&a.optInt("activeDays",127)==b.optInt("activeDays",127));
    }
    /** Edits keep the current event, drawn interval and persisted run cutoff. */
    static void applyEdit(JSONObject current,JSONObject item,long now,JSONArray records){
        if(!editableRun(current))throw new IllegalArgumentException("Finish the current alarm or task before editing this timer");
        for(String key:new String[]{"state","due","dueZone","remaining","generation","runEnd","runRemaining","runEnded","runFinalFired","pauseCutoff","startAt","plannedEndAt","wheelEnded","toolEnded","snoozed","result","event","muted","failureNotice","successNotice","lastAlarmAt","lastOutcome","lastTask","lastConsequence","lastOutcomeStatus","lastTaskEvent","lastOutcomeEvent","lastOutcomeAt"})
            if(current.has(key))put(item,key,current.opt(key));
        String state=current.optString("state","stopped");
        if(liveRun(current)){put(item,"hidden",current.optBoolean("hidden",true));put(item,"taskHidden",current.optBoolean("taskHidden"));}
        if("stopped".equals(state)){
            validateStartPlan(item,now);
            stopRunning(item);
            // Keep completed-run markers until Start; an old final alarm cannot become snoozable.
            if(!finiteWheelExhausted(item,records))put(item,"wheelEnded",false);
            if(!TimerTool.exhausted(item))put(item,"toolEnded",false);
            return;
        }
        if("scheduled".equals(state)){
            if(!item.optBoolean("scheduledStart")){put(item,"plannedEndAt",0);beginRun(item,now);}
            else if(!sameStartSettings(current,item))startRun(item,now);
            else if(clockEnd(item)){
                // Keep the original scheduled start. Revalidate only a changed end or a legacy end
                // becoming an explicit date, and pin it without rerolling the schedule.
                if(!sameEndSettings(current,item)||item.optLong("plannedEndAt")==0){
                    long end=plannedClockEnd(item,item.optLong("startAt"));
                    put(item,"plannedEndAt",item.optString("endDate").isEmpty()?0:end);
                }
            }else put(item,"plannedEndAt",0);
        }else {
            boolean endChanged=!sameEndSettings(current,item),hoursChanged=!sameHours(current,item);
            boolean wasPlaceholder=cutoffPlaceholder(current);
            if(endChanged){
                if(!item.optBoolean("runLimited")){put(item,"runEnd",0);put(item,"runRemaining",0);}
                else if(clockEnd(item)){put(item,"runEnd",plannedClockEnd(item,now));put(item,"runRemaining",0);}
                else {
                    long total=RunDuration.draw(item.optLong("runMinMs"),item.optLong("runMaxMs"),Chance.RNG);
                    if("paused".equals(state)){put(item,"runEnd",0);put(item,"runRemaining",total);}
                    else {put(item,"runEnd",RunDuration.end(now,total));put(item,"runRemaining",0);}
                }
            }
            if("running".equals(state)){
                if(hoursChanged)setDue(item,now,Math.max(1000,activeRemaining(current,now)));
                boolean adaptiveChanged=current.optBoolean("runAdaptive")!=item.optBoolean("runAdaptive");
                if(endChanged||hoursChanged||adaptiveChanged)fitPendingRound(item,now,wasPlaceholder);
            }
        }
        if(quotaExhausted(item))stopRunning(item);
        else if(finiteWheelExhausted(item,records))endWheelRun(item);
        else if(TimerTool.exhausted(item))endToolRun(item);
        put(item,"generation",UUID.randomUUID().toString());
    }
    static void endRun(JSONObject t){stopRunning(t);put(t,"runEnded",true);put(t,"snoozed",false);}
    /** Central cutoff handler used by alarm delivery, restore and the foreground ticker. */
    static boolean expireRunning(Context c,ArrayList<JSONObject> list,JSONObject t,long now){
        if(!cutoffState(t)||!runExpired(t,now))return false;
        cancel(c,t);
        if(claimFinal(t,now)){
            // Same configured action and limits as an ordinary alarm, never another repeat.
            deliverRound(c,list,t,now);return true;
        }
        endRun(t);
        // A finished task's outcome remains available to acknowledge; don't erase its notification.
        if(!t.optBoolean("failureNotice")&&!t.optBoolean("successNotice"))clearEvent(c,t);
        else AlarmSoundService.stop(c,t.optString("id"));
        return true;
    }
    static void expireDueRuns(Context c,ArrayList<JSONObject> list,long now){
        boolean changed=false;for(JSONObject t:list){
            if(resumeWheelWait(c,list,t,now)){changed=true;continue;}
            boolean started=activateScheduled(t,now);
            if(expireRunning(c,list,t,now))changed=true;
            else if(started){changed=true;schedule(c,t);}
        }
        if(changed)save(c,list);
    }
    static void schedule(Context c,JSONObject t){
        String state=t.optString("state");boolean scheduled="scheduled".equals(state),pausedClock="paused".equals(state)&&clockEnd(t);
        boolean wheelWait="wheel".equals(state)&&WheelWait.has(WheelWait.state(t));
        if(!wheelWait&&!scheduled&&!pausedClock&&!"running".equals(state)&&!"task".equals(state))return;
        AlarmManager m=c.getSystemService(AlarmManager.class);PendingIntent p=pending(c,t);
        long now=System.currentTimeMillis();
        long due;
        if(wheelWait)due=Math.max(now+1000,WheelWait.state(t).optLong("wheelWaitUntil"));
        else if(scheduled||pausedClock)due=Math.max(now+1000,t.optLong(scheduled?"startAt":"runEnd"));
        else {
            long next=hours(t).nextActive(Math.max(now+1000,t.optLong("due")));
            due=Math.max(now+1000,RunDuration.wakeAt(next,t.optBoolean("runLimited")?t.optLong("runEnd"):0,"running".equals(state)));
        }
        try{if(exact(c)){m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);return;}}catch(SecurityException ignored){}
        m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);
    }
    static long duration(JSONObject t){return Chance.integer(t.optLong("minMs")/1000,t.optLong("maxMs")/1000)*1000;}
    static void setRunning(JSONObject t,long delay){
        put(t,"state","running");setDue(t,System.currentTimeMillis(),delay);
    }
    static void clearEvent(Context c,JSONObject t){
        WheelWait.clear(t);t.remove("sequenceRun");
        AlarmSoundService.stop(c,t.optString("id"));cancelNotice(c,t);put(t,"event","");put(t,"pendingWheel","");put(t,"spinsLeft",0); c.getSystemService(NotificationManager.class).cancel(t.optString("id"),1);
    }
    static void restore(Context c,boolean boot){
        ArrayList<JSONObject> list=timers(c);boolean changed=false;long now=System.currentTimeMillis();
        JSONArray wheels=WheelStore.read(c);
        Set<String> delivered=new HashSet<>();
        for(JSONObject t:list){
            if(resumeWheelWait(c,list,t,now)){delivered.add(t.optString("id"));changed=true;}
            if(activateScheduled(t,now))changed=true;
            boolean wasFinal=t.optBoolean("runFinalFired");
            if(expireRunning(c,list,t,now)||stopDepletedRunning(c,t,wheels))changed=true;else if(rebaseZone(t,now))changed=true;
            if(!wasFinal&&t.optBoolean("runFinalFired"))delivered.add(t.optString("id"));
        }
        if(changed)save(c,list);
        Set<String> visible=new HashSet<>();
        for(android.service.notification.StatusBarNotification n:c.getSystemService(NotificationManager.class).getActiveNotifications())if(n.getTag()!=null)visible.add(n.getTag());
        for(JSONObject t:list){
            schedule(c,t);
            // Boot, app update, permission grant or a dismissed pending notification.
            if(!delivered.contains(t.optString("id"))&&needsAttention(t)&&(boot||!visible.contains(t.optString("id"))))restoreNotice(c,t.optString("id"),t.optString("event"));
        }
        WheelWait.restore(c);
    }
    static void createChannels(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel a=new NotificationChannel(LOUD,"Random timer alerts",NotificationManager.IMPORTANCE_HIGH);
        a.enableVibration(true);n.createNotificationChannel(a);
        NotificationChannel b=new NotificationChannel(QUIET,"Silent timer alerts",NotificationManager.IMPORTANCE_DEFAULT);
        b.setSound(null,null);b.enableVibration(false);n.createNotificationChannel(b);
        NotificationChannel r=new NotificationChannel(RINGING,"Ringing alarm controls",NotificationManager.IMPORTANCE_HIGH);
        r.setSound(null,null);r.enableVibration(false);n.createNotificationChannel(r);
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
            if(WheelSequence.enabled(t))return !WheelSequence.quotaCanDraw(t.optJSONObject("sequenceConfig"),max-used,partial);
            if(t.optBoolean("wheelMode"))return !Quota.canDraw(max,used,t.optInt("spinMin",1),t.optInt("spinMax",1),false,partial);
            if(used>=max&&!refill)return true;
            if(t.optBoolean("number")&&Quota.canDraw(max,used,t.optLong("low"),t.optLong("high"),refill,partial))return false;
            if(Templates.quotaCanDraw(t.optString("routine"),max,used,refill,partial))return false;
            if(t.optBoolean("timedTask")&&Templates.quotaCanDraw(t.optString("consequences"),max,used,refill,partial))return false;
            return true;
        }catch(IllegalArgumentException e){return true;}
    }
    static void stopRunning(JSONObject t){
        put(t,"state","stopped");put(t,"due",0);put(t,"startAt",0);put(t,"plannedEndAt",0);put(t,"runRemaining",0);put(t,"generation",UUID.randomUUID().toString());
    }
    static void repeatOrStop(JSONObject t,JSONArray records){
        if(t.optBoolean("runFinalFired")||runExpired(t,System.currentTimeMillis()))endRun(t);
        else if(finiteWheelExhausted(t,records))endWheelRun(t);
        else if(TimerTool.exhausted(t))endToolRun(t);
        else if(t.optBoolean("repeat",true)&&!quotaExhausted(t))nextRound(t,System.currentTimeMillis(),Chance.RNG);else stopRunning(t);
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
        if(TimerTool.enabled(t))return TimerTool.generate(t,Chance.RNG);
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
    static void notifyAlert(Context c,JSONObject t){postAlert(c,t,false,false);}
    static void ringAlert(Context c,JSONObject t){postAlert(c,t,true,false);}
    static void fallbackNotification(Context c,String id,String event){
        JSONObject t=find(timers(c),id);if(t!=null&&event.equals(t.optString("event"))&&!t.optBoolean("muted")&&!t.optBoolean("silent")){
            c.getSystemService(NotificationManager.class).cancel(id,1);postAlert(c,t,false,true);
        }
    }
    static void muteEvent(Context c,String id,String event){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null||event==null||event.isEmpty()||!event.equals(t.optString("event")))return;
        if(!t.optBoolean("muted")){put(t,"muted",true);save(c,list);}
        c.getSystemService(NotificationManager.class).cancel(id,1);notifyAlert(c,t);if(needsAttention(t)&&!inHours(t,System.currentTimeMillis()))restoreNotice(c,id,event);
    }
    static String alertBody(JSONObject t){
        String body=t.optString("result");
        if("wheel".equals(t.optString("state"))&&WheelWait.has(WheelWait.state(t))){JSONObject wait=WheelWait.state(t);return wait.optString("wheelWaitResult")+"\n"+WheelWait.status(wait,System.currentTimeMillis());}
        if("task".equals(t.optString("state"))){
            boolean hidden=t.optBoolean("taskHidden");
            body=AlarmPolicy.taskNotice(hidden,body,hidden?"":java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date(t.optLong("due"))));
        }
        if("stopped".equals(t.optString("state"))&&quotaExhausted(t))body+=" • Quota limit reached; timer stopped";
        return body;
    }
    private static void postAlert(Context c,JSONObject t,boolean ring,boolean fallback){
        createChannels(c);
        if(!notifications(c)||!inHours(t,System.currentTimeMillis()))return;
        boolean shouldRing=!t.optBoolean("silent")&&!t.optBoolean("muted");
        boolean playback=ring&&shouldRing&&AlarmSoundService.start(c,t);
        String channel=playback||AlarmSoundService.isRinging(t.optString("id"))?RINGING:shouldRing&&(fallback||ring)?LOUD:QUIET;
        boolean wheel="wheel".equals(t.optString("state")),task="task".equals(t.optString("state"));
        boolean outcome=t.optBoolean("failureNotice")||t.optBoolean("successNotice");
        String destination=!t.optString("event").isEmpty()?"chance://alarm/"+t.optString("id")+"/"+t.optString("event"):"chance://timer/"+t.optString("id");
        Intent open=new Intent(c,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP)
          .setData(Uri.parse(destination));
        PendingIntent go=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        String body=alertBody(t);
        Notification.Builder b=new Notification.Builder(c,channel)
          .setSmallIcon(R.drawable.ic_alarm).setContentTitle(t.optString("name"))
          .setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
          .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PRIVATE)
          .setContentIntent(go).setAutoCancel(!playback&&!wheel&&!task&&!t.optBoolean("wait")).setOngoing(playback);
        if((ring||fallback)&&shouldRing&&fullScreenEnabled(c)&&fullScreenAllowed(c))b.setFullScreenIntent(go,true);
        if(wheel){
            b.setOngoing(true).addAction(new Notification.Action.Builder(null,"Open wheel",go).build())
                .addAction(new Notification.Action.Builder(null,"Silence",action(c,t,"silence")).build());
        }else if(task){
            b.setOngoing(true).addAction(new Notification.Action.Builder(null,"Silence",action(c,t,"silence")).build())
                .addAction(new Notification.Action.Builder(null,"Task completed",action(c,t,"done")).build());
        }else if(!t.optBoolean("failureNotice")&&!t.optBoolean("successNotice")){
            b.addAction(new Notification.Action.Builder(null,"Silence",action(c,t,"silence")).build())
             .addAction(new Notification.Action.Builder(null,"Done",action(c,t,"done")).build());
            if(!t.optBoolean("runEnded")&&!t.optBoolean("wheelEnded")&&!t.optBoolean("toolEnded")&&!runExpired(t,System.currentTimeMillis()))b.addAction(new Notification.Action.Builder(null,"Snooze 5m",action(c,t,"snooze")).build());
        }else if(playback||!t.optBoolean("muted")&&!t.optBoolean("silent")){
            b.addAction(new Notification.Action.Builder(null,"Silence",action(c,t,"silence")).build());
        }
        try{c.getSystemService(NotificationManager.class).notify(t.optString("id"),1,b.build());}catch(SecurityException ignored){}
    }
    static void finishTask(Context c,ArrayList<JSONObject> list,JSONObject t,boolean success){
        AlarmSoundService.stop(c,t.optString("id"));cancel(c,t);
        String task=t.optString("result"),consequence="",previousEvent=t.optString("event");String result=success?"Task completed: "+task:"Task failed: "+task;
        if(!success && !t.optString("consequences").trim().isEmpty()){
            try {
                List<String> choices=Chance.lines(t.optString("consequences"));
                consequence=expandLimited(t,choices.get((int)Chance.integer(0,choices.size()-1)));
                result+="\nConsequence: "+consequence;
            }catch(IllegalArgumentException ignored){ /* Invalid legacy data must not prevent timeout. */ }
        }
        put(t,"lastOutcome",result);put(t,"result",result);put(t,"event",UUID.randomUUID().toString());
        put(t,"lastTask",task);put(t,"lastConsequence",consequence);put(t,"lastOutcomeStatus",success?"completed":"failed");put(t,"lastTaskEvent",previousEvent);put(t,"lastOutcomeEvent",t.optString("event"));put(t,"lastOutcomeAt",System.currentTimeMillis());
        put(t,"failureNotice",!success);put(t,"successNotice",success);put(t,"muted",success);
        if(!success)put(t,"lastAlarmAt",System.currentTimeMillis());
        repeatOrStop(t,WheelStore.read(c));
        saveTaskOutcome(c,list,t);schedule(c,t);
        c.getSystemService(NotificationManager.class).cancel(t.optString("id"),1);
        if(success)notifyAlert(c,t);else ringAlert(c,t);
    }
    static void fire(Context c,String id,String generation){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null||generation==null||!generation.equals(t.optString("generation")))return;
        long now=System.currentTimeMillis();
        if(activateScheduled(t,now)){save(c,list);}
        if(expireRunning(c,list,t,now)){save(c,list);return;}
        String state=t.optString("state");
        if("wheel".equals(state)&&WheelWait.has(WheelWait.state(t))){if(!resumeWheelWait(c,list,t,now))schedule(c,t);return;}
        if(!"running".equals(state)&&!"task".equals(state)){schedule(c,t);return;}
        if(rebaseZone(t,now)){save(c,list);schedule(c,t);return;}
        if(!inHours(t,now)){
            // Android can deliver a delayed alarm after the active window closes.
            // Defer one event only; never replay a backlog or issue off-hours alerts.
            if(t.optLong("due")<=now){put(t,"due",hours(t).nextActive(now));put(t,"generation",UUID.randomUUID().toString());save(c,list);}
            schedule(c,t);return;
        }
        if(t.optLong("due")>now){schedule(c,t);return;}
        if("task".equals(state)){finishTask(c,list,t,false);return;}
        deliverRound(c,list,t,now);
    }
    static void deliverRound(Context c,ArrayList<JSONObject> list,JSONObject t,long now){
        String id=t.optString("id");
        if(stopDepletedRunning(c,t,WheelStore.read(c))){save(c,list);return;}
        if(!t.optBoolean("snoozed")&&TimerTool.exhausted(t)){endToolRun(t);save(c,list);return;}
        if(!t.optBoolean("snoozed")&&quotaExhausted(t)){stopRunning(t);save(c,list);return;}
        if(WheelSequence.enabled(t)&&!t.optBoolean("snoozed")){
            JSONArray records=WheelStore.read(c);JSONObject run=WheelSequence.begin(t.optJSONObject("sequenceConfig"),records,WheelSequence.quota(t),WheelSequence.partial(t),Chance.RNG);
            if(run.optBoolean("done")){
                put(t,"result",WheelSequence.summary(run));put(t,"event",UUID.randomUUID().toString());put(t,"successNotice",true);put(t,"failureNotice",false);put(t,"muted",true);
                repeatOrStop(t,records);save(c,list);schedule(c,t);history(c,t.optString("name"),t.optString("result"));notifyAlert(c,t);return;
            }
            put(t,"sequenceRun",run);syncSequence(t,run);put(t,"state","wheel");put(t,"due",0);put(t,"spinResults","");put(t,"spinNames",new JSONArray());put(t,"event",UUID.randomUUID().toString());
            put(t,"failureNotice",false);put(t,"successNotice",false);put(t,"muted",false);put(t,"lastAlarmAt",now);
            save(c,list);ringAlert(c,t);return;
        }
        if(t.optBoolean("wheelMode")&&!t.optBoolean("snoozed")){
            JSONArray records=WheelStore.read(c);WheelStore.Choice w=WheelStore.chooseAlarm(records,t.optJSONArray("wheels"),Chance.RNG);
            if(w==null){
                AlarmSoundService.stop(c,id);
                put(t,"result",t.optBoolean("wheelSpecific")?"Specific wheel unavailable — round skipped. Check its stock or edit the timer.":"No eligible selected wheel — round skipped. Check wheel stock or select Random Add / Remove for a linked collection.");put(t,"event",UUID.randomUUID().toString());put(t,"successNotice",true);put(t,"failureNotice",false);put(t,"muted",true);
                repeatOrStop(t,records);save(c,list);schedule(c,t);history(c,t.optString("name"),t.optString("result"));notifyAlert(c,t);return;
            }
            int count=WheelModel.roundCount(t.optInt("spinMin",1),t.optInt("spinMax",1),w.availableSpins(),t.optBoolean("quota")?t.optLong("quotaMax")-t.optLong("quotaUsed"):WheelModel.MAX,!t.optBoolean("quota")||t.optBoolean("quotaPartial",true),Chance.RNG);
            if(count==0){stopRunning(t);save(c,list);return;}
            put(t,"pendingWheel",w.id);put(t,"wheelName",w.name);put(t,"spinsLeft",count);put(t,"spinResults","");put(t,"spinNames",new JSONArray());put(t,"state","wheel");put(t,"due",0);
            put(t,"result","Spin "+w.name+" • "+count+" remaining");put(t,"event",UUID.randomUUID().toString());
            put(t,"failureNotice",false);put(t,"successNotice",false);put(t,"muted",false);put(t,"lastAlarmAt",now);
            save(c,list);ringAlert(c,t);return;
        }
        boolean snoozed=t.optBoolean("snoozed");
        String value;try{value=snoozed?t.optString("result"):generate(t);}catch(IllegalArgumentException e){stopRunning(t);put(t,"result","Timer stopped: "+e.getMessage());save(c,list);history(c,t.optString("name"),t.optString("result"));return;}
        beginResult(t,value,false,WheelStore.read(c));put(t,"lastAlarmAt",now);
        save(c,list);schedule(c,t);if(!snoozed)history(c,t.optString("name"),value);ringAlert(c,t);
    }
    static void syncSequence(JSONObject t,JSONObject run){
        for(String key:new String[]{"pendingWheel","wheelName","spinsLeft"})put(t,key,run.opt(key));
        put(t,"result","Spin "+run.optString("wheelName")+" • "+run.optInt("spinsLeft")+" remaining • "+WheelSequence.position(run));
    }
    static void beginResult(JSONObject t,String value,boolean muted,JSONArray records){
        WheelWait.clear(t);t.remove("sequenceRun");
        put(t,"snoozed",false);put(t,"result",value);put(t,"event",UUID.randomUUID().toString());
        put(t,"failureNotice",false);put(t,"successNotice",false);put(t,"muted",muted);
        put(t,"pendingWheel","");put(t,"spinsLeft",0);
        if(t.optBoolean("timedTask")){
            long seconds=Chance.integer(t.optLong("taskMinMs")/1000,t.optLong("taskMaxMs")/1000);
            put(t,"state","task");setDue(t,System.currentTimeMillis(),seconds*1000);
        }else if(t.optBoolean("wait")){put(t,"state","waiting");put(t,"due",0);}
        else repeatOrStop(t,records);
    }
    /** Each spin spends one unit, and is committed atomically with the remaining count. */
    static WheelStore.Spin spinWheel(Context c,String id,String event){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null||!"wheel".equals(t.optString("state"))||!t.optString("event").equals(event)||t.optInt("spinsLeft")<1)throw new IllegalArgumentException("This round is no longer active");
        if(WheelWait.has(WheelWait.state(t)))throw new IllegalArgumentException("Wait for the wheel timer to finish");
        JSONArray records=WheelStore.read(c);WheelStore.Choice w=WheelStore.choice(records,t.optString("pendingWheel"));
        if(w==null||!w.options().ready())throw new IllegalArgumentException("No eligible options remain. Finish the round.");
        if(t.optBoolean("quota")&&t.optLong("quotaUsed")>=t.optLong("quotaMax"))throw new IllegalArgumentException("Spin quota reached");
        JSONObject run=t.optJSONObject("sequenceRun");
        boolean keepRing=t.optBoolean("strictRing")&&!t.optBoolean("muted")&&!t.optBoolean("silent");
        WheelStore.Spin spin=run==null?WheelStore.spin(w,Chance.RNG):WheelSequence.spin(run,records,WheelSequence.quota(t),WheelSequence.partial(t),Chance.RNG,System.currentTimeMillis()+WheelWait.REVEAL_DELAY_MS);
        if(t.optBoolean("quota"))put(t,"quotaUsed",t.optLong("quotaUsed")+1);
        if(run!=null){
            if(run.optBoolean("done"))beginResult(t,WheelSequence.summary(run),!keepRing,records);
            else {syncSequence(t,run);put(t,"muted",!keepRing);}
        }else{
        int left=spin.remaining(t.optInt("spinsLeft"));
        WheelRoundSummary.record(t,spin);String results=t.optString("spinResults");results+=(results.isEmpty()?"":"\n")+spin.result;put(t,"spinResults",results);
        WheelWait.arm(t,spin,System.currentTimeMillis()+WheelWait.REVEAL_DELAY_MS);
        if(WheelWait.has(t)||(left>0&&w.options().ready()&&(!t.optBoolean("quota")||t.optLong("quotaUsed")<t.optLong("quotaMax")))){
            put(t,"spinsLeft",left);put(t,"muted",!keepRing);put(t,"result","Spin "+w.name+" • "+left+" remaining");
        }else beginResult(t,WheelRoundSummary.finish(t,records),!keepRing,records);
        }
        if(WheelWait.has(WheelWait.state(t))){keepRing=false;put(t,"muted",true);}
        JSONArray timers=new JSONArray();for(JSONObject timer:list)timers.put(timer);
        if(!prefs(c).edit().putString("timers",timers.toString()).putString(WheelStore.KEY,records.toString()).commit())throw new IllegalStateException("Could not save spin");
        reconcileWheelStops(c,records);
        if(!keepRing||!needsAttention(t))AlarmSoundService.stop(c,id);
        cancelNotice(c,t);schedule(c,t);history(c,t.optString("name")+" — "+w.name,spin.result);if(run!=null&&run.optBoolean("done"))history(c,t.optString("name"),WheelSequence.summary(run));
        c.getSystemService(NotificationManager.class).cancel(id,1);if(keepRing&&needsAttention(t))ringAlert(c,t);else notifyAlert(c,t);return spin;
    }
    static boolean completeWheelWait(JSONObject t,JSONArray records,long now,Random rng){
        if(!"wheel".equals(t.optString("state")))return false;
        JSONObject state=WheelWait.state(t);if(!WheelWait.has(state)||WheelWait.active(state,now))return false;
        JSONObject run=t.optJSONObject("sequenceRun");
        if(run!=null){
            WheelSequence.resumeWait(run,records,WheelSequence.quota(t),WheelSequence.partial(t),rng,now);
            if(run.optBoolean("done"))beginResult(t,WheelSequence.summary(run),true,records);else syncSequence(t,run);
        }else{
            WheelWait.clear(t);WheelStore.Choice w=WheelStore.choice(records,t.optString("pendingWheel"));
            if(t.optInt("spinsLeft")>0&&w!=null&&w.options().ready()&&WheelSequence.quota(t)>0)put(t,"result","Spin "+w.name+" • "+t.optInt("spinsLeft")+" remaining");
            else beginResult(t,WheelRoundSummary.finish(t,records),true,records);
        }
        put(t,"muted",false);put(t,"lastAlarmAt",now);return true;
    }
    static boolean resumeWheelWait(Context c,ArrayList<JSONObject> list,JSONObject t,long now){
        if(!"wheel".equals(t.optString("state"))||!WheelWait.has(WheelWait.state(t))||WheelWait.active(WheelWait.state(t),now))return false;
        if(!completeWheelWait(t,WheelStore.read(c),now,Chance.RNG))return false;
        cancel(c,t);save(c,list);schedule(c,t);ringAlert(c,t);if(needsAttention(t)&&!inHours(t,now))restoreNotice(c,t.optString("id"),t.optString("event"));return true;
    }
    static void command(Context c,String id,String event,String command){
        ArrayList<JSONObject> list=timers(c);JSONObject t=find(list,id);
        if(t==null || command==null || (event!=null && (!event.equals(t.optString("event"))||event.isEmpty())))return;
        long now=System.currentTimeMillis();
        if(!"delete".equals(command)&&!"stop".equals(command)&&expireRunning(c,list,t,now)){save(c,list);return;}
        String state=t.optString("state");
        if("silence".equals(command)){AlarmSoundService.stop(c,id);muteEvent(c,id,t.optString("event"));return;}
        if("task".equals(state) && ("done".equals(command)||"fail".equals(command))){
            if(System.currentTimeMillis()>=t.optLong("due")||"fail".equals(command)){finishTask(c,list,t,false);return;}
            if("done".equals(command)){finishTask(c,list,t,true);return;}
            return;
        }
        if("wheel".equals(state)){
            if(WheelWait.has(WheelWait.state(t))&&!"stop".equals(command)&&!"delete".equals(command))return;
            JSONObject run=t.optJSONObject("sequenceRun");
            if(run!=null&&("skipSequenceWheel".equals(command)||"skip".equals(command)||"finishWheel".equals(command))){
                JSONArray records=WheelStore.read(c);boolean keepRing=t.optBoolean("strictRing")&&!t.optBoolean("muted")&&!t.optBoolean("silent");
                if("skipSequenceWheel".equals(command))WheelSequence.skip(run,records,WheelSequence.quota(t),WheelSequence.partial(t),Chance.RNG);else WheelSequence.finish(run);
                if(run.optBoolean("done")){
                    String summary=WheelSequence.summary(run);
                    if(run.optInt("total")>0)beginResult(t,summary,!keepRing,records);
                    else {clearEvent(c,t);put(t,"result",summary);repeatOrStop(t,records);}
                    history(c,t.optString("name"),summary);
                }else {syncSequence(t,run);put(t,"muted",!keepRing);}
                if(!keepRing||!needsAttention(t))AlarmSoundService.stop(c,id);
                cancelNotice(c,t);save(c,list);schedule(c,t);c.getSystemService(NotificationManager.class).cancel(id,1);
                if(keepRing&&needsAttention(t))ringAlert(c,t);else if(!t.optString("event").isEmpty())notifyAlert(c,t);return;
            }
            if("skip".equals(command)||"finishWheel".equals(command)){
                String results=t.optString("spinResults");
                boolean keepRing=t.optBoolean("strictRing")&&!t.optBoolean("muted")&&!t.optBoolean("silent");
                if(!keepRing||results.isEmpty())AlarmSoundService.stop(c,id);cancelNotice(c,t);
                if(!results.isEmpty()){JSONArray records=WheelStore.read(c);beginResult(t,WheelRoundSummary.finish(t,records),!keepRing,records);save(c,list);schedule(c,t);c.getSystemService(NotificationManager.class).cancel(id,1);if(keepRing&&needsAttention(t))ringAlert(c,t);else notifyAlert(c,t);return;}
                String skipped="Wheel round skipped: "+t.optString("wheelName");put(t,"result",skipped);clearEvent(c,t);repeatOrStop(t,WheelStore.read(c));save(c,list);schedule(c,t);history(c,t.optString("name"),skipped);return;
            }
            if(!"stop".equals(command)&&!"delete".equals(command))return;
        }
        if("task".equals(state)&&("pause".equals(command)||"snooze".equals(command)||"skip".equals(command)))return;
        switch(command){
            case "done": case "skip":
                if("waiting".equals(state))repeatOrStop(t,WheelStore.read(c));
                clearEvent(c,t);break;
            case "snooze":
                if(t.optBoolean("runEnded")||t.optBoolean("wheelEnded")||t.optBoolean("toolEnded")||runExpired(t,now))return;
                cancel(c,t);put(t,"snoozed",true);setRunning(t,300000);clearEvent(c,t);break;
            case "pause":
                if(!"running".equals(state))return;
                cancel(c,t);pauseRun(t,now);clearEvent(c,t);break;
            case "resetTool":
                if(!TimerTool.finite(t)||needsAttention(t)||quotaExhausted(t))return;
                validateStartPlan(t,now);cancel(c,t);clearEvent(c,t);TimerTool.reset(t);
                if(TimerTool.exhausted(t))endToolRun(t);else startRun(t,now);break;
            case "resetQuota":
                if(!t.optBoolean("quota")||needsAttention(t))return;
                validateStartPlan(t,now);cancel(c,t);clearEvent(c,t);put(t,"quotaUsed",0);put(t,"snoozed",false);
                if(quotaExhausted(t))stopRunning(t);else if(finiteWheelExhausted(c,t))endWheelRun(t);else if(TimerTool.exhausted(t))endToolRun(t);else startRun(t,now);break;
            case "startNow":
                if(!"scheduled".equals(state))return;
                // Validate an early start before cancelling the existing scheduled wake-up.
                if(clockEnd(t)&&t.optLong("plannedEndAt")>0&&t.optLong("plannedEndAt")<=now)throw new IllegalArgumentException("End date and time must be after the start");
                if(clockEnd(t)&&t.optLong("plannedEndAt")==0)plannedClockEnd(t,now);
                cancel(c,t);beginRun(t,now);break;
            case "resume":
                if(!"paused".equals(state)&&!"stopped".equals(state))return;
                if(quotaExhausted(t))return;
                if(finiteWheelExhausted(c,t)){endWheelRun(t);break;}
                if(TimerTool.exhausted(t)){endToolRun(t);break;}
                if("paused".equals(state))resumeRun(t,now);else startRun(t,now);break;
            case "stop":
                cancel(c,t);stopRunning(t);put(t,"runEnd",0);put(t,"runFinalFired",false);put(t,"runEnded",false);put(t,"wheelEnded",false);put(t,"toolEnded",false);put(t,"snoozed",false);clearEvent(c,t);break;
            case "delete":
                cancel(c,t);clearEvent(c,t);list.remove(t);break;
            default:return;
        }
        save(c,list);if(!"delete".equals(command))schedule(c,t);
    }
}
