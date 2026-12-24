package exchangerates.complexprogrammer.uz.services;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import exchangerates.complexprogrammer.uz.models.AppMessage;
import exchangerates.complexprogrammer.uz.models.RateAlert;

public class SetChangeTest {
    private static Set<String> set(String... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    @Test
    public void rebaseKeepsWhatChangedWhileTheRequestWasOnItsWay() {
        // The account got GBP from another phone; meanwhile the user added JPY and removed USD here.
        assertEquals(set("EUR", "GBP", "JPY"),
                SetChange.rebase(set("USD", "EUR", "GBP"), set("USD", "EUR"), set("EUR", "JPY")));
    }

    @Test
    public void rebaseTakesTheAnswerWhenNothingChanged() {
        assertEquals(set("GBP"), SetChange.rebase(set("GBP"), set("USD"), set("USD")));
        assertEquals(set(), SetChange.rebase(set(), set("USD"), set("USD")));
    }

    @Test
    public void alertsAreComparedByContent() {
        List<RateAlert> now = Arrays.asList(new RateAlert("USD", true, 13000.5), new RateAlert("USD", false, 13000.5));
        assertEquals(Collections.singleton(new RateAlert("USD", false, 13000.5)),
                SetChange.minus(now, Collections.singletonList(new RateAlert("USD", true, 13000.5))));
    }

    @Test
    public void onlyMessagesAfterTheLastSeenAreNew() {
        AppMessage old = new AppMessage(), fresh = new AppMessage();
        old.id = 4;
        fresh.id = 7;
        List<AppMessage> feed = Arrays.asList(fresh, old);
        assertEquals(7, Messages.newestId(feed));
        assertEquals(1, Messages.countNew(feed, 4));
        assertEquals(0, Messages.countNew(feed, 7));
        assertEquals(0, Messages.newestId(Collections.emptyList()));
    }
}
