package exchangerates.complexprogrammer.uz.services;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** Set arithmetic for syncing favorites and alerts: the phone sends what changed, not the whole list. */
final class SetChange {
    private SetChange() {
    }

    /** Elements of {@code a} that are not in {@code b}. */
    static <T> Set<T> minus(Collection<T> a, Collection<T> b) {
        Set<T> result = new LinkedHashSet<>(a);
        result.removeAll(new LinkedHashSet<>(b));
        return result;
    }

    /** The answer of the site plus whatever changed on the phone while the request was on its way. */
    static <T> Set<T> rebase(Collection<T> remote, Collection<T> sent, Collection<T> now) {
        Set<T> result = minus(remote, minus(sent, now));
        result.addAll(minus(now, sent));
        return result;
    }
}
