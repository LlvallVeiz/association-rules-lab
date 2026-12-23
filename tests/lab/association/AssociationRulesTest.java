package lab.association;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Self-contained test harness (no JUnit, no external dependencies).
 * Run with ./run_tests.sh. Exits non-zero on the first failure summary.
 */
public final class AssociationRulesTest {

    private static int checks;
    private static int failures;

    public static void main(String[] args) throws Exception {
        classicHandComputed();
        antiMonotonePruning();
        aprioriEqualsFpGrowth();
        bruteForceAgreement();
        independenceMetrics();
        plantedPatternsFound();
        ruleGenerationSanity();
        datasetAndParsingEdges();

        System.out.printf("%n%d checks, %d failures%n", checks, failures);
        if (failures > 0) {
            System.out.println("TESTS FAILED");
            System.exit(1);
        }
        System.out.println("ALL TESTS PASSED");
    }

    // ------------------------------------------------------------------
    // Classic 5-transaction example, every number verified by hand:
    //   bread 4, milk 4, diaper 4, beer 3, cola 2, eggs 1
    //   {bread,milk} 3, {bread,diaper} 3, {milk,diaper} 3, {diaper,beer} 3
    //   {bread,milk,diaper} 2  -> infrequent at minsup 0.6 (count >= 3)
    // ------------------------------------------------------------------
    private static void classicHandComputed() {
        TransactionDataset classic = DatasetGenerator.classicExample();
        check(classic.size() == 5, "classic dataset has 5 transactions");
        check(classic.minSupportCount(0.6) == 3, "minsup 0.6 of 5 -> count 3");
        check(classic.countSupport(List.of("bread", "milk")) == 3,
                "support count {bread,milk} = 3 by hand");
        checkClose(classic.countSupport(List.of("bread")) / 5.0, 0.8, "support(bread) = 0.8");

        MiningResult apriori = Apriori.mine(classic, 0.6);
        Map<String, Integer> expected = Map.of(
                "beer", 3, "bread", 4, "diaper", 4, "milk", 4,
                "bread,milk", 3, "bread,diaper", 3, "beer,diaper", 3, "diaper,milk", 3);
        check(apriori.supportByKey().equals(expected),
                "classic frequent itemsets at minsup 0.6 match hand computation: "
                        + apriori.supportByKey());
        check(apriori.supportOf(List.of("bread", "milk", "diaper")).isEmpty(),
                "{bread,milk,diaper} count 2 is infrequent at minsup 0.6");

        List<AssociationRule> rules = RuleGenerator.generate(apriori, classic.size(), 0.0);
        AssociationRule breadToMilk = findRule(rules, List.of("bread"), List.of("milk"));
        check(breadToMilk != null, "rule bread -> milk exists");
        if (breadToMilk != null) {
            checkClose(breadToMilk.support(), 0.6, "support(bread->milk) = 3/5");
            checkClose(breadToMilk.confidence(), 0.75, "confidence(bread->milk) = 3/4");
            checkClose(breadToMilk.lift(), 0.9375, "lift(bread->milk) = 0.75/0.8");
            checkClose(breadToMilk.leverage(), 0.6 - 0.8 * 0.8, "leverage(bread->milk)");
            checkClose(breadToMilk.conviction(), 0.2 / 0.25, "conviction(bread->milk)");
        }
        AssociationRule diaperToBeer = findRule(rules, List.of("diaper"), List.of("beer"));
        check(diaperToBeer != null && Math.abs(diaperToBeer.confidence() - 0.75) < 1e-9,
                "confidence(diaper->beer) = 3/4");
    }

    // ------------------------------------------------------------------
    // Anti-monotone pruning: {a,b} and {a,c} frequent but {b,c} not, so the
    // joined candidate {a,b,c} must be pruned before counting.
    // ------------------------------------------------------------------
    private static void antiMonotonePruning() {
        List<List<String>> previous = List.of(List.of("a", "b"), List.of("a", "c"));
        Apriori.CandidateGeneration generation = Apriori.generateCandidates(previous);
        check(generation.joined() == 1, "join of {a,b},{a,c} forms one candidate");
        check(generation.pruned() == 1, "{a,b,c} pruned: subset {b,c} is infrequent");
        check(generation.candidates().isEmpty(), "no candidate survives the prune");
        check(!Apriori.isViable(List.of("a", "b", "c"), Set.of(List.of("a", "b"), List.of("a", "c"))),
                "isViable rejects candidate with an infrequent subset");
        check(Apriori.isViable(List.of("a", "b", "c"),
                        Set.of(List.of("a", "b"), List.of("a", "c"), List.of("b", "c"))),
                "isViable accepts candidate whose subsets are all frequent");

        // With all three pairs frequent the triple must be generated.
        Apriori.CandidateGeneration full = Apriori.generateCandidates(
                List.of(List.of("a", "b"), List.of("a", "c"), List.of("b", "c")));
        check(full.candidates().equals(List.of(List.of("a", "b", "c"))),
                "all pairs frequent -> {a,b,c} generated exactly once");
        check(full.pruned() == 0, "nothing pruned when all subsets are frequent");
    }

