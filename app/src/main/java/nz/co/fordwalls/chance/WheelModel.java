package nz.co.fordwalls.chance;

import java.util.*;

/** A finite collection is split among owned, available and consumed units. */
final class WheelModel {
    static final int MAX=100;
    static final String RESPIN_LABEL="Add extra respins";
    /** Explicit action metadata, so an ordinary label never silently becomes a command. */
    static final class Entry {
        final String label;final double weight;final boolean respin,waitHidden;final int respinMin,respinMax;final long waitMinMs,waitMaxMs;
        Entry(String raw){
            String[] p=raw.split("\\|",-1);
            if(p.length>3||p[0].trim().isEmpty())throw new IllegalArgumentException("Enter a label, weight and optional actions");
            label=p[0].trim();weight=p.length>=2?Picker.weight(p[1]):1;
            int min=0,max=0;long waitMin=0,waitMax=0;boolean hidden=false,seenRespin=false,seenWait=false;
            if(p.length==3)for(String token:p[2].trim().split(";",-1)){
                String[] action=token.trim().split(":",-1);
                try{
                    if("respin".equals(action[0])&&!seenRespin&&(action.length==1||action.length==3)){
                        seenRespin=true;min=action.length==1?1:Integer.parseInt(action[1]);max=action.length==1?1:Integer.parseInt(action[2]);
                        if(min<1||max<min||max>MAX)throw new IllegalArgumentException("Choose a respin count from 1 to 100; minimum cannot exceed maximum");
                    }else if("wait".equals(action[0])&&!seenWait&&action.length==4){
                        seenWait=true;waitMin=Long.parseLong(action[1]);waitMax=Long.parseLong(action[2]);
                        if(waitMin<1000||waitMax<waitMin||waitMax>2592000000L||waitMin%1000!=0||waitMax%1000!=0)throw new IllegalArgumentException("Choose a whole-second timer between one second and thirty days");
                        if(!"hidden".equals(action[3])&&!"visible".equals(action[3]))throw new IllegalArgumentException("Choose hidden or visible for the timer");
                        hidden="hidden".equals(action[3]);
                    }else throw new IllegalArgumentException("Invalid or duplicate wheel action");
                }catch(NumberFormatException e){throw new IllegalArgumentException("Enter whole action counts and durations");}
            }
            respin=seenRespin;respinMin=min;respinMax=max;waitMinMs=waitMin;waitMaxMs=waitMax;waitHidden=hidden;
        }
        String respinText(){return "Extra respins: "+respinMin+(respinMin==respinMax?"":"–"+respinMax);}
        String timerText(){return "Timer: "+WheelWait.duration(waitMinMs)+(waitMinMs==waitMaxMs?"":"–"+WheelWait.duration(waitMaxMs))+(waitHidden?" • Countdown hidden":"");}
    }
    static final class Item {
        final String name; final long total,owned,used;
        Item(String name,long total,long owned){this(name,total,owned,0);}
        Item(String name,long total,long owned,long used){
            if(name==null||name.trim().isEmpty()||name.contains("\n")||name.contains("\r"))throw new IllegalArgumentException("Enter an item name");
            if(total<1||total>Picker.MAX_STOCK||owned<0||used<0||used>total||owned>total-used)throw new IllegalArgumentException("Owned plus used copies cannot exceed total supply");
            this.name=name.trim();this.total=total;this.owned=owned;this.used=used;
        }
        long available(boolean add){return add?total-owned-used:owned;}
        Item move(boolean add){return move(add,true);}
        Item move(boolean add,boolean returnToStock){
            if(available(add)==0)throw new IllegalArgumentException("No eligible copies");
            return new Item(name,total,owned+(add?1:-1),used+(!add&&!returnToStock?1:0));
        }
        Item restoreUsed(){return new Item(name,total,owned,0);}
    }
    static String stockText(Item item){
        return item.owned+" owned • "+item.available(true)+" available"+(item.used>0?" • "+item.used+" used":"");
    }
    static String stockSummary(List<Item> items){
        long owned=0,available=0,used=0;for(Item item:items){owned+=item.owned;available+=item.available(true);used+=item.used;}
        return owned+" owned • "+available+" available to add"+(used>0?" • "+used+" used up":"");
    }
    static boolean hasUsed(List<Item> items){for(Item item:items)if(item.used>0)return true;return false;}
    static List<Item> restoreUsed(List<Item> items){List<Item> out=new ArrayList<>();for(Item item:items)out.add(item.restoreUsed());return out;}
    static final class Options {
        final List<String> names=new ArrayList<>();
        final List<Double> weights=new ArrayList<>();
        final List<Integer> indices=new ArrayList<>();
        final List<Integer> respinMin=new ArrayList<>(),respinMax=new ArrayList<>();
        final List<Long> waitMin=new ArrayList<>(),waitMax=new ArrayList<>();
        final List<Boolean> waitHidden=new ArrayList<>();
        final List<String> displayNames=new ArrayList<>();
        final List<Double> displayWeights=new ArrayList<>();
        final List<Boolean> selectable=new ArrayList<>();
        final List<Integer> displayIndices=new ArrayList<>();
        void add(String name,double weight,double displayWeight,int index){add(name,weight,displayWeight,index,0,0,0,0,false);}
        void add(String name,double weight,double displayWeight,int index,int extraMin,int extraMax,long delayMin,long delayMax,boolean hidden){
            displayNames.add(name);displayWeights.add(displayWeight>0?displayWeight:1);selectable.add(weight>0);displayIndices.add(index);
            if(weight>0){names.add(name);weights.add(weight);indices.add(index);respinMin.add(extraMin);respinMax.add(extraMax);waitMin.add(delayMin);waitMax.add(delayMax);waitHidden.add(hidden);}
        }
        int inactive(){return displayNames.size()-names.size();}
        /** The random draw excludes grey slices; pointer uses the actual rendered geometry. */
        double winnerRotation(int winner){
            int ii=displayIndices.indexOf(indices.get(winner));double before=0,total=0;
            for(int i=0;i<displayWeights.size();i++){double w=displayWeights.get(i);if(i<ii)before+=w;total+=w;}
            return 360-(before+displayWeights.get(ii)/2)/total*360;
        }
        boolean ready(){return !names.isEmpty();}
        int winner(Random rng){if(!ready())throw new IllegalArgumentException("This wheel has no eligible options");return Chance.weighted(weights,rng);}
    }
    /** Resolve only the chosen ordinary wheel option, leaving stock identities and weights intact. */
    static void validateLabel(String label){
        Templates.validate(label);
        if(Templates.hasTracked(label)||Templates.hasQuota(label))throw new IllegalArgumentException("Use ordinary number ranges on wheels; tracked ranges belong in timer tasks or consequences.");
    }
    static String resolveLabel(String label,Random rng){
        try{validateLabel(label);return Templates.expand(label,rng);}
        catch(IllegalArgumentException ignored){return label;} // Older/imported labels must not abort an alarm.
    }
    static Options regular(String raw){return regular(raw,Collections.emptySet());}
    static Options regular(String raw,Set<Integer> removed){
        List<String> lines=Chance.lines(raw);if(lines.size()>MAX)throw new IllegalArgumentException("Maximum 100 wheel options");
        Options o=new Options();
        for(int i=0;i<lines.size();i++){
            Entry e=new Entry(lines.get(i));
            o.add(e.label,removed.contains(i)?0:e.weight,e.weight>0?e.weight:1,i,e.respinMin,e.respinMax,e.waitMinMs,e.waitMaxMs,e.waitHidden);}
        return o;
    }
    static Options collection(List<Item> items,boolean add){return collection(items,add,true);}
    static Options collection(List<Item> items,boolean add,boolean returnToStock){
        Options o=new Options();for(int i=0;i<items.size();i++){
            Item item=items.get(i);long quantity=item.available(add);
            // Reusable collections display only items present on this side. Consumable
            // copies remain visibly grey on Remove once none are owned and some were used.
            if(quantity==0&&(returnToStock||add||item.used==0))continue;
            o.add(item.name,quantity,quantity>0?quantity:item.used,i);
        }return o;
    }
    static Set<Integer> decodeRemoved(String raw){
        Set<Integer> out=new HashSet<>();for(String s:raw.split(","))try{int i=Integer.parseInt(s);if(i>=0&&i<MAX)out.add(i);}catch(NumberFormatException ignored){}return out;
    }
    static String encodeRemoved(Set<Integer> removed){ArrayList<Integer> sorted=new ArrayList<>(removed);Collections.sort(sorted);ArrayList<String> out=new ArrayList<>();for(int i:sorted)if(i>=0&&i<MAX)out.add(Integer.toString(i));return String.join(",",out);}
    static int roundCount(int min,int max,long available,long quotaRemaining,boolean partial,Random rng){
        if(min<1||max<min||max>MAX||available<0||quotaRemaining<0)throw new IllegalArgumentException("Invalid spin limits");
        long hi=Math.min(max,Math.min(available,quotaRemaining));
        if(hi==0||(!partial&&quotaRemaining<Math.min(min,available)))return 0;
        return (int)Chance.integer(Math.min(min,hi),hi,rng);
    }
    static <T> T choose(List<T> eligible,Random rng){return eligible.isEmpty()?null:eligible.get((int)Chance.integer(0,eligible.size()-1,rng));}
}
