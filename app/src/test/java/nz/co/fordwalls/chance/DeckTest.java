package nz.co.fordwalls.chance;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class DeckTest {
 @Test public void depletedDeckPersists(){
   ArrayList<String> deck=Deck.shuffled(true,new Random(3));List<String> first=Deck.draw(deck,20);
   ArrayList<String> restored=Deck.restore(String.join("\n",deck),true);
   assertEquals(deck,restored);List<String> rest=Deck.draw(restored,34);
   Set<String> all=new HashSet<>(first);all.addAll(rest);assertEquals(54,all.size());assertTrue(Deck.restore("",true).isEmpty());
 }
 @Test public void failedDrawDoesNotSpendCards(){ArrayList<String> deck=Deck.standard(false);try{Deck.draw(deck,53);fail();}catch(IllegalArgumentException e){assertEquals(52,deck.size());}}
 @Test(expected=IllegalArgumentException.class) public void duplicateCardRejected(){Deck.restore("A♠\nA♠",false);}
 @Test(expected=IllegalArgumentException.class) public void unexpectedJokerRejected(){Deck.restore("Red Joker",false);}
}