    // ------------------------------------------------------------------
    // The two miners must return identical itemsets with identical counts.
    // ------------------------------------------------------------------
    private static void aprioriEqualsFpGrowth() {
        List<TransactionDataset> datasets = List.of(
                DatasetGenerator.classicExample(),
                DatasetGenerator.syntheticMarketBasket(600, 42L),
                DatasetGenerator.syntheticMarketBasket(300, 7L),
                randomDataset(200, 8, 0.3, 99L),
                randomDataset(150, 6, 0.5, 123L));
        double[] minSupports = {0.05, 0.1, 0.2, 0.4, 0.6};
        for (int d = 0; d < datasets.size(); d++) {
            for (double minsup : minSupports) {
                MiningResult apriori = Apriori.mine(datasets.get(d), minsup);
                MiningResult fp = FpGrowth.mine(datasets.get(d), minsup);
                check(apriori.supportByKey().equals(fp.supportByKey()),
                        "Apriori == FP-Growth on dataset " + d + " at minsup " + minsup
                                + " (" + apriori.frequentItemsets().size() + " itemsets)");
            }
        }
    }

    // ------------------------------------------------------------------
    // Brute-force enumeration of every subset on a small dataset.
    // ------------------------------------------------------------------
    private static void bruteForceAgreement() {
        TransactionDataset dataset = randomDataset(60, 7, 0.4, 2024L);
        double minsup = 0.15;
        int minCount = dataset.minSupportCount(minsup);
        List<String> vocab = dataset.vocabulary();
        Map<String, Integer> brute = new HashMap<>();
        for (int mask = 1; mask < (1 << vocab.size()); mask++) {
            List<String> subset = new ArrayList<>();
            for (int i = 0; i < vocab.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    subset.add(vocab.get(i));
                }
            }
            int count = dataset.countSupport(subset);
            if (count >= minCount) {
                brute.put(String.join(",", subset), count);
            }
        }
        check(Apriori.mine(dataset, minsup).supportByKey().equals(brute),
                "Apriori matches brute-force enumeration (" + brute.size() + " itemsets)");
        check(FpGrowth.mine(dataset, minsup).supportByKey().equals(brute),
                "FP-Growth matches brute-force enumeration");
    }

    // ------------------------------------------------------------------
    // Independence: P(A)=P(B)=1/2, P(A,B)=1/4 -> lift 1, leverage 0.
    // ------------------------------------------------------------------
    private static void independenceMetrics() {
        RuleMetrics.Metrics metrics = RuleMetrics.compute(1, 2, 2, 4);
        checkClose(metrics.support(), 0.25, "independent support = 1/4");
        checkClose(metrics.confidence(), 0.5, "independent confidence = P(B)");
        checkClose(metrics.lift(), 1.0, "lift of independent items is exactly 1");
        checkClose(metrics.leverage(), 0.0, "leverage of independent items is exactly 0");
        checkClose(metrics.conviction(), 1.0, "conviction of independent items is exactly 1");

        // Perfect implication: confidence 1 -> infinite conviction.
        RuleMetrics.Metrics perfect = RuleMetrics.compute(3, 3, 4, 10);
        checkClose(perfect.confidence(), 1.0, "perfect rule confidence = 1");
        check(Double.isInfinite(perfect.conviction()), "perfect rule conviction is infinite");
        checkClose(perfect.lift(), 2.5, "perfect rule lift = 1 / P(C) = 1/0.4");
    }

    // ------------------------------------------------------------------
    // The seeded generator plants known patterns; the miner must find them
    // with high confidence and lift clearly above 1.
    // ------------------------------------------------------------------
    private static void plantedPatternsFound() {
        TransactionDataset dataset = DatasetGenerator.syntheticMarketBasket(600, 42L);
        MiningResult result = Apriori.mine(dataset, 0.08);
        for (Set<String> pattern : DatasetGenerator.PLANTED_PATTERNS.keySet()) {
            List<String> items = pattern.stream().sorted().toList();
            check(result.supportOf(items).isPresent(),
                    "planted pattern " + items + " is frequent at minsup 0.08");
        }
        List<AssociationRule> rules = RuleGenerator.generate(result, dataset.size(), 0.6);
        AssociationRule breadMilk = findRule(rules, List.of("bread"), List.of("milk"));
        check(breadMilk != null && breadMilk.confidence() > 0.7 && breadMilk.lift() > 1.4,
                "bread -> milk recovered with high confidence/lift: " + breadMilk);
        AssociationRule diaperBeer = findRule(rules, List.of("diaper"), List.of("beer"));
        check(diaperBeer != null && diaperBeer.lift() > 1.4,
                "diaper -> beer recovered with lift > 1.4: " + diaperBeer);
        AssociationRule coffeeSugar = findRule(rules, List.of("coffee"), List.of("sugar"));
        check(coffeeSugar != null && coffeeSugar.confidence() > 0.7,
                "coffee -> sugar recovered: " + coffeeSugar);
        check(!rules.isEmpty() && rules.get(0).lift() >= rules.get(rules.size() - 1).lift(),
                "rules sorted by lift descending");
    }

    private static void ruleGenerationSanity() {
        TransactionDataset dataset = DatasetGenerator.syntheticMarketBasket(600, 42L);
        MiningResult result = FpGrowth.mine(dataset, 0.08);
        List<AssociationRule> rules = RuleGenerator.generate(result, dataset.size(), 0.6);
        boolean allConfident = rules.stream().allMatch(r -> r.confidence() >= 0.6);
        check(allConfident, "every generated rule meets minconf 0.6");
        boolean disjoint = rules.stream().allMatch(r -> {
            Set<String> both = new TreeSet<>(r.antecedent());
            return r.consequent().stream().noneMatch(both::contains);
        });
        check(disjoint, "antecedent and consequent are always disjoint");
        boolean countsMatch = rules.stream().allMatch(r -> {
            List<String> union = new ArrayList<>(r.antecedent());
            union.addAll(r.consequent());
            return dataset.countSupport(union) == r.supportCount();
        });
        check(countsMatch, "rule support counts match a direct dataset recount");
    }

    private static void datasetAndParsingEdges() throws Exception {
        // Duplicate items in one basket collapse; whitespace is trimmed.
        TransactionDataset dataset = TransactionDataset.of(List.of(
                List.of(" bread ", "bread", "milk"), List.of("milk")));
        check(dataset.transactions().get(0).equals(Set.of("bread", "milk")),
                "duplicates collapse and items are trimmed");
        check(dataset.minSupportCount(1.0) == 2, "minsup 1.0 needs every transaction");
        check(Apriori.mine(dataset, 1.0).supportByKey().equals(Map.of("milk", 2)),
                "only milk is in every transaction");
        check(FpGrowth.mine(dataset, 1.0).supportByKey().equals(Map.of("milk", 2)),
                "FP-Growth agrees at minsup 1.0");

        // File parsing: comments and blank lines ignored.
        Path temp = Files.createTempFile("baskets", ".txt");
        try {
            Files.writeString(temp, "# comment\n\nbread, milk\nbread, diaper\n");
            TransactionDataset loaded = TransactionDataset.load(temp);
            check(loaded.size() == 2 && loaded.countSupport(List.of("bread")) == 2,
                    "load() parses comma lines, skips comments/blanks");
        } finally {
            Files.deleteIfExists(temp);
        }

        checkThrows(() -> TransactionDataset.of(List.of()),
                "empty dataset rejected");
        checkThrows(() -> TransactionDataset.of(List.of(List.of())),
                "empty transaction rejected");
        checkThrows(() -> dataset.minSupportCount(0.0), "minsup 0 rejected");
        checkThrows(() -> dataset.minSupportCount(1.5), "minsup > 1 rejected");
        checkThrows(() -> RuleMetrics.compute(5, 3, 4, 10),
                "bothCount larger than antecedent rejected");
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    private static TransactionDataset randomDataset(int n, int items, double p, long seed) {
        Random random = new Random(seed);
        List<List<String>> transactions = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            List<String> basket = new ArrayList<>();
            for (int j = 0; j < items; j++) {
                if (random.nextDouble() < p) {
                    basket.add("item" + j);
                }
            }
            if (basket.isEmpty()) {
                basket.add("item0");
            }
            transactions.add(basket);
        }
        return TransactionDataset.of(transactions);
    }

    private static AssociationRule findRule(List<AssociationRule> rules,
                                            List<String> antecedent, List<String> consequent) {
        for (AssociationRule rule : rules) {
            if (rule.antecedent().equals(antecedent) && rule.consequent().equals(consequent)) {
                return rule;
            }
        }
        return null;
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + label);
        }
    }

    private static void checkClose(double actual, double expected, String label) {
        check(Math.abs(actual - expected) < 1e-9,
                label + " (expected " + expected + ", got " + actual + ")");
    }

    private static void checkThrows(Runnable action, String label) {
        boolean threw = false;
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            threw = true;
        }
        check(threw, label);
    }
}
