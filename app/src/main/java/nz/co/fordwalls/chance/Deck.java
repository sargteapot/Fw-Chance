package nz.co.fordwalls.chance;
import java.util.*;

/** A shuffled deck whose order and depletion survive reopening the tool. */
final class Deck {
    static ArrayList<String> standard(boolean jokers){
        ArrayList<String> deck=new ArrayList<>();
        for(String suit:new String[]{"♠","♥","♦","♣"})for(String rank:new String[]{"A","2","3","4","5","6","7","8","9","10","J","Q","K"})deck.add(rank+suit);
        if(jokers){deck.add("Red Joker");deck.add("Black Joker");}return deck;
    }
    static ArrayList<String> shuffled(boolean jokers,Random rng){ArrayList<String> d=standard(jokers);Collections.shuffle(d,rng);return d;}
    static ArrayList<String> restore(String raw,boolean jokers){
        ArrayList<String> deck=new ArrayList<>();if(raw.isEmpty())return deck;Set<String> valid=new HashSet<>(standard(jokers));
        for(String card:raw.split("\\n",-1)){if(!valid.remove(card))throw new IllegalArgumentException("Invalid saved deck");deck.add(card);}return deck;
    }
    static List<String> draw(ArrayList<String> deck,int count){
        if(count<1||count>deck.size())throw new IllegalArgumentException("Not enough cards — reshuffle first");
        ArrayList<String> out=new ArrayList<>();for(int i=0;i<count;i++)out.add(deck.remove(deck.size()-1));return out;
    }
}
