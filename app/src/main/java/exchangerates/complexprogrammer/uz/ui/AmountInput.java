package exchangerates.complexprogrammer.uz.ui;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.widget.EditText;

import exchangerates.complexprogrammer.uz.services.Formatters;

/** Number field that groups digits while the user types ("1 234 567,89") and keeps the cursor in place. */
public class AmountInput implements TextWatcher {
    private static final char GROUP = '\u00A0';
    private static final int MAX_INTEGER_DIGITS = 12;
    private static final int MAX_FRACTION_DIGITS = 10;

    private final EditText field;
    private final char decimal;
    private final Runnable onUserChange;
    private boolean updating;

    public AmountInput(EditText field, Runnable onUserChange) {
        this.field = field;
        this.onUserChange = onUserChange;
        decimal = Formatters.decimalSeparator(field.getContext());
        field.setKeyListener(DigitsKeyListener.getInstance("0123456789., " + GROUP));
        field.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        // Typing replaces the old amount instead of being added to it.
        field.setSelectAllOnFocus(true);
        field.addTextChangedListener(this);
    }

    /** NaN when the field is empty. */
    public double getValue() {
        String clean = clean(field.getText().toString());
        return clean.isEmpty() ? Double.NaN : Double.parseDouble(clean);
    }

    /** Shows a value without reporting it as a user edit. NaN clears the field. */
    public void setValue(double value) {
        updating = true;
        field.setText(Double.isNaN(value) ? "" : group(Formatters.plain(value), decimal));
        updating = false;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (updating) return;
        String typed = s.toString();
        String text = group(clean(typed), decimal);
        if (!text.equals(typed)) {
            int right = 0;
            for (int i = Math.max(0, field.getSelectionEnd()); i < typed.length(); i++) {
                if (!isSpace(typed.charAt(i))) right++;
            }
            updating = true;
            s.replace(0, s.length(), text);
            updating = false;
            field.setSelection(cursor(field.getText().toString(), right));
        }
        onUserChange.run();
    }

    /** Position with {@code right} meaningful characters after it, never just behind a group space. */
    static int cursor(String text, int right) {
        int position = text.length();
        while (position > 0 && right > 0) {
            position--;
            if (!isSpace(text.charAt(position))) right--;
        }
        if (position > 0 && isSpace(text.charAt(position - 1))) position--;
        return position;
    }

    /** Typed or pasted text → "1234.5". Understands both decimal signs and "1,234.50" style grouping. */
    static String clean(String text) {
        int lastComma = text.lastIndexOf(',');
        int lastDot = text.lastIndexOf('.');
        int last = Math.max(lastComma, lastDot);
        int point = text.indexOf(',') < 0 ? text.indexOf('.')
                : text.indexOf('.') < 0 ? text.indexOf(',') : Math.min(text.indexOf(','), text.indexOf('.'));
        if (point != last && last < text.length() - 1) {
            // Several separators with digits after the last one: a pasted, grouped number.
            point = lastComma >= 0 && lastDot >= 0 ? last : -1;
        }
        StringBuilder integer = new StringBuilder();
        StringBuilder fraction = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') continue;
            if (point < 0 || i < point) {
                if (integer.length() == 1 && integer.charAt(0) == '0') integer.setLength(0);
                if (integer.length() < MAX_INTEGER_DIGITS) integer.append(c);
            } else if (fraction.length() < MAX_FRACTION_DIGITS) {
                fraction.append(c);
            }
        }
        if (point < 0) return integer.toString();
        return (integer.length() == 0 ? "0" : integer.toString()) + "." + fraction;
    }

    /** "1234.5" → "1 234,5". */
    static String group(String clean, char decimal) {
        int point = clean.indexOf('.');
        String integer = point < 0 ? clean : clean.substring(0, point);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < integer.length(); i++) {
            if (i > 0 && (integer.length() - i) % 3 == 0) out.append(GROUP);
            out.append(integer.charAt(i));
        }
        if (point >= 0) out.append(decimal).append(clean, point + 1, clean.length());
        return out.toString();
    }

    private static boolean isSpace(char c) {
        return c == GROUP || c == ' ';
    }
}
