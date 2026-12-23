package lab.association;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * An immutable list of transactions. Each transaction is a set of item names
 * (duplicates inside one basket carry no meaning for association mining, so
 * they are collapsed). Empty transactions are rejected: they would silently
 * change every support denominator.
 */
public final class TransactionDataset {

    private final List<Set<String>> transactions;
    private final List<String> vocabulary;

    private TransactionDataset(List<Set<String>> transactions) {
        this.transactions = transactions;
        TreeSet<String> vocab = new TreeSet<>();
        for (Set<String> transaction : transactions) {
            vocab.addAll(transaction);
        }
        this.vocabulary = Collections.unmodifiableList(new ArrayList<>(vocab));
    }

    public static TransactionDataset of(Collection<? extends Collection<String>> raw) {
        Objects.requireNonNull(raw, "raw");
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("dataset must contain at least one transaction");
        }
        List<Set<String>> cleaned = new ArrayList<>(raw.size());
        for (Collection<String> transaction : raw) {
            Objects.requireNonNull(transaction, "transaction");
            TreeSet<String> items = new TreeSet<>();
            for (String item : transaction) {
                if (item == null || item.isBlank()) {
                    throw new IllegalArgumentException("item names must be non-blank");
                }
                String name = item.trim();
                if (name.contains(",")) {
                    throw new IllegalArgumentException("item names must not contain commas: " + name);
                }
                items.add(name);
            }
            if (items.isEmpty()) {
                throw new IllegalArgumentException("transactions must not be empty");
            }
            cleaned.add(Collections.unmodifiableSet(items));
        }
        return new TransactionDataset(Collections.unmodifiableList(cleaned));
    }

    /**
     * Loads one transaction per line, items separated by commas.
     * Blank lines and lines starting with {@code #} are ignored.
     */
    public static TransactionDataset load(Path path) throws IOException {
        List<List<String>> raw = new ArrayList<>();
        for (String line : Files.readAllLines(path)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            List<String> items = new ArrayList<>();
            for (String part : trimmed.split(",")) {
                items.add(part.trim());
            }
            raw.add(items);
        }
        return of(raw);
    }

    public List<Set<String>> transactions() {
        return transactions;
    }

    public int size() {
        return transactions.size();
    }

    /** Every distinct item in the dataset, sorted alphabetically. */
    public List<String> vocabulary() {
        return vocabulary;
    }

    public double averageBasketSize() {
        long total = 0;
        for (Set<String> transaction : transactions) {
            total += transaction.size();
        }
        return (double) total / transactions.size();
    }

    /** How many transactions contain every item of {@code itemset}. */
    public int countSupport(Collection<String> itemset) {
        int count = 0;
        for (Set<String> transaction : transactions) {
            if (transaction.containsAll(itemset)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Converts a minimum-support fraction in (0, 1] to the smallest integer
     * count that reaches it. The tiny epsilon keeps exact fractions such as
     * 0.6 * 5 = 3.0 from rounding up to 4 through binary floating point.
     */
    public int minSupportCount(double minSupport) {
        if (!(minSupport > 0.0) || minSupport > 1.0) {
            throw new IllegalArgumentException("minSupport must be in (0, 1], got " + minSupport);
        }
        return Math.max(1, (int) Math.ceil(minSupport * size() - 1e-9));
    }
}
