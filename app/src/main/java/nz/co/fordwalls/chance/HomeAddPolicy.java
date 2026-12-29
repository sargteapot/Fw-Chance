package nz.co.fordwalls.chance;

import org.json.*;

/** Home-screen capability decisions are independent of saved destination data. */
final class HomeAddPolicy {
    static final String WIDGET="widget",SHORTCUT="shortcut",MANUAL="manual";
    static final String PENDING="home.widget.pending";
    static final long PENDING_LIFETIME_MS=15*60*1000;
    static String choose(String preferred,boolean widgetPin,boolean shortcutPin){
        if(WIDGET.equals(preferred)&&widgetPin)return WIDGET;
        if(SHORTCUT.equals(preferred)&&shortcutPin)return SHORTCUT;
        return widgetPin?WIDGET:shortcutPin?SHORTCUT:MANUAL;
    }
    static JSONObject pending(ShortcutTarget target,String label,long now){return WheelSequence.obj("target",target.json(),"label",label==null?"":label.trim(),"createdAt",now);}
    static ShortcutTarget pendingTarget(JSONObject pending,long now){
        if(pending==null||!pending.has("createdAt"))return null;
        long age=now-pending.optLong("createdAt");if(age<0||age>PENDING_LIFETIME_MS)return null;
        try{return ShortcutTarget.parse(pending.optJSONObject("target"));}catch(IllegalArgumentException e){return null;}
    }
}
