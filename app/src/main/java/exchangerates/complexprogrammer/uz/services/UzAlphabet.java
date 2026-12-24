package exchangerates.complexprogrammer.uz.services;

import java.util.Locale;

/** The Central Bank still sends names in the 1995 Uzbek alphabet; the app shows the reformed one (ş, ç, ö, ğ). */
public class UzAlphabet {
    private static final String APOSTROPHES = "'`‘’ʻʼ";

    /** "Qirg‘iz somi" → "Qirğiz somi", "AQSH dollari" → "AQŞ dollari". */
    public static String modernize(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            char next = i + 1 < text.length() ? text.charAt(i + 1) : 0;
            char replacement = 0;
            if (next == 'h' || next == 'H') {
                if (c == 's') replacement = 'ş';
                else if (c == 'S') replacement = 'Ş';
                else if (c == 'c') replacement = 'ç';
                else if (c == 'C') replacement = 'Ç';
            } else if (next != 0 && APOSTROPHES.indexOf(next) >= 0) {
                if (c == 'o') replacement = 'ö';
                else if (c == 'O') replacement = 'Ö';
                else if (c == 'g') replacement = 'ğ';
                else if (c == 'G') replacement = 'Ğ';
            }
            if (replacement != 0) {
                out.append(replacement);
                i++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Lower-case form for search in which "Qirg‘iz", "Qirğiz" and "qirgiz" are the same. */
    public static String fold(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (APOSTROPHES.indexOf(c) >= 0) continue;
            switch (c) {
                case 'ş':
                    out.append("sh");
                    break;
                case 'ç':
                    out.append("ch");
                    break;
                case 'ğ':
                    out.append('g');
                    break;
                case 'ö':
                    out.append('o');
                    break;
                case 'ё':
                    out.append('е');
                    break;
                default:
                    out.append(c);
            }
        }
        return out.toString();
    }
}
