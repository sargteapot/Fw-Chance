package nz.co.fordwalls.chance;

import java.util.*;

/** Testable generators for the non-wheel timed tools. */
final class AlarmTools {
    static final String[] TYPES={"dice","cards","picker","coin","shuffle","teams","colours"};
    static final String[] LABELS={"Dice roller","Card draw","Item picker","Coin toss","Shuffle list","Teams","Colours"};
    static int index(String type){for(int i=0;i<TYPES.length;i++)if(TYPES[i].equals(type))return i;return -1;}
    static int maxCount(String type){switch(type){case "dice":case "teams":return 100;case "cards":return 54;case "picker":return Picker.MAX_ITEMS;case "coin":return 1000;case "colours":return 20;case "shuffle":return 1;default:throw new IllegalArgumentException("Unknown tool");}}
    static int count(int min,int max,long available,Random rng){
        if(min<1||max<min)throw new IllegalArgumentException("Check quantity range");
        int high=(int)Math.min(max,Math.max(0,available));if(high==0)return 0;
        return (int)Chance.integer(Math.min(min,high),high,rng);
    }
    static String dice(int n,int sides,Random rng){
        if(n<1||n>100||sides<2||sides>1000000)throw new IllegalArgumentException("Check dice settings");
        ArrayList<String> results=new ArrayList<>();long total=0;
        for(int i=0;i<n;i++){long v=Chance.integer(1,sides,rng);results.add(Long.toString(v));total+=v;}
        return n+" × D"+sides+": "+String.join(", ",results)+"\nTotal: "+total;
    }
    static String coin(int n,Random rng){
        ArrayList<String> out=new ArrayList<>();int heads=0;
        for(int i=0;i<n;i++){boolean h=rng.nextBoolean();if(h)heads++;out.add(h?"Heads":"Tails");}
        return String.join(", ",out)+"\nHeads: "+heads+" • Tails: "+(n-heads);
    }
    static String colours(int n,Random rng){
        ArrayList<String> out=new ArrayList<>();for(int i=0;i<n;i++)out.add(String.format(Locale.ROOT,"#%06X",rng.nextInt(0x1000000)));
        return String.join("  ",out);
    }
    static String list(String raw,int teams,Random rng){
        List<String> items=Chance.lines(raw);Collections.shuffle(items,rng);
        if(teams==0)return String.join("\n",items);
        if(teams<1||teams>items.size())throw new IllegalArgumentException("More teams than entries");
        ArrayList<List<String>> groups=new ArrayList<>();for(int i=0;i<teams;i++)groups.add(new ArrayList<>());
        for(int i=0;i<items.size();i++)groups.get(i%teams).add(items.get(i));
        ArrayList<String> result=new ArrayList<>();for(int i=0;i<teams;i++)result.add("Team "+(i+1)+": "+String.join(", ",groups.get(i)));
        return String.join("\n",result);
    }
}
