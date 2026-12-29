package nz.co.fordwalls.chance;

import android.content.Context;
import org.json.*;
import java.util.*;

/** A saved, ordered set of conditional wheel stages. A run snapshots its definition but uses live stock. */
final class WheelSequence {
    static final String KEY="saved.sequences", SESSION="sequence.session";
    static final int MAX_STAGES=20, MAX_CHOICES=20, MAX_RULES=12;
    static JSONObject obj(Object... pairs){JSONObject o=new JSONObject();for(int i=0;i<pairs.length;i+=2)TimerStore.put(o,(String)pairs[i],pairs[i+1]);return o;}
    static JSONObject copy(JSONObject o){try{return new JSONObject(o.toString());}catch(JSONException e){throw new IllegalStateException(e);}}
    static JSONArray arr(JSONObject o,String k){JSONArray a=o==null?null:o.optJSONArray(k);return a==null?new JSONArray():a;}
    static List<JSONObject> rows(JSONArray a){List<JSONObject> out=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)out.add(o);}return out;}
    static JSONArray json(List<JSONObject> rows){JSONArray a=new JSONArray();for(JSONObject o:rows)a.put(o);return a;}
    static JSONArray read(Context c){return TimerStore.array(TimerStore.prefs(c).getString(KEY,"[]"));}
    static JSONObject find(JSONArray records,String id){return WheelStore.find(records,id);}
    static JSONObject definition(Context c,String id){return find(read(c),id);}
    static JSONObject stage(){return obj("id",UUID.randomUUID().toString(),"name","","all",false,"choices",new JSONArray());}
    static String stageName(JSONObject stage,int index){String n=stage.optString("name").trim();return n.isEmpty()?"Stage "+(index+1):n;}
    static boolean enabled(JSONObject t){return !t.optString("sequenceId").isEmpty();}
    static String title(JSONObject t){JSONObject cfg=t.optJSONObject("sequenceConfig");return cfg==null?"Deleted sequence":cfg.optString("name");}
    static void validate(JSONObject cfg,JSONArray wheels){
        if(cfg.optString("name").trim().isEmpty())throw new IllegalArgumentException("Enter a sequence name");
        List<JSONObject> stages=rows(arr(cfg,"stages"));if(stages.isEmpty()||stages.size()>MAX_STAGES)throw new IllegalArgumentException("Add 1–20 stages");
        Set<String> earlier=new HashSet<>(),targets=new HashSet<>();for(WheelStore.AlarmTarget target:WheelStore.alarmTargets(wheels))targets.add(target.id);
        int total=0;
        for(int i=0;i<stages.size();i++){
            JSONObject stage=stages.get(i);String name=stageName(stage,i),id=stage.optString("id");
            if(id.isEmpty()||earlier.contains(id))throw new IllegalArgumentException("Duplicate stage");
            List<JSONObject> choices=rows(arr(stage,"choices"));
            if(choices.isEmpty()||choices.size()>MAX_CHOICES)throw new IllegalArgumentException(name+": add 1–20 wheels");
            total+=choices.size();if(total>100)throw new IllegalArgumentException("Maximum 100 wheel entries in a sequence");
            for(JSONObject choice:choices){
                if(!targets.contains(choice.optString("target")))throw new IllegalArgumentException(name+": choose an existing saved wheel");
                int min=choice.optInt("min"),max=choice.optInt("max");
                if(min<1||max<min||max>WheelModel.MAX)throw new IllegalArgumentException(name+": invalid spin range");
                List<JSONObject> rules=rows(arr(choice,"rules"));if(rules.size()>MAX_RULES)throw new IllegalArgumentException("Maximum 12 conditions per wheel");
                for(JSONObject rule:rules){
                    String kind=rule.optString("kind"),source=rule.optString("source");
                    if("result".equals(kind)){
                        if(!earlier.contains(source)||rule.optString("value").trim().isEmpty())throw new IllegalArgumentException(name+": result condition must reference an earlier stage and a result");
                    }else if("stock".equals(kind)){
                        JSONObject collection=WheelStore.find(wheels,rule.optString("collection"));
                        if(collection==null||!collection.optBoolean("collection")||rule.optString("item").trim().isEmpty())throw new IllegalArgumentException(name+": choose a linked collection and item");
                        if(rule.optString("item").contains("{result}")&&!earlier.contains(source))throw new IllegalArgumentException(name+": stock placeholder needs an earlier stage");
                    }else throw new IllegalArgumentException("Unknown condition");
                }
            }
            earlier.add(id);
        }
    }
    static void saveDefinition(Context c,JSONObject cfg){
        JSONArray wheels=WheelStore.read(c);validate(cfg,wheels);
        List<JSONObject> all=rows(read(c));String id=cfg.optString("id");int pos=-1;
        for(int i=0;i<all.size();i++){JSONObject o=all.get(i);if(o.optString("id").equals(id))pos=i;else if(o.optString("name").equalsIgnoreCase(cfg.optString("name")))throw new IllegalArgumentException("That sequence name is already used");}
        if(pos>=0)all.set(pos,cfg);else{if(all.size()>=100)throw new IllegalArgumentException("Maximum 100 sequences");all.add(cfg);}
        persistDefinitions(c,all,id,cfg,wheels);
    }
    static void delete(Context c,String id){List<JSONObject> all=rows(read(c));all.removeIf(o->id.equals(o.optString("id")));persistDefinitions(c,all,id,null,WheelStore.read(c));}
    private static void persistDefinitions(Context c,List<JSONObject> all,String id,JSONObject cfg,JSONArray wheels){
        List<JSONObject> timers=TimerStore.timers(c);
        for(JSONObject t:timers)if(id.equals(t.optString("sequenceId"))){if(cfg==null)t.remove("sequenceConfig");else TimerStore.put(t,"sequenceConfig",cfg);}
        if(!TimerStore.prefs(c).edit().putString(KEY,json(all).toString()).putString("timers",json(timers).toString()).commit())throw new IllegalStateException("Could not save sequence");
        TimerStore.reconcileWheelStops(c,wheels);
    }
    static boolean finiteExhausted(JSONObject cfg,JSONArray wheels){
        for(JSONObject stage:rows(arr(cfg,"stages")))for(JSONObject candidate:rows(arr(stage,"choices"))){
            String id=candidate.optString("target");
            // Linked stock can become eligible again, even if temporarily empty.
            for(WheelStore.AlarmTarget target:WheelStore.alarmTargets(wheels))if(id.equals(target.id)){
                WheelStore.Choice w=WheelStore.choice(wheels,id);
                if(w==null||w.linked||!w.removeWinner()||w.options().ready())return false;
            }
        }
        return true;
    }
    static boolean quotaCanDraw(JSONObject cfg,long remaining,boolean partial){
        if(remaining<=0)return false;
        for(JSONObject stage:rows(arr(cfg,"stages")))for(JSONObject c:rows(arr(stage,"choices")))if(partial||remaining>=c.optInt("min",1))return true;
        return false;
    }
    static long quota(JSONObject t){return t.optBoolean("quota")?Math.max(0,t.optLong("quotaMax")-t.optLong("quotaUsed")):Long.MAX_VALUE;}
    static boolean partial(JSONObject t){return !t.optBoolean("quota")||t.optBoolean("quotaPartial",true);}
    static List<String> results(JSONObject run,String stageId){
        List<String> out=new ArrayList<>();
        for(JSONObject row:rows(arr(run,"results")))if(stageId.equals(row.optString("stage")))for(int i=0;i<arr(row,"labels").length();i++)out.add(arr(row,"labels").optString(i));
        return out;
    }
    static boolean matches(JSONObject rule,JSONObject run,JSONArray wheels){
        String kind=rule.optString("kind"),source=rule.optString("source");
        if("result".equals(kind)){for(String value:results(run,source))if(value.trim().equalsIgnoreCase(rule.optString("value").trim()))return true;return false;}
        if(!"stock".equals(kind))return false;
        JSONObject record=WheelStore.find(wheels,rule.optString("collection"));if(record==null||!record.optBoolean("collection"))return false;
        String item=rule.optString("item");List<String> wanted=new ArrayList<>();
        if(item.contains("{result}"))for(String value:results(run,source))wanted.add(item.replace("{result}",value));else wanted.add(item);
        for(WheelModel.Item i:WheelStore.items(record))for(String name:wanted)if(i.name.equalsIgnoreCase(name.trim())&&i.available(!rule.optBoolean("owned"))>0)return true;
        return false;
    }
    static boolean rulesMatch(JSONObject c,JSONObject run,JSONArray wheels){for(JSONObject r:rows(arr(c,"rules")))if(!matches(r,run,wheels))return false;return true;}
    static List<WheelStore.Choice> directions(JSONObject c,JSONObject run,JSONArray wheels,long quota,boolean partial){
        List<WheelStore.Choice> out=new ArrayList<>();if(quota<=0||!rulesMatch(c,run,wheels))return out;
        for(List<WheelStore.Choice> group:WheelStore.alarmGroups(wheels,new JSONArray().put(c.optString("target"))))for(WheelStore.Choice w:group)if(w.availableSpins()>0&&(partial||quota>=Math.min(c.optInt("min",1),w.availableSpins())))out.add(w);
        return out;
    }
    static JSONObject begin(JSONObject cfg,JSONArray wheels,long quota,boolean partial,Random rng){
        JSONObject def=cfg==null?obj("name","Deleted sequence","stages",new JSONArray()):copy(cfg);
        JSONObject run=obj("session",UUID.randomUUID().toString(),"name",def.optString("name"),"sequenceId",def.optString("id"),"stages",arr(def,"stages"),"stageIndex",-1,"queue",new JSONArray(),"queueIndex",0,"results",new JSONArray(),"total",0,"done",false);
        advance(run,wheels,quota,partial,rng);return run;
    }
    static JSONObject currentStage(JSONObject run){return arr(run,"stages").optJSONObject(run.optInt("stageIndex",-1));}
    static String position(JSONObject run){
        JSONObject s=currentStage(run);return s==null?"Sequence complete":stageName(s,run.optInt("stageIndex"))+" • "+(run.optInt("stageIndex")+1)+" of "+arr(run,"stages").length();
    }
    static void append(JSONObject run,JSONObject stage,String wheel,JSONArray labels,String status){
        arr(run,"results").put(obj("stage",stage.optString("id"),"name",stageName(stage,run.optInt("stageIndex")),"wheel",wheel,"labels",labels,"status",status));
    }
    static void clearCurrent(JSONObject run){run.remove("current");TimerStore.put(run,"pendingWheel","");TimerStore.put(run,"spinsLeft",0);TimerStore.put(run,"spinNames",new JSONArray());}
    static void finishCurrent(JSONObject run,String status){
        if(run.optJSONObject("current")==null)return;
        append(run,currentStage(run),run.optString("wheelName"),arr(run,"spinNames"),status);clearCurrent(run);
    }
    static void advance(JSONObject run,JSONArray wheels,long quota,boolean partial,Random rng){
        while(true){
            if(quota<=0){TimerStore.put(run,"done",true);TimerStore.put(run,"endReason","Spin quota reached");clearCurrent(run);return;}
            JSONArray queue=arr(run,"queue");int qi=run.optInt("queueIndex");
            if(qi<queue.length()){
                JSONObject c=queue.optJSONObject(qi);TimerStore.put(run,"queueIndex",qi+1);
                List<WheelStore.Choice> eligible=directions(c,run,wheels,quota,partial);
                if(eligible.isEmpty()){append(run,currentStage(run),c.optString("label"),new JSONArray(),"No longer eligible");continue;}
                WheelStore.Choice w=WheelModel.choose(eligible,rng);
                int count=WheelModel.roundCount(c.optInt("min",1),c.optInt("max",1),w.availableSpins(),quota,partial,rng);
                TimerStore.put(run,"current",c);TimerStore.put(run,"pendingWheel",w.id);TimerStore.put(run,"wheelName",w.name);TimerStore.put(run,"spinsLeft",count);TimerStore.put(run,"spinNames",new JSONArray());return;
            }
            int next=run.optInt("stageIndex",-1)+1;JSONArray stages=arr(run,"stages");
            if(next>=stages.length()){clearCurrent(run);TimerStore.put(run,"done",true);return;}
            TimerStore.put(run,"stageIndex",next);JSONObject s=stages.optJSONObject(next);
            List<JSONObject> unlocked=new ArrayList<>();for(JSONObject c:rows(arr(s,"choices")))if(!directions(c,run,wheels,quota,partial).isEmpty())unlocked.add(c);
            if(unlocked.isEmpty())append(run,s,"",new JSONArray(),"No eligible wheel");
            else if(!s.optBoolean("all"))unlocked=Collections.singletonList(WheelModel.choose(unlocked,rng));
            TimerStore.put(run,"queue",json(unlocked));TimerStore.put(run,"queueIndex",0);
        }
    }
    static boolean canSpin(JSONObject run,JSONArray wheels,long quota){
        JSONObject c=run.optJSONObject("current");WheelStore.Choice w=WheelStore.choice(wheels,run.optString("pendingWheel"));
        return !WheelWait.has(run)&&!run.optBoolean("done")&&quota>0&&run.optInt("spinsLeft")>0&&c!=null&&rulesMatch(c,run,wheels)&&w!=null&&w.options().ready();
    }
    static WheelStore.Spin spin(JSONObject run,JSONArray wheels,long quota,boolean partial,Random rng){return spin(run,wheels,quota,partial,rng,System.currentTimeMillis());}
    static WheelStore.Spin spin(JSONObject run,JSONArray wheels,long quota,boolean partial,Random rng,long now){
        if(!canSpin(run,wheels,quota))throw new IllegalArgumentException("This wheel is no longer eligible. Continue to the next wheel.");
        WheelStore.Choice w=WheelStore.choice(wheels,run.optString("pendingWheel"));WheelStore.Spin spin=WheelStore.spin(w,rng);
        WheelRoundSummary.record(run,spin);TimerStore.put(run,"total",run.optInt("total")+1);int left=spin.remaining(run.optInt("spinsLeft"));TimerStore.put(run,"spinsLeft",left);
        long remaining=quota==Long.MAX_VALUE?quota:quota-1;
        WheelWait.arm(run,spin,now);if(WheelWait.has(run))return spin;
        if(left==0||!canSpin(run,wheels,remaining)){finishCurrent(run,left==0?"":"Stock or quota limit");advance(run,wheels,remaining,partial,rng);}
        return spin;
    }
    static boolean resumeWait(JSONObject run,JSONArray wheels,long quota,boolean partial,Random rng,long now){
        if(!WheelWait.has(run)||WheelWait.active(run,now))return false;
        WheelWait.clear(run);int left=run.optInt("spinsLeft");
        if(left==0||!canSpin(run,wheels,quota)){finishCurrent(run,left==0?"":"Stock or quota limit");advance(run,wheels,quota,partial,rng);}
        return true;
    }
    static void requireReady(JSONObject run){if(WheelWait.has(run))throw new IllegalArgumentException("Wait for the wheel timer to finish");}
    static void skip(JSONObject run,JSONArray wheels,long quota,boolean partial,Random rng){requireReady(run);finishCurrent(run,"Skipped");advance(run,wheels,quota,partial,rng);}
    static void finish(JSONObject run){requireReady(run);finishCurrent(run,"Finished early");TimerStore.put(run,"done",true);clearCurrent(run);}
    static String summary(JSONObject run){
        StringBuilder b=new StringBuilder(run.optString("name"));
        for(JSONObject entry:rows(arr(run,"results"))){
            List<String> labels=new ArrayList<>();JSONArray a=arr(entry,"labels");for(int i=0;i<a.length();i++)labels.add(a.optString(i));
            b.append("\n\n").append(entry.optString("name"));if(!entry.optString("wheel").isEmpty())b.append(" — ").append(entry.optString("wheel"));
            if(!labels.isEmpty())b.append("\n").append(WheelRoundSummary.items(labels));if(!entry.optString("status").isEmpty())b.append("\n").append(entry.optString("status"));
        }
        if(!run.optBoolean("done")&&!WheelRoundSummary.names(run).isEmpty())b.append("\n\n").append(run.optString("wheelName")).append("\n").append(WheelRoundSummary.items(WheelRoundSummary.names(run)));
        if(!run.optString("endReason").isEmpty())b.append("\n\n").append(run.optString("endReason"));
        return b.append("\n\nTotal: ").append(run.optInt("total")).append(" spins").toString();
    }
    static JSONObject manual(Context c){try{return new JSONObject(TimerStore.prefs(c).getString(SESSION,""));}catch(JSONException e){return null;}}
    static void saveManual(Context c,JSONObject run,JSONArray records){
        if(!TimerStore.prefs(c).edit().putString(SESSION,run.toString()).putString(WheelStore.KEY,records.toString()).commit())throw new IllegalStateException("Could not save sequence");
        TimerStore.reconcileWheelStops(c,records);WheelWait.schedule(c);
    }
}
