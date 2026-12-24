package exchangerates.complexprogrammer.uz.ui;

import android.text.Editable;
import android.text.TextWatcher;

/** TextWatcher for callers that only need to know the text is different now. */
public class TextChanged implements TextWatcher {
    private final Runnable listener;

    public TextChanged(Runnable listener) {
        this.listener = listener;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        listener.run();
    }
}
