package lab.association;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Deterministic datasets for the demo and the tests.
 *
 * <p>The synthetic market-basket generator plants four known co-purchase
 * patterns on top of independent background purchases, so a correct miner has
 * something real to rediscover:
 *
 * <ul>
 *   <li>{@code bread + milk + butter} in about 35% of baskets</li>
 *   <li>{@code coffee + sugar} in about 30% of baskets</li>
 *   <li>{@code diaper + beer} in about 25% of baskets (the classic anecdote)</li>
 *   <li>{@code pasta + tomato + cheese} in about 22% of baskets</li>
 * </ul>
 *
 * <p>Background items are added independently with small probabilities, which
 * also creates noise itemsets that must <em>not</em> show high lift.
 */
public final class DatasetGenerator {

    /** Planted pattern -> probability that a basket receives the whole pattern. */
    public static final Map<Set<String>, Double> PLANTED_PATTERNS = plantedPatterns();

    /** Background purchase probability per item, applied independently. */
    private static final Map<String, Double> BACKGROUND = background();

    private DatasetGenerator() {
    }

    private static Map<Set<String>, Double> plantedPatterns() {
        Map<Set<String>, Double> patterns = new LinkedHashMap<>();
        patterns.put(Set.of("bread", "milk", "butter"), 0.35);
        patterns.put(Set.of("coffee", "sugar"), 0.30);
        patterns.put(Set.of("diaper", "beer"), 0.25);
        patterns.put(Set.of("pasta", "tomato", "cheese"), 0.22);
        // LinkedHashMap order is part of the seeded contract: iteration order
        // decides which Random draw each pattern gets, so it must be stable.
        return java.util.Collections.unmodifiableMap(patterns);
    }

    private static Map<String, Double> background() {
        Map<String, Double> background = new LinkedHashMap<>();
        background.put("bread", 0.15);
        background.put("milk", 0.15);
        background.put("butter", 0.10);
        background.put("eggs", 0.18);
        background.put("coffee", 0.12);
        background.put("sugar", 0.10);
        background.put("diaper", 0.08);
        background.put("beer", 0.10);
        background.put("cola", 0.16);
        background.put("chips", 0.14);
        background.put("pasta", 0.10);
        background.put("tomato", 0.12);
        background.put("cheese", 0.10);
        background.put("apple", 0.13);
        background.put("banana", 0.11);
        background.put("rice", 0.09);
        return java.util.Collections.unmodifiableMap(background);
    }

    /** Seeded synthetic market baskets with the planted patterns above. */
    public static TransactionDataset syntheticMarketBasket(int transactions, long seed) {
        if (transactions <= 0) {
            throw new IllegalArgumentException("transactions must be > 0");
        }
        Random random = new Random(seed);
        List<Set<String>> baskets = new ArrayList<>(transactions);
        for (int i = 0; i < transactions; i++) {
            TreeSet<String> basket = new TreeSet<>();
            for (Map.Entry<Set<String>, Double> pattern : PLANTED_PATTERNS.entrySet()) {
                if (random.nextDouble() < pattern.getValue()) {
                    basket.addAll(pattern.getKey());
                }
            }
            for (Map.Entry<String, Double> item : BACKGROUND.entrySet()) {
                if (random.nextDouble() < item.getValue()) {
                    basket.add(item.getKey());
                }
            }
            if (basket.isEmpty()) {
                basket.add("eggs");
            }
            baskets.add(basket);
        }
        return TransactionDataset.of(baskets);
    }

    /**
     * The classic five-transaction example used in textbooks (Han &amp; Kamber):
     * small enough to verify every support and confidence by hand.
     *
     * <pre>
     * T1: bread, milk
     * T2: bread, diaper, beer, eggs
     * T3: milk, diaper, beer, cola
     * T4: bread, milk, diaper, beer
     * T5: bread, milk, diaper, cola
     * </pre>
     */
    public static TransactionDataset classicExample() {
        return TransactionDataset.of(List.of(
                List.of("bread", "milk"),
                List.of("bread", "diaper", "beer", "eggs"),
                List.of("milk", "diaper", "beer", "cola"),
                List.of("bread", "milk", "diaper", "beer"),
                List.of("bread", "milk", "diaper", "cola")));
    }
}
