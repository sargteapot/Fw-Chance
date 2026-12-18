package nz.co.fordwalls.chance;
import org.junit.Test;
import static org.junit.Assert.*;
public class TaskOutcomeTest {
 @Test public void legacyFailureWithMultilineConsequence(){TaskOutcome o=TaskOutcome.legacy("Task failed: Read 5 pages\nConsequence: -3 items\nBalance: 4");assertEquals("failed",o.status);assertEquals("Read 5 pages",o.task);assertEquals("-3 items\nBalance: 4",o.consequence);}
 @Test public void completedDoesNotInventConsequence(){TaskOutcome o=TaskOutcome.legacy("Task completed: Finished");assertEquals("completed",o.status);assertEquals("Finished",o.task);assertEquals("",o.consequence);}
 @Test public void failedWithoutConsequence(){TaskOutcome o=TaskOutcome.legacy("Task failed: Exercise");assertEquals("Exercise",o.task);assertEquals("",o.consequence);assertNull(TaskOutcome.legacy("Spin the wheel"));}
}
