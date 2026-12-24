package exchangerates.complexprogrammer.uz.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReviewPromptTest {
    @Test
    public void asksOnlyRegularUsersAndRarely() {
        assertTrue(ReviewPrompt.isGoodMoment(ReviewPrompt.MIN_OPENED, ReviewPrompt.INTERVAL_MS));
        assertFalse(ReviewPrompt.isGoodMoment(ReviewPrompt.MIN_OPENED - 1, ReviewPrompt.INTERVAL_MS));
        assertFalse(ReviewPrompt.isGoodMoment(500, ReviewPrompt.INTERVAL_MS - 1));
    }
}
