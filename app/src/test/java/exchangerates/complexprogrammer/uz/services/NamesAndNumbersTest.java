package exchangerates.complexprogrammer.uz.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

import exchangerates.complexprogrammer.uz.models.RateAlert;
import exchangerates.complexprogrammer.uz.models.Response;

public class NamesAndNumbersTest {
    private static Response rate(String ccy, String uz, String nominal, String value, String diff) {
        return new Gson().fromJson("{\"Ccy\":\"" + ccy + "\",\"CcyNm_UZ\":\"" + uz + "\",\"Nominal\":\"" + nominal
                + "\",\"Rate\":\"" + value + "\",\"Diff\":\"" + diff + "\"}", Response.class);
    }

    @Test
    public void showsNamesInTheNewAlphabet() {
        assertEquals("AQŞ dollari", rate("USD", "AQSH dollari", "1", "1", "0").getName("uz"));
        assertEquals("Qirğiz somi", rate("KGS", "Qirg‘iz somi", "1", "1", "0").getName("uz"));
        assertEquals("Çexiya kronasi", rate("CZK", "Chexiya kronasi", "1", "1", "0").getName("uz"));
        assertEquals("Evro", rate("EUR", "EVRO", "1", "1", "0").getName("uz"));
        assertEquals("SDR", rate("XDR", "SDR", "1", "1", "0").getName("uz"));
        assertEquals("USD", rate("USD", "", "1", "1", "0").getName("uz"));
    }

    @Test
    public void searchIgnoresSpelling() {
        Response som = rate("KGS", "Qirg‘iz somi", "1", "1", "0");
        for (String query : new String[]{"", " kgs ", "qirğiz", "qirg'iz", "qirgiz", "QIRG"}) assertTrue(query, som.matches(query));
        assertFalse(som.matches("usd"));
        assertTrue(rate("SEK", "Shvetsiya kronasi", "1", "1", "0").matches("şvet"));
    }

    @Test
    public void smallAmountsKeepTheirDigits() {
        assertEquals("0.00008289", Formatters.plain(1 / 12064.88));
        assertEquals("12064.88", Formatters.plain(12064.88));
        assertEquals("1000000000000", Formatters.plain(1e12));
        assertEquals("0", Formatters.plain(0));
    }

    @Test
    public void ratesAndAlerts() {
        Response rial = rate("IRR", "Eron riali", "10", "0,28", "-0.02");
        assertEquals(0.028, rial.getUnitRate(), 1e-9);
        assertEquals(-6.6667, rial.getDiffPercent(), 1e-3);
        assertTrue(new RateAlert("USD", true, 100).isTriggeredBy(101));
        assertFalse(new RateAlert("USD", true, 100).isTriggeredBy(100));
        assertTrue(new RateAlert("USD", false, 100).isTriggeredBy(99));
    }
}
