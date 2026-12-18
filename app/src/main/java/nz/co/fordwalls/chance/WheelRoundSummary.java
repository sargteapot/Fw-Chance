package nz.co.fordwalls.chance;

import java.util.*;
import org.json.*;

/** Round presentation is separate from the detailed per-spin audit history. */
final class WheelRoundSummary {
    static boolean add(String id){return id.endsWith(":add");}
    static boolean remove(String id){return id.endsWith(":remove");}
    static boolean linked(String id){return add(id)||remove(id);}
    static List<String> names(JSONObject timer){
        ArrayList<String> out=new ArrayList<>();JSONArray saved=timer.optJSONArray("spinNames");
        if(saved!=null){for(int i=0;i<saved.length();i++){String value=saved.optString(i);if(!value.isEmpty())out.add(value);}return out;}
        // Upgrade an unfinished pre-build-17 round without losing its completed spins.
        String id=timer.optString("pendingWheel"),prefix=add(id)?"Added: ":"Removed: ";
        for(String line:timer.optString("spinResults").split("\n")){
            if(linked(id)){if(line.startsWith(prefix))out.add(line.substring(prefix.length()));}
            else if(!line.isEmpty())out.add(line);
        }
        return out;
    }
    static void record(JSONObject timer,WheelStore.Spin spin){
        List<String> names=names(timer);names.add(spin.options.names.get(spin.winner));
        JSONArray saved=new JSONArray();for(String name:names)saved.put(name);
        TimerStore.put(timer,"spinNames",saved);
    }
    static String items(List<String> names){
        Map<String,Integer> counts=new LinkedHashMap<>();for(String name:names)counts.put(name,counts.getOrDefault(name,0)+1);
        ArrayList<String> rows=new ArrayList<>();for(Map.Entry<String,Integer> entry:counts.entrySet())rows.add(entry.getKey()+(entry.getValue()>1?" × "+entry.getValue():""));
        return String.join("\n",rows);
    }
    static String total(String id,int count){return (add(id)?"Total added: ":remove(id)?"Total removed: ":"Total: ")+count;}
    static String progress(JSONObject timer){
        List<String> names=names(timer);return names.isEmpty()?"Ready":items(names)+"\n\n"+total(timer.optString("pendingWheel"),names.size());
    }
    static String finish(JSONObject timer,JSONArray records){
        List<String> names=names(timer);String id=timer.optString("pendingWheel");
        String footer=total(id,names.size());
        WheelStore.Choice choice=WheelStore.choice(records,id);
        if(choice!=null&&choice.linked)footer+="\n"+WheelModel.stockSummary(WheelStore.items(choice.record));
        return timer.optString("wheelName")+"\n"+items(names)+"\n\n"+footer;
    }
}
