package nz.co.fordwalls.chance;

import android.app.*;
import android.content.*;
import android.net.Uri;
import org.json.*;

/** Persisted per-result waits. A wait gates progression, independently of stock and spin counts. */
final class WheelWait {
    static final long REVEAL_DELAY_MS=2200;
    static final String SINGLE="wheel.wait.single", FIRE="nz.co.fordwalls.chance.WHEEL_WAIT";
    static boolean has(JSONObject s){return s!=null&&s.optLong("wheelWaitUntil")>0;}
    static boolean active(JSONObject s,long now){return has(s)&&now<s.optLong("wheelWaitUntil");}
    static JSONObject state(JSONObject timer){JSONObject run=timer.optJSONObject("sequenceRun");return run==null?timer:run;}
    static void clear(JSONObject s){for(String key:new String[]{"wheelWaitUntil","wheelWaitHidden","wheelWaitResult"})s.remove(key);}
    static void arm(JSONObject s,WheelStore.Spin spin,long now){
        if(has(s))throw new IllegalArgumentException("Wait for the wheel timer to finish");
        if(spin.waitMs==0)return;
        TimerStore.put(s,"wheelWaitUntil",now+spin.waitMs);TimerStore.put(s,"wheelWaitHidden",spin.waitHidden);TimerStore.put(s,"wheelWaitResult",spin.displayResult());
    }
    static String duration(long ms){long sec=Math.max(0,(ms+999)/1000),days=sec/86400,hours=sec/3600%24,mins=sec/60%60;return (days>0?days+"d ":"")+(hours>0?hours+"h ":"")+(mins>0?mins+"m ":"")+(sec%60)+"s";}
    static String status(JSONObject s,long now){
        if(!active(s,now))return "Timer finished • Ready to continue";
        return s.optBoolean("wheelWaitHidden")?"Timer running • Countdown hidden":"Wait remaining: "+duration(s.optLong("wheelWaitUntil")-now);
    }
    static JSONObject slots(Context c){try{return new JSONObject(TimerStore.prefs(c).getString(SINGLE,"{}"));}catch(JSONException e){return new JSONObject();}}
    static JSONObject single(Context c,String id){JSONObject s=slots(c).optJSONObject(id);return s==null?new JSONObject():s;}
    static String withSingle(Context c,String id,JSONObject s){JSONObject all=slots(c);TimerStore.put(all,id,s);return all.toString();}
    static void saveSingle(Context c,String id,JSONObject s,JSONArray wheels){
        if(!TimerStore.prefs(c).edit().putString(SINGLE,withSingle(c,id,s)).putString(WheelStore.KEY,wheels.toString()).commit())throw new IllegalStateException("Could not save wheel timer");
        TimerStore.reconcileWheelStops(c,wheels);schedule(c);
    }
    private static PendingIntent pending(Context c){return PendingIntent.getBroadcast(c,0,new Intent(c,AlarmReceiver.class).setAction(FIRE).setData(Uri.parse("chance://wheel-wait")),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void schedule(Context c){
        long due=Long.MAX_VALUE;JSONObject run=WheelSequence.manual(c);
        if(has(run))due=run.optLong("wheelWaitUntil");
        JSONObject all=slots(c);java.util.Iterator<String> keys=all.keys();while(keys.hasNext()){JSONObject s=all.optJSONObject(keys.next());if(has(s))due=Math.min(due,s.optLong("wheelWaitUntil"));}
        AlarmManager m=c.getSystemService(AlarmManager.class);PendingIntent p=pending(c);m.cancel(p);
        if(due==Long.MAX_VALUE)return;due=Math.max(System.currentTimeMillis()+1000,due);
        try{if(TimerStore.exact(c)){m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);return;}}catch(SecurityException ignored){}
        m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);
    }
    static void removeSingle(Context c,String id){
        JSONObject all=slots(c);all.remove(id);
        if(!TimerStore.prefs(c).edit().putString(SINGLE,all.toString()).commit())throw new IllegalStateException("Could not remove wheel timer");
        c.getSystemService(NotificationManager.class).cancel("wheel.wait."+id,1);schedule(c);
    }
    static java.util.List<String> finishDueSlots(JSONObject all,long now){
        java.util.List<String> completed=new java.util.ArrayList<>();java.util.Iterator<String> keys=all.keys();
        while(keys.hasNext()){String id=keys.next();JSONObject s=all.optJSONObject(id);if(has(s)&&!active(s,now)){clear(s);completed.add(id);}}
        return completed;
    }
    static void tick(Context c){restore(c,false);}
    static void restore(Context c){restore(c,true);}
    /** Repeated/stale broadcasts can only settle currently due waits, never redraw them. */
    private static void restore(Context c,boolean reschedule){
        long now=System.currentTimeMillis();JSONObject run=WheelSequence.manual(c);
        if(has(run)&&!active(run,now)){
            JSONArray wheels=WheelStore.read(c);WheelSequence.resumeWait(run,wheels,Long.MAX_VALUE,true,Chance.RNG,now);WheelSequence.saveManual(c,run,wheels);
            notice(c,"sequence",run.optString("name"));reschedule=true;
        }
        JSONObject all=slots(c);java.util.List<String> completed=finishDueSlots(all,now);
        if(!completed.isEmpty()){
            if(!TimerStore.prefs(c).edit().putString(SINGLE,all.toString()).commit())throw new IllegalStateException("Could not finish wheel timer");
            for(String id:completed)notice(c,id,all.optJSONObject(id).optString("wheelName","Wheel"));
        }
        if(reschedule||!completed.isEmpty())schedule(c);
    }
    private static void notice(Context c,String id,String name){
        TimerStore.createChannels(c);if(!TimerStore.notifications(c))return;
        Uri uri=new Uri.Builder().scheme("chance").authority("wheelwait").appendPath(id).appendPath("ready").build();
        Intent i=new Intent(c,MainActivity.class).setData(uri).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent p=PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,TimerStore.LOUD).setSmallIcon(R.drawable.ic_alarm).setContentTitle(name).setContentText("Wheel timer finished • Open to continue").setContentIntent(p).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
        try{c.getSystemService(NotificationManager.class).notify("wheel.wait."+id,1,n);}catch(SecurityException ignored){}
    }
}
