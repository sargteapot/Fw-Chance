package nz.co.fordwalls.chance;

import java.util.*;

/** A finite collection is split between owned and available units. */
final class WheelModel {
    static final int MAX=100;
    static final class Item {
        final String name; final long total,owned;
        Item(String name,long total,long owned){
            if(name==null||name.trim().isEmpty()||name.contains("\n")||name.contains("\r"))throw new IllegalArgumentException("Enter an item name");
            if(total<1||total>Picker.MAX_STOCK||owned<0||owned>total)throw new IllegalArgumentException("Owned quantity must be between zero and the total supply");
            this.name=name.trim();this.total=total;this.owned=owned;
        }
        long available(boolean add){return add?total-owned:owned;}
        Item move(boolean add){if(available(add)==0)throw new IllegalArgumentException("No eligible copies");return new Item(name,total,owned+(add?1:-1));}
    }
    static final class Options {
        final List<String> names=new ArrayList<>();
        final List<Double> weights=new ArrayList<>();
        final List<Integer> indices=new ArrayList<>();
        void add(String name,double weight,int index){if(weight>0){names.add(name);weights.add(weight);indices.add(index);}}
        boolean ready(){return !names.isEmpty();}
        int winner(Random rng){if(!ready())throw new IllegalArgumentException("This wheel has no eligible options");return Chance.weighted(weights,rng);}
    }
    static Options regular(String raw){
        List<String> lines=Chance.lines(raw);if(lines.size()>MAX)throw new IllegalArgumentException("Maximum 100 wheel options");
        Options o=new Options();
        for(int i=0;i<lines.size();i++){String[] p=lines.get(i).split("\\|",-1);
            if(p.length>2||p[0].trim().isEmpty())throw new IllegalArgumentException("Enter a label and optional weight");
            o.add(p[0].trim(),p.length==2?Picker.weight(p[1]):1,i);}
        return o;
    }
    static Options collection(List<Item> items,boolean add){
        Options o=new Options();for(int i=0;i<items.size();i++){Item item=items.get(i);o.add(item.name,item.available(add),i);}return o;
    }
    static int roundCount(int min,int max,long available,long quotaRemaining,boolean partial,Random rng){
        if(min<1||max<min||max>MAX||available<0||quotaRemaining<0)throw new IllegalArgumentException("Invalid spin limits");
        long hi=Math.min(max,Math.min(available,quotaRemaining));
        if(hi==0||(!partial&&quotaRemaining<Math.min(min,available)))return 0;
        return (int)Chance.integer(Math.min(min,hi),hi,rng);
    }
    static <T> T choose(List<T> eligible,Random rng){return eligible.isEmpty()?null:eligible.get((int)Chance.integer(0,eligible.size()-1,rng));}
}
