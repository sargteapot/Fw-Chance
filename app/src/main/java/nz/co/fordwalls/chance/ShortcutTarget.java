package nz.co.fordwalls.chance;

import org.json.*;
import java.util.*;

/** Stable navigation only: opening a target never rolls, changes stock, or starts a run. */
final class ShortcutTarget {
    static final String[] TOOLS={"Home","Number","Dice","Wheel","Saved wheels","Wheel sequences","Sequence run","Picker","Coin","Shuffle","Teams","Colours","Cards","Timers","New timer","History","Task history","Settings","Widgets"};
    final String kind,id,name;final int count,sides;
    ShortcutTarget(String kind,String id,String name){this(kind,id,name,1,6);}
    ShortcutTarget(String kind,String id,String name,int count,int sides){
        if(!Arrays.asList("tool","wheel","sequence","timer","dice").contains(kind)||id==null||id.trim().isEmpty()||id.length()>500)throw new IllegalArgumentException("Choose a valid widget destination");
        if("tool".equals(kind)&&!Arrays.asList(TOOLS).contains(id))throw new IllegalArgumentException("Unknown tool");
        if("dice".equals(kind)&&(count<1||count>100||sides<2||sides>1000000))throw new IllegalArgumentException("Choose one to one hundred dice and two to one million sides");
        this.kind=kind;this.id=id;this.name=name==null||name.trim().isEmpty()?id:name.trim();this.count=count;this.sides=sides;
    }
    static ShortcutTarget dice(int count,int sides){return new ShortcutTarget("dice","dice",count+" × D"+sides,count,sides);}
    static ShortcutTarget tool(String page){return new ShortcutTarget("tool",page,"Sequence run".equals(page)?"Resume sequence":"New timer".equals(page)?"Create timer":page);}
    JSONObject json(){return WheelSequence.obj("kind",kind,"id",id,"name",name,"count",count,"sides",sides);}
    static ShortcutTarget parse(JSONObject o){if(o==null)throw new IllegalArgumentException("Choose a widget destination");return new ShortcutTarget(o.optString("kind"),o.optString("id"),o.optString("name"),o.optInt("count",1),o.optInt("sides",6));}
    static ShortcutTarget parse(String json){if(json==null||json.trim().isEmpty())throw new IllegalArgumentException("Choose a widget destination");try{return parse(new JSONObject(json));}catch(JSONException e){throw new IllegalArgumentException("Invalid widget destination");}}
    String key(){return kind+"\n"+id+("dice".equals(kind)?"\n"+count+"\n"+sides:"");}
    String category(){switch(kind){case "wheel":return "Saved wheel";case "sequence":return "Sequence";case "timer":return "Timer";case "dice":return "Dice preset";default:return "Tool";}}
    static JSONObject find(JSONArray records,String id){return WheelStore.find(records,id);}
    static boolean wheelExists(JSONArray wheels,String id){
        if(WheelStore.choice(wheels,id)!=null)return true;
        JSONObject base=id.endsWith(":both")?find(wheels,id.substring(0,id.length()-5)):null;return base!=null&&base.optBoolean("collection");
    }
    boolean available(JSONArray wheels,JSONArray sequences,JSONArray timers){
        switch(kind){case "wheel":return wheelExists(wheels,id);case "sequence":return find(sequences,id)!=null;case "timer":return find(timers,id)!=null;default:return true;}
    }
    String currentName(JSONArray wheels,JSONArray sequences,JSONArray timers){
        if("wheel".equals(kind)){
            WheelStore.Choice w=WheelStore.choice(wheels,id);if(w!=null)return w.name;
            JSONObject r=id.endsWith(":both")?find(wheels,id.substring(0,id.length()-5)):null;if(r!=null)return r.optString("name")+" — Random Add / Remove";
        }
        JSONObject record="sequence".equals(kind)?find(sequences,id):"timer".equals(kind)?find(timers,id):null;
        return record==null?name:record.optString("name",name);
    }
    static List<ShortcutTarget> choices(JSONArray wheels,JSONArray sequences,JSONArray timers){
        List<ShortcutTarget> out=new ArrayList<>();for(String page:TOOLS)out.add(tool(page));
        for(int sides:new int[]{4,6,8,10,12,20,100})out.add(dice(1,sides));out.add(dice(2,6));
        for(WheelStore.AlarmTarget target:WheelStore.alarmTargets(wheels))out.add(new ShortcutTarget("wheel",target.id,target.label));
        for(JSONObject s:WheelSequence.rows(sequences))out.add(new ShortcutTarget("sequence",s.optString("id"),s.optString("name")));
        for(JSONObject t:WheelSequence.rows(timers))out.add(new ShortcutTarget("timer",t.optString("id"),t.optString("name")));
        return out;
    }
    static String widgetTitle(String customName,ShortcutTarget target,JSONArray wheels,JSONArray sequences,JSONArray timers){return customName==null||customName.trim().isEmpty()?target.currentName(wheels,sequences,timers):customName.trim();}
    static boolean resumeSequence(ShortcutTarget target,JSONObject run){return "sequence".equals(target.kind)&&run!=null&&!run.optBoolean("done")&&target.id.equals(run.optString("sequenceId"));}
}
