package exchangerates.complexprogrammer.uz.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AmountInputTest {
    @Test
    public void cleansTypedText() {
        assertEquals("", AmountInput.clean(""));
        assertEquals("1234567", AmountInput.clean("1\u00A0234\u00A0567"));
        assertEquals("1.5", AmountInput.clean("1,5"));
        assertEquals("1.", AmountInput.clean("1."));
        assertEquals("0.5", AmountInput.clean(",5"));
        assertEquals("5", AmountInput.clean("05"));
        assertEquals("0", AmountInput.clean("00"));
        assertEquals("1.5", AmountInput.clean("1.5."));
        assertEquals("123456789012", AmountInput.clean("1234567890123"));
    }

    @Test
    public void understandsPastedGrouping() {
        assertEquals("12064.88", AmountInput.clean("12,064.88"));
        assertEquals("12064.88", AmountInput.clean("12.064,88"));
        assertEquals("1234567", AmountInput.clean("1,234,567"));
    }

    @Test
    public void groupsDigits() {
        assertEquals("", AmountInput.group("", ','));
        assertEquals("123", AmountInput.group("123", ','));
        assertEquals("1\u00A0234\u00A0567,8", AmountInput.group("1234567.8", ','));
        assertEquals("1\u00A0234.", AmountInput.group("1234.", '.'));
    }

    @Test
    public void keepsCursorBeforeGroupSpace() {
        String text = "1\u00A0234\u00A0567";
        assertEquals(9, AmountInput.cursor(text, 0));
        assertEquals(8, AmountInput.cursor(text, 1));
        assertEquals(5, AmountInput.cursor(text, 3));
        assertEquals(0, AmountInput.cursor(text, 7));
    }
}
