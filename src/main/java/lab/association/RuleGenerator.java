package lab.association;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Turns frequent itemsets into association rules. For every frequent itemset
 * of size &ge; 2, every non-empty proper subset is tried as the antecedent
 * (the rest becomes the consequent). Subset supports come from the mining
 * result itself: by anti-monotonicity every subset of a frequent itemset is
 * frequent, so its count is already known and the dataset is never rescanned.
 */
public final class RuleGenerator {

    private RuleGenerator() {
    }

    /**
     * All rules with confidence &ge; {@code minConfidence}, sorted by lift
     * descending, then confidence, then support, then alphabetically so the
     * output order is fully deterministic.
     */
    public static List<AssociationRule> generate(MiningResult result, int transactionCount,
                                                 double minConfidence) {
        if (!(minConfidence >= 0.0) || minConfidence > 1.0) {
            throw new IllegalArgumentException("minConfidence must be in [0, 1]");
        }
        Map<String, Integer> supportByKey = result.supportByKey();
        List<AssociationRule> rules = new ArrayList<>();

        for (Itemset itemset : result.frequentItemsets()) {
            List<String> items = itemset.items();
            int size = items.size();
            if (size < 2) {
                continue;
            }
            // Every non-empty proper subset as antecedent (bitmask enumeration).
            for (int mask = 1; mask < (1 << size) - 1; mask++) {
                List<String> antecedent = new ArrayList<>();
                List<String> consequent = new ArrayList<>();
                for (int i = 0; i < size; i++) {
                    if ((mask & (1 << i)) != 0) {
                        antecedent.add(items.get(i));
                    } else {
                        consequent.add(items.get(i));
                    }
                }
                Integer antecedentCount = supportByKey.get(String.join(",", antecedent));
                Integer consequentCount = supportByKey.get(String.join(",", consequent));
                if (antecedentCount == null || consequentCount == null) {
                    // Cannot happen for a correct miner (anti-monotonicity),
                    // but never fabricate a rule from a missing count.
                    continue;
                }
                RuleMetrics.Metrics metrics = RuleMetrics.compute(
                        itemset.supportCount(), antecedentCount, consequentCount, transactionCount);
                if (metrics.confidence() >= minConfidence) {
                    rules.add(new AssociationRule(antecedent, consequent, itemset.supportCount(),
                            metrics.support(), metrics.confidence(), metrics.lift(),
                            metrics.leverage(), metrics.conviction()));
                }
            }
        }

        rules.sort(Comparator
                .comparingDouble(AssociationRule::lift).reversed()
                .thenComparing(Comparator.comparingDouble(AssociationRule::confidence).reversed())
                .thenComparing(Comparator.comparingDouble(AssociationRule::support).reversed())
                .thenComparing(AssociationRule::describe));
        return rules;
    }
}
