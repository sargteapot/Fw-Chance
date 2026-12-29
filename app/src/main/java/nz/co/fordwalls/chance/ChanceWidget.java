package nz.co.fordwalls.chance;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import org.json.*;

public class ChanceWidget extends AppWidgetProvider {
    static final String PIN="nz.co.fordwalls.chance.PIN_WIDGET",TARGET="shortcut.target",LABEL="shortcut.label";
    static String key(int id){return "home.widget."+id;}
    static JSONArray timers(Context c){JSONArray a=new JSONArray();for(JSONObject t:TimerStore.timers(c))a.put(t);return a;}
    static boolean supported(Context c){return AppWidgetManager.getInstance(c)!=null;}
    static boolean ours(Context c,int id){AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return false;AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);return info!=null&&new ComponentName(c,ChanceWidget.class).equals(info.provider);}
    static JSONObject config(Context c,int id){try{return new JSONObject(TimerStore.prefs(c).getString(key(id),"{}"));}catch(JSONException e){return new JSONObject();}}
    static void save(Context c,int id,ShortcutTarget target,String name){
        if(!ours(c,id))throw new IllegalArgumentException("This widget is no longer available");
        JSONObject cfg=WheelSequence.obj("target",target.json(),"label",name.trim());
        if(!TimerStore.prefs(c).edit().putString(key(id),cfg.toString()).commit())throw new IllegalStateException("Could not save widget");
        update(c,id);
    }
    static Intent setup(Context c,int id){return new Intent(c,WidgetConfigureActivity.class).setData(Uri.parse("chance://widget-config/"+id)).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);}
    static Intent open(Context c,int id,ShortcutTarget target){return new Intent(c,MainActivity.class).setAction(Intent.ACTION_VIEW).setData(Uri.parse("chance://shortcut/"+id)).putExtra(TARGET,target.json().toString()).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);}
    static void update(Context c,int id){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return;
        JSONObject cfg=config(c,id);ShortcutTarget target=null;try{target=ShortcutTarget.parse(cfg.optJSONObject("target"));}catch(IllegalArgumentException ignored){}
        JSONArray wheels=WheelStore.read(c),sequences=WheelSequence.read(c),timers=timers(c);boolean ready=target!=null&&target.available(wheels,sequences,timers);
        RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.chance_shortcut_widget);
        String title=target==null?"FW Chance":ShortcutTarget.widgetTitle(cfg.optString("label"),target,wheels,sequences,timers);
        String detail=target==null?"Tap to choose":ready?target.category():"Removed • tap to change";
        views.setTextViewText(R.id.widget_title,title);views.setTextViewText(R.id.widget_detail,detail);views.setContentDescription(R.id.widget_root,title+" • "+detail);
        Intent launch=ready?open(c,id,target):setup(c,id);int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        views.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,id,launch,flags));
        views.setOnClickPendingIntent(R.id.widget_configure,PendingIntent.getActivity(c,id,setup(c,id),flags));
        manager.updateAppWidget(id,views);
    }
    static void updateAll(Context c){AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return;for(int id:manager.getAppWidgetIds(new ComponentName(c,ChanceWidget.class)))update(c,id);}
    static boolean canPin(Context c){AppWidgetManager manager=AppWidgetManager.getInstance(c);try{return manager!=null&&manager.isRequestPinAppWidgetSupported();}catch(IllegalStateException|SecurityException e){return false;}}
    static boolean requestPin(Activity activity,ShortcutTarget target,String label){
        AppWidgetManager manager=AppWidgetManager.getInstance(activity);if(!canPin(activity))return false;
        Intent callback=new Intent(activity,ChanceWidget.class).setAction(PIN).setData(Uri.parse("chance://widget-pin/"+java.util.UUID.randomUUID())).putExtra(TARGET,target.json().toString()).putExtra(LABEL,label);
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
        PendingIntent success=PendingIntent.getBroadcast(activity,0,callback,flags);
        return manager.requestPinAppWidget(new ComponentName(activity,ChanceWidget.class),new Bundle(),success);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,id);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){update(c,id);}
    @Override public void onDeleted(Context c,int[] ids){android.content.SharedPreferences.Editor editor=TimerStore.prefs(c).edit();for(int id:ids)editor.remove(key(id));editor.apply();}
    @Override public void onRestored(Context c,int[] oldIds,int[] newIds){
        java.util.Map<Integer,String> restored=new java.util.LinkedHashMap<>();
        for(int i=0;i<Math.min(oldIds.length,newIds.length);i++){String saved=TimerStore.prefs(c).getString(key(oldIds[i]),null);if(saved!=null)restored.put(newIds[i],saved);}
        android.content.SharedPreferences.Editor editor=TimerStore.prefs(c).edit();for(int oldId:oldIds)editor.remove(key(oldId));for(java.util.Map.Entry<Integer,String> entry:restored.entrySet())editor.putString(key(entry.getKey()),entry.getValue());
        editor.commit();onUpdate(c,AppWidgetManager.getInstance(c),newIds);
    }
    @Override public void onReceive(Context c,Intent intent){
        if(PIN.equals(intent.getAction())){
            int id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
            if(ours(c,id))try{save(c,id,ShortcutTarget.parse(intent.getStringExtra(TARGET)),intent.getStringExtra(LABEL)==null?"":intent.getStringExtra(LABEL));}catch(IllegalArgumentException|IllegalStateException ignored){}
        }else if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())||Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()))updateAll(c);
        else super.onReceive(c,intent);
    }
}
