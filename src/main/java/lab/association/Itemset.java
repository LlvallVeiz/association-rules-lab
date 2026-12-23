package lab.association;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/**
 * An itemset together with the number of transactions that contain it.
 *
 * <p>Items are stored sorted and deduplicated, so two itemsets built from the
 * same items in different orders are equal. Equality deliberately ignores the
 * support count: an itemset is identified by its items, and the count is a
 * measurement taken on a particular dataset.
 */
public final class Itemset implements Comparable<Itemset> {

    private final List<String> items;
    private final int supportCount;

    public Itemset(Collection<String> items, int supportCount) {
        Objects.requireNonNull(items, "items");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("itemset must not be empty");
        }
        if (supportCount < 0) {
            throw new IllegalArgumentException("supportCount must be >= 0");
        }
        TreeSet<String> sorted = new TreeSet<>();
        for (String item : items) {
            if (item == null || item.isBlank()) {
                throw new IllegalArgumentException("item names must be non-blank");
            }
            sorted.add(item.trim());
        }
        this.items = Collections.unmodifiableList(new ArrayList<>(sorted));
        this.supportCount = supportCount;
    }

    /** Sorted, deduplicated item names. */
    public List<String> items() {
        return items;
    }

    /** Number of transactions containing every item in this set. */
    public int supportCount() {
        return supportCount;
    }

    /** Support as a fraction of {@code transactionCount} transactions. */
    public double support(int transactionCount) {
        if (transactionCount <= 0) {
            throw new IllegalArgumentException("transactionCount must be > 0");
        }
        return (double) supportCount / transactionCount;
    }

    public int size() {
        return items.size();
    }

    public boolean contains(String item) {
        return items.contains(item);
    }

    /** Canonical key such as {@code bread,butter,milk}. */
    public String key() {
        return String.join(",", items);
    }

    @Override
    public int compareTo(Itemset other) {
        int bySize = Integer.compare(size(), other.size());
        if (bySize != 0) {
            return bySize;
        }
        for (int i = 0; i < size(); i++) {
            int byItem = items.get(i).compareTo(other.items.get(i));
            if (byItem != 0) {
                return byItem;
            }
        }
        return 0;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Itemset other && items.equals(other.items);
    }

    @Override
    public int hashCode() {
        return items.hashCode();
    }

    @Override
    public String toString() {
        return "{" + String.join(", ", items) + "}:" + supportCount;
    }
}
