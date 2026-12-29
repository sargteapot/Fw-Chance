package nz.co.fordwalls.chance;

import android.content.Context;
import org.json.*;
import java.util.*;

/** Saved normal wheels and paired finite inventories. Both halves share one record. */
final class WheelStore {
    static final String KEY="saved.wheels";
    static final class Choice {
        final JSONObject record; final String id,name; final boolean linked,add;
        Choice(JSONObject r,boolean add){
            record=r;linked=r.optBoolean("collection");this.add=add;
            id=r.optString("id")+(linked?(add?":add":":remove"):"");
            name=r.optString("name")+(linked?(add?" — Add":" — Remove"):"");
        }
        boolean returnToStock(){return record.optBoolean("returnToStock",true);}
        boolean removeWinner(){return !linked&&record.optBoolean("removeWinner");}
        Set<Integer> removed(){return WheelModel.decodeRemoved(record.optString("removed"));}
        long availableSpins(){if(!linked)return removeWinner()?options().names.size():WheelModel.MAX;long n=0;for(WheelModel.Item i:items(record))n+=i.available(add);return n;}
        WheelModel.Options options(){
            try{return linked?WheelModel.collection(items(record),add,returnToStock()):WheelModel.regular(record.optString("entries"),removed());}
            catch(IllegalArgumentException e){return new WheelModel.Options();}
        }
    }
    static JSONArray read(Context c){return TimerStore.array(TimerStore.prefs(c).getString(KEY,"[]"));}
    static void save(Context c,JSONArray records){
        if(!TimerStore.prefs(c).edit().putString(KEY,records.toString()).commit())throw new IllegalStateException("Could not save wheels");
        TimerStore.reconcileWheelStops(c,records);
    }
    static JSONObject find(JSONArray records,String id){
        for(int i=0;i<records.length();i++){JSONObject r=records.optJSONObject(i);if(r!=null&&r.optString("id").equals(id))return r;}return null;
    }
    static List<Choice> choices(JSONArray records){
        List<Choice> out=new ArrayList<>();for(int i=0;i<records.length();i++){JSONObject r=records.optJSONObject(i);if(r==null)continue;
            out.add(new Choice(r,true));if(r.optBoolean("collection"))out.add(new Choice(r,false));}return out;
    }
    static Choice choice(JSONArray records,String id){for(Choice w:choices(records))if(w.id.equals(id))return w;return null;}
    static Set<String> selectedIds(JSONArray configured){
        Set<String> ids=new HashSet<>();if(configured!=null)for(int i=0;i<configured.length();i++)ids.add(configured.optString(i));return ids;
    }
    /** A timer can pin one named wheel or one paired collection/direction, even when empty. */
    static final class AlarmTarget {
        final String id,label;
        AlarmTarget(String id,String label){this.id=id;this.label=label;}
    }
    static List<AlarmTarget> alarmTargets(JSONArray records){
        List<AlarmTarget> out=new ArrayList<>();
        for(int i=0;i<records.length();i++){
            JSONObject r=records.optJSONObject(i);if(r==null)continue;
            String id=r.optString("id"),name=r.optString("name");
            if(r.optBoolean("collection")){
                out.add(new AlarmTarget(WheelAlarmChoice.id(id,WheelAlarmChoice.ADD),name+" — Add only"));
                out.add(new AlarmTarget(WheelAlarmChoice.id(id,WheelAlarmChoice.REMOVE),name+" — Remove only"));
                out.add(new AlarmTarget(WheelAlarmChoice.id(id,WheelAlarmChoice.BOTH),name+" — Random Add / Remove"));
            }else out.add(new AlarmTarget(id,name));
        }
        return out;
    }
    /** Preselect an existing timer's sole logical target, including a legacy paired selection. */
    static String singleTargetId(JSONArray records,JSONArray configured){
        Set<String> ids=selectedIds(configured);String single="";
        for(int i=0;i<records.length();i++){
            JSONObject r=records.optJSONObject(i);if(r==null)continue;
            String base=r.optString("id"),id=r.optBoolean("collection")?WheelAlarmChoice.id(base,WheelAlarmChoice.mode(base,ids)):ids.contains(base)?base:"";
            if(!id.isEmpty()){if(!single.isEmpty())return "";single=id;}
        }
        return single;
    }
    static JSONArray specificSelection(JSONArray records,String id){
        for(AlarmTarget target:alarmTargets(records))if(target.id.equals(id))return new JSONArray().put(id);
        throw new IllegalArgumentException("Choose a specific saved wheel");
    }
    static Choice ready(Choice w){return w.options().ready()?w:null;}
    static List<List<Choice>> alarmGroups(JSONArray records,JSONArray configured){
        Set<String> ids=selectedIds(configured);List<List<Choice>> groups=new ArrayList<>();
        for(int i=0;i<records.length();i++){JSONObject r=records.optJSONObject(i);if(r==null)continue;String id=r.optString("id");
            if(r.optBoolean("collection")){
                int mode=WheelAlarmChoice.mode(id,ids);if(mode==WheelAlarmChoice.OFF)continue;
                List<Choice> directions=WheelAlarmChoice.eligibleDirections(mode,ready(new Choice(r,true)),ready(new Choice(r,false)));
                if(!directions.isEmpty())groups.add(directions);
            }else if(ids.contains(id)){
                Choice w=ready(new Choice(r,true));if(w!=null)groups.add(Collections.singletonList(w));
            }
        }return groups;
    }
    /** Only permanently depleting regular wheels can auto-stop a timer. Linked inventory can refill. */
    static boolean allSelectedFiniteExhausted(JSONArray records,JSONArray configured){
        Set<String> ids=selectedIds(configured);if(ids.isEmpty())return false;
        for(String id:ids){
            JSONObject r=find(records,id);
            if(r==null||r.optBoolean("collection")||!r.optBoolean("removeWinner"))return false;
            if(new Choice(r,true).options().ready())return false;
        }
        return true;
    }
    static Choice chooseAlarm(JSONArray records,JSONArray configured,Random rng){return WheelAlarmChoice.choose(alarmGroups(records,configured),rng);}
    static List<String> selectionLabels(JSONArray records,JSONArray configured){
        Set<String> ids=selectedIds(configured);List<String> labels=new ArrayList<>();
        for(int i=0;i<records.length();i++){JSONObject r=records.optJSONObject(i);if(r==null)continue;String id=r.optString("id");
            if(r.optBoolean("collection")){int mode=WheelAlarmChoice.mode(id,ids);if(mode!=WheelAlarmChoice.OFF)labels.add(r.optString("name")+" — "+WheelAlarmChoice.label(mode));}
            else if(ids.contains(id))labels.add(r.optString("name"));
        }return labels;
    }
    static String selectionSummary(JSONArray records,JSONArray configured){
        List<String> labels=selectionLabels(records,configured);if(labels.isEmpty())return "No saved wheels selected";
        return String.join("; ",labels.subList(0,Math.min(labels.size(),3)))+(labels.size()>3?" • +"+(labels.size()-3)+" more":"");
    }
    static ArrayList<WheelModel.Item> items(JSONObject r){
        ArrayList<WheelModel.Item> out=new ArrayList<>();JSONArray a=r.optJSONArray("items");if(a==null)return out;
        for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item!=null)out.add(new WheelModel.Item(item.optString("name"),item.optLong("total"),item.optLong("owned"),item.optLong("used",0)));}return out;
    }
    static JSONArray itemsJson(List<WheelModel.Item> items){
        JSONArray a=new JSONArray();for(WheelModel.Item item:items){JSONObject o=new JSONObject();TimerStore.put(o,"name",item.name);TimerStore.put(o,"total",item.total);TimerStore.put(o,"owned",item.owned);TimerStore.put(o,"used",item.used);a.put(o);}return a;
    }
    static void upsert(Context c,String id,String name,boolean collection,String entries,List<WheelModel.Item> items){upsert(c,id,name,collection,entries,items,false,Collections.emptySet());}
    static void upsert(Context c,String id,String name,boolean collection,String entries,List<WheelModel.Item> items,boolean removeWinner,Set<Integer> removed){
        upsert(c,id,name,collection,entries,items,removeWinner,removed,null,null);
    }
    static void upsertCollection(Context c,String id,String name,List<WheelModel.Item> items,boolean returnToStock,String originalStock){
        upsert(c,id,name,true,"",items,false,Collections.emptySet(),returnToStock,originalStock);
    }
    static void upsert(Context c,String id,String name,boolean collection,String entries,List<WheelModel.Item> items,boolean removeWinner,Set<Integer> removed,Boolean returnToStock,String originalStock){
        if(name.trim().isEmpty())throw new IllegalArgumentException("Enter a wheel name");
        JSONArray records=read(c);JSONObject r=find(records,id);
        if(originalStock!=null&&(r==null||!itemsJson(items(r)).toString().equals(originalStock)))throw new IllegalArgumentException("Stock changed while editing. Reopen the collection to save against the latest quantities.");
        for(int i=0;i<records.length();i++){JSONObject other=records.optJSONObject(i);if(other!=null&&!other.optString("id").equals(id)&&other.optString("name").equalsIgnoreCase(name))throw new IllegalArgumentException("That name is already used");}
        if(collection){if(items.isEmpty()||items.size()>WheelModel.MAX)throw new IllegalArgumentException("Add 1–100 collection items");Set<String> names=new HashSet<>();for(WheelModel.Item item:items)if(!names.add(item.name.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Combine identical item names into one quantity");}
        else if(!WheelModel.regular(entries).ready())throw new IllegalArgumentException("Give at least one option a positive weight");
        if(r==null){if(records.length()>=100)throw new IllegalArgumentException("Maximum 100 saved wheels or collections");r=new JSONObject();TimerStore.put(r,"id",id);records.put(r);}
        TimerStore.put(r,"name",name);TimerStore.put(r,"collection",collection);
        if(collection){TimerStore.put(r,"items",itemsJson(items));if(returnToStock!=null)TimerStore.put(r,"returnToStock",returnToStock);}else{TimerStore.put(r,"entries",entries);TimerStore.put(r,"removeWinner",removeWinner);TimerStore.put(r,"removed",WheelModel.encodeRemoved(removed));}
        save(c,records);
    }
    static void delete(Context c,String id){JSONArray a=read(c),b=new JSONArray();for(int i=0;i<a.length();i++){JSONObject r=a.optJSONObject(i);if(r!=null&&!r.optString("id").equals(id))b.put(r);}save(c,b);WheelWait.removeSingle(c,id);}
    static final class Spin {
        final String result,label;final WheelModel.Options options;final int winner,respins;final boolean respin,waitHidden;final long waitMs;
        Spin(String result,WheelModel.Options options,int winner){this(result,options,winner,options.names.get(winner));}
        Spin(String result,WheelModel.Options options,int winner,String label){this(result,options,winner,label,Chance.RNG);}
        Spin(String result,WheelModel.Options options,int winner,String label,Random rng){
            this.options=options;this.winner=winner;
            int min=options.respinMin.get(winner),max=options.respinMax.get(winner);
            respins=min==max?min:(int)Chance.integer(min,max,rng);respin=respins>0;
            long lo=options.waitMin.get(winner),hi=options.waitMax.get(winner);
            waitMs=WheelTimerLabel.draw(lo,hi,label,rng);waitHidden=options.waitHidden.get(winner);
            this.label=WheelTimerLabel.render(label,waitMs,waitHidden);
            this.result=WheelTimerLabel.render(result,waitMs,waitHidden)+extraText()+timerText();
        }
        int remaining(int before){return (int)Math.min(Integer.MAX_VALUE,(long)before-1+respins);}
        private String extraText(){return respin?"\nExtra respins: "+respins:"";}
        private String timerText(){return waitMs>0?waitHidden?"\nTimer running • Countdown hidden":"\nTimer: "+WheelWait.duration(waitMs):"";}
        String displayResult(){return label+extraText()+timerText();}
    }
    /** Mutates only the in-memory records; caller persists the wheel and timer together. */
    static Spin spin(Choice w,Random rng){
        WheelModel.Options o=w.options();int winner=o.winner(rng);String name=o.names.get(winner),label=w.linked||o.waitHidden.get(winner)?name:WheelModel.resolveLabel(name,rng),result=label;
        if(w.linked){ArrayList<WheelModel.Item> items=items(w.record);int i=o.indices.get(winner);WheelModel.Item item=items.get(i).move(w.add,w.returnToStock());
            items.set(i,item);TimerStore.put(w.record,"items",itemsJson(items));
            result=(w.add?"Added: ":"Removed: ")+name+"\n"+(!w.add?(w.returnToStock()?"Returned to Add stock\n":"Used up (not returned)\n"):"")+WheelModel.stockText(item);
        }else if(w.removeWinner()){Set<Integer> removed=w.removed();removed.add(o.indices.get(winner));TimerStore.put(w.record,"removed",WheelModel.encodeRemoved(removed));}
        return new Spin(result,o,winner,label,rng);
    }
}
