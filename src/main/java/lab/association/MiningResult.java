package lab.association;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * The outcome of one frequent-itemset mining run, plus two work counters so
 * Apriori and FP-Growth can be compared honestly:
 *
 * <ul>
 *   <li>Apriori reports candidates actually counted against the dataset and
 *       candidates removed by anti-monotone pruning before counting.</li>
 *   <li>FP-Growth reports FP-tree nodes visited while mining and conditional
 *       FP-trees built. It generates no candidates at all.</li>
 * </ul>
 */
public final class MiningResult {

    private final String algorithm;
    private final List<Itemset> frequentItemsets;
    private final long workUnits;
    private final String workLabel;
    private final long secondaryUnits;
    private final String secondaryLabel;

    public MiningResult(String algorithm,
                        List<Itemset> frequentItemsets,
                        long workUnits,
                        String workLabel,
                        long secondaryUnits,
                        String secondaryLabel) {
        this.algorithm = algorithm;
        List<Itemset> sorted = new ArrayList<>(frequentItemsets);
        Collections.sort(sorted);
        this.frequentItemsets = Collections.unmodifiableList(sorted);
        this.workUnits = workUnits;
        this.workLabel = workLabel;
        this.secondaryUnits = secondaryUnits;
        this.secondaryLabel = secondaryLabel;
    }

    public String algorithm() {
        return algorithm;
    }

    /** All frequent itemsets (size &ge; 1), sorted by size then alphabetically. */
    public List<Itemset> frequentItemsets() {
        return frequentItemsets;
    }

    public long workUnits() {
        return workUnits;
    }

    public String workLabel() {
        return workLabel;
    }

    public long secondaryUnits() {
        return secondaryUnits;
    }

    public String secondaryLabel() {
        return secondaryLabel;
    }

    /** Itemset key ({@code a,b,c}) -> support count, in sorted order. */
    public Map<String, Integer> supportByKey() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Itemset itemset : frequentItemsets) {
            map.put(itemset.key(), itemset.supportCount());
        }
        return map;
    }

    /** Support count of an itemset if it is frequent, empty otherwise. */
    public OptionalInt supportOf(List<String> items) {
        List<String> sorted = new ArrayList<>(items);
        Collections.sort(sorted);
        String key = String.join(",", sorted);
        Integer count = supportByKey().get(key);
        return count == null ? OptionalInt.empty() : OptionalInt.of(count);
    }

    public long countOfSize(int size) {
        return frequentItemsets.stream().filter(i -> i.size() == size).count();
    }

    public int maxItemsetSize() {
        return frequentItemsets.stream().mapToInt(Itemset::size).max().orElse(0);
    }
}
