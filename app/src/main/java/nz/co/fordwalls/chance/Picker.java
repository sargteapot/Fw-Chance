package nz.co.fordwalls.chance;

import java.math.BigDecimal;
import java.util.*;

/** Selection by equal chance, relative probability, or a finite inventory of individual units. */
final class Picker {
    static final int EQUAL=0,WEIGHTED=1,STOCK=2;
    static final int MAX_ITEMS=500;
    static final long MAX_STOCK=1000000000L;
    private Picker(){}
    static final class Item {
        final String label;final double weight;final long stock,initial;
        Item(String label,double weight,long stock,long initial){
            if(label==null||label.trim().isEmpty()||label.contains("\n")||label.contains("\r"))throw new IllegalArgumentException("Enter a nonempty item");
            if(!Double.isFinite(weight)||weight<0||weight>MAX_STOCK)throw new IllegalArgumentException("Weight must be 0–1,000,000,000");
            if(stock<0||initial<stock||initial>MAX_STOCK)throw new IllegalArgumentException("Stock must be 0–1,000,000,000");
            this.label=label.trim();this.weight=weight;this.stock=stock;this.initial=initial;
        }
        Item(String label){this(label,1,1,1);}
        Item withStock(long stock){return new Item(label,weight,stock,initial);}
        Item reset(){return withStock(initial);}
    }
    static final class Result {
        final List<String> labels;final List<Item> items;
        Result(List<String> labels,List<Item> items){this.labels=labels;this.items=items;}
    }
    static double weight(String s){
        try{double w=Double.parseDouble(s.trim());if(!Double.isFinite(w)||w<0||w>MAX_STOCK)throw new NumberFormatException();return w;}
        catch(NumberFormatException e){throw new IllegalArgumentException("Enter a weight from 0 to 1 billion");}
    }
    static long stock(String s){
        try{long n=new BigDecimal(s.trim()).longValueExact();if(n<0||n>MAX_STOCK)throw new NumberFormatException();return n;}
        catch(NumberFormatException|ArithmeticException e){throw new IllegalArgumentException("Enter a whole stock quantity from 0 to 1 billion");}
    }
    static String weightText(double w){return BigDecimal.valueOf(w).stripTrailingZeros().toPlainString();}
    static long stockTotal(List<Item> items){long total=0;for(Item i:items)total+=i.stock;return total;}
    static double totalWeight(List<Item> items,int mode){
        if(mode==STOCK)return stockTotal(items);
        if(mode==EQUAL)return items.size();
        double total=0;for(Item i:items)total+=i.weight;return total;
    }
    static double probability(Item item,List<Item> all,int mode){
        double total=totalWeight(all,mode);return total<=0?0:(mode==STOCK?item.stock:mode==WEIGHTED?item.weight:1)/total;
    }
    static String percentage(double fraction){return String.format(Locale.getDefault(),"%.1f%%",fraction*100);}
    static Result draw(List<Item> items,int count,int mode,boolean unique,Random rng){
        if(items.isEmpty()||items.size()>MAX_ITEMS||count<1||count>MAX_ITEMS||mode<EQUAL||mode>STOCK)throw new IllegalArgumentException("Check items and number to pick");
        ArrayList<Item> next=new ArrayList<>(items);ArrayList<String> result=new ArrayList<>();
        if(mode==STOCK){
            long available=stockTotal(next);if(count>available)throw new IllegalArgumentException("Not enough stock — "+available+" remaining");
            for(int n=0;n<count;n++){
                long target=Chance.integer(1,available,rng);int selected=-1;
                for(int i=0;i<next.size();i++){target-=next.get(i).stock;if(target<=0){selected=i;break;}}
                if(selected<0)throw new IllegalStateException("Invalid stock selection");
                Item item=next.get(selected);result.add(item.label);next.set(selected,item.withStock(item.stock-1));available--;
            }
        }else{
            ArrayList<Integer> active=new ArrayList<>();
            for(int i=0;i<items.size();i++)if(mode==EQUAL||items.get(i).weight>0)active.add(i);
            if(active.isEmpty())throw new IllegalArgumentException("Give at least one item a positive weight");
            if(unique&&count>active.size())throw new IllegalArgumentException("Not enough selectable items for unique picks");
            for(int n=0;n<count;n++){
                int chosen;
                if(mode==EQUAL)chosen=(int)Chance.integer(0,active.size()-1,rng);
                else{
                    double total=0;for(int index:active)total+=items.get(index).weight;
                    double target=rng.nextDouble()*total;chosen=active.size()-1;
                    for(int i=0;i<active.size();i++){target-=items.get(active.get(i)).weight;if(target<0){chosen=i;break;}}
                }
                result.add(items.get(active.get(chosen)).label);if(unique)active.remove(chosen);
            }
        }
        return new Result(result,next);
    }
    static Result draw(List<Item> items,int count,int mode,boolean unique){return draw(items,count,mode,unique,Chance.RNG);}
}
