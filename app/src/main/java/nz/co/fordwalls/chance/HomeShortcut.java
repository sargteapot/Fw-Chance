package nz.co.fordwalls.chance;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Icon;
import android.net.Uri;

/** A launcher icon is a separate, clearly labelled option when direct widget pinning is unavailable. */
final class HomeShortcut {
    static boolean canPin(Context c){
        ShortcutManager manager=c.getSystemService(ShortcutManager.class);
        try{return manager!=null&&manager.isRequestPinShortcutSupported();}catch(IllegalStateException|SecurityException e){return false;}
    }
    static boolean request(Activity activity,ShortcutTarget target,String customName){
        if(!canPin(activity))return false;
        ShortcutManager manager=activity.getSystemService(ShortcutManager.class);
        String id="chance-"+java.util.UUID.randomUUID();
        String name=ShortcutTarget.widgetTitle(customName,target,WheelStore.read(activity),WheelSequence.read(activity),ChanceWidget.timers(activity));
        if(name.length()>60)name=name.substring(0,60);
        Intent open=new Intent(activity,MainActivity.class).setAction(Intent.ACTION_VIEW)
            .setData(new Uri.Builder().scheme("chance").authority("shortcut").appendPath("icon").appendPath(id).build())
            .putExtra(ChanceWidget.TARGET,target.json().toString())
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        ShortcutInfo info=new ShortcutInfo.Builder(activity,id).setShortLabel(name).setLongLabel(name)
            .setIcon(Icon.createWithResource(activity,R.drawable.chance_icon))
            .setActivity(new ComponentName(activity,MainActivity.class)).setIntent(open).build();
        // true means a request was sent; the launcher still asks the user to confirm placement.
        return manager.requestPinShortcut(info,null);
    }
}
