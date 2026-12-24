package exchangerates.complexprogrammer.uz.models;

import java.util.Objects;

/** A one-shot notification when a currency crosses a threshold (per {@link Response#getRateValue()}). */
public class RateAlert {
    public String ccy;
    public boolean above;
    public double value;

    public RateAlert(String ccy, boolean above, double value) {
        this.ccy = ccy;
        this.above = above;
        this.value = value;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof RateAlert)) return false;
        RateAlert alert = (RateAlert) other;
        return ccy.equals(alert.ccy) && above == alert.above && value == alert.value;
    }

    @Override
    public int hashCode() {
        return Objects.hash(ccy, above, value);
    }

    public boolean isTriggeredBy(double rate) {
        return above ? rate > value : rate < value;
    }
}
