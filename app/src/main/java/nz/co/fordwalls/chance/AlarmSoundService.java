package nz.co.fordwalls.chance;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import org.json.JSONObject;
import java.util.*;

/** One foreground audio player, with independently silenced/expired timer events. */
public final class AlarmSoundService extends Service {
    private static final String START="nz.co.fordwalls.chance.RING", SILENCE_ALL="nz.co.fordwalls.chance.SILENCE_ALL";
    private static final String CHANNEL="chance_ring_service";
    private static final int NOTIFICATION=827;
    private static AlarmSoundService instance;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<String,Ring> ringing=new LinkedHashMap<>();
    private MediaPlayer player;
    private Vibrator vibrator;
    private boolean triedFallback=false;
    private static final class Ring {
        final String event;final long until;final boolean test;
        Ring(String event,long until,boolean test){this.event=event;this.until=until;this.test=test;}
    }
    static boolean start(Context c,JSONObject timer){
        return launch(c,timer.optString("id"),timer.optString("event"),false,AlarmPolicy.duration(timer.optBoolean("strictRing"),TimerStore.needsAttention(timer),seconds(c)));
    }
    static int seconds(Context c){
        String raw=TimerStore.prefs(c).getString("ring.seconds","120");
        return AlarmPolicy.seconds(raw);
    }
    static boolean test(Context c){return launch(c,"__test__",UUID.randomUUID().toString(),true,15);}
    private static boolean launch(Context c,String id,String event,boolean test,int seconds){
        if(id.isEmpty()||event.isEmpty())return false;
        try{c.startForegroundService(new Intent(c,AlarmSoundService.class).setAction(START)
                .putExtra("id",id).putExtra("event",event).putExtra("test",test).putExtra("seconds",seconds));return true;}
        catch(RuntimeException e){return false;} // Android can disallow foreground starts, e.g. an inexact background alarm.
    }
    static void stop(Context c,String id){
        if(instance!=null){instance.ringing.remove(id);if(instance.ringing.isEmpty()){instance.handler.removeCallbacks(instance.tick);instance.releasePlayer();instance.stopVibration();instance.stopForeground(STOP_FOREGROUND_REMOVE);instance.stopSelf();}}
    }
    static boolean isRinging(String id){return instance!=null&&instance.ringing.containsKey(id);}
    static void stopAll(Context c){if(instance!=null)instance.silenceAll();}
    @Override public void onCreate(){super.onCreate();instance=this;}
    @Override public IBinder onBind(Intent i){return null;}
    private Notification foregroundNotice(){
        NotificationManager m=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Alarm playback",NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);channel.enableVibration(false);m.createNotificationChannel(channel);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).setData(Uri.parse("chance://timer/ringing")).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,0,new Intent(this,AlarmSoundService.class).setAction(SILENCE_ALL),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_alarm)
                .setContentTitle("FW Chance alarm").setContentText("Alarm sounding • stop sound without completing tasks")
                .setContentIntent(open).setCategory(Notification.CATEGORY_ALARM).setOngoing(true)
                .addAction(new Notification.Action.Builder(null,"Silence all",stop).build()).build();
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i==null){stopSelf();return START_NOT_STICKY;}
        if(SILENCE_ALL.equals(i.getAction())){silenceAll();return START_NOT_STICKY;}
        if(!START.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        // Always enter foreground immediately, including for a start invalidated by a quick Silence tap.
        try{if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION,foregroundNotice(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);else startForeground(NOTIFICATION,foregroundNotice());}catch(RuntimeException e){if(!i.getBooleanExtra("test",false))TimerStore.fallbackNotification(this,i.getStringExtra("id"),i.getStringExtra("event"));stopSelf();return START_NOT_STICKY;}
        String id=i.getStringExtra("id"),event=i.getStringExtra("event");boolean test=i.getBooleanExtra("test",false);
        if(id!=null&&event!=null){
            int seconds=i.getIntExtra("seconds",120);Ring next=new Ring(event,AlarmPolicy.deadline(SystemClock.elapsedRealtime(),seconds,test),test);
            if(valid(id,next))ringing.put(id,next);
        }
        refresh();return START_NOT_STICKY;
    }
    private boolean valid(String id,Ring r){
        if(r.test)return true;
        JSONObject t=TimerStore.find(TimerStore.timers(this),id);
        return t!=null&&AlarmPolicy.valid(t.optString("event"),r.event,t.optBoolean("silent"),t.optBoolean("muted"),TimerStore.inHours(t,System.currentTimeMillis())&&(!TimerStore.runExpired(t,System.currentTimeMillis())||TimerStore.needsAttention(t)||t.optBoolean("failureNotice")));
    }
    private final Runnable tick=()->refresh();
    private void refresh(){
        handler.removeCallbacks(tick);
        long now=SystemClock.elapsedRealtime();
        ArrayList<Map.Entry<String,Ring>> expired=new ArrayList<>();
        for(Iterator<Map.Entry<String,Ring>> it=ringing.entrySet().iterator();it.hasNext();){
            Map.Entry<String,Ring> e=it.next();if(!valid(e.getKey(),e.getValue())||now>=e.getValue().until){expired.add(new AbstractMap.SimpleImmutableEntry<>(e));it.remove();}
        }
        for(Map.Entry<String,Ring> e:expired)if(!e.getValue().test)TimerStore.muteEvent(this,e.getKey(),e.getValue().event);
        if(ringing.isEmpty()){releasePlayer();stopVibration();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return;}
        if(player==null){triedFallback=false;play(false);}
        if(!ringing.isEmpty()){startVibration();handler.postDelayed(tick,1000);}
    }
    private void silenceAll(){
        ArrayList<Map.Entry<String,Ring>> active=new ArrayList<>(ringing.entrySet());ringing.clear();
        releasePlayer();stopVibration();stopForeground(STOP_FOREGROUND_REMOVE);
        for(Map.Entry<String,Ring> e:active)if(!e.getValue().test)TimerStore.muteEvent(this,e.getKey(),e.getValue().event);
        handler.removeCallbacks(tick);stopSelf();
    }
    private void play(boolean fallback){
        try{
            triedFallback=fallback;MediaPlayer p=new MediaPlayer();player=p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
            if(fallback){try(android.content.res.AssetFileDescriptor afd=getResources().openRawResourceFd(R.raw.alarm_fallback)){p.setDataSource(afd.getFileDescriptor(),afd.getStartOffset(),afd.getLength());}}
            else{Uri tone=RingtoneManager.getActualDefaultRingtoneUri(this,RingtoneManager.TYPE_ALARM);if(tone==null)throw new IllegalStateException("No system alarm tone");p.setDataSource(this,tone);}
            p.setLooping(true);p.setOnPreparedListener(m->{if(player==m&&!ringing.isEmpty())try{m.start();}catch(RuntimeException e){audioFailed();}});
            p.setOnErrorListener((m,what,extra)->{if(player==m)audioFailed();return true;});p.prepareAsync();
        }catch(Exception e){audioFailed();}
    }
    private void audioFailed(){
        releasePlayer();if(!triedFallback&&!ringing.isEmpty()){play(true);return;}
        // If audio is unavailable, fall back to the standard audible alert once.
        ArrayList<Map.Entry<String,Ring>> active=new ArrayList<>(ringing.entrySet());ringing.clear();
        for(Map.Entry<String,Ring> e:active)if(!e.getValue().test)TimerStore.fallbackNotification(this,e.getKey(),e.getValue().event);
        handler.removeCallbacks(tick);stopVibration();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    private void startVibration(){
        if(vibrator!=null||!TimerStore.prefs(this).getBoolean("ring.vibrate",true))return;
        try{Vibrator v=Build.VERSION.SDK_INT>=31?getSystemService(VibratorManager.class).getDefaultVibrator():getSystemService(Vibrator.class);
            if(v!=null&&v.hasVibrator()){v.vibrate(VibrationEffect.createWaveform(new long[]{0,350,350,350,1050},0),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());vibrator=v;}}
        catch(RuntimeException ignored){}
    }
    private void stopVibration(){Vibrator v=vibrator;vibrator=null;if(v!=null)try{v.cancel();}catch(RuntimeException ignored){}}
    private void releasePlayer(){MediaPlayer p=player;player=null;if(p!=null){try{p.release();}catch(RuntimeException ignored){}}}
    @Override public void onDestroy(){handler.removeCallbacks(tick);releasePlayer();stopVibration();ringing.clear();if(instance==this)instance=null;super.onDestroy();}
}
