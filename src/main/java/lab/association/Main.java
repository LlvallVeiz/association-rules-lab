package lab.association;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Command-line demo: mines the same dataset with Apriori and FP-Growth,
 * verifies that both return identical frequent itemsets, then prints the
 * strongest association rules.
 *
 * <pre>
 * ./demo.sh                                  synthetic baskets, defaults
 * ./demo.sh --classic --minsup 0.6           textbook 5-transaction example
 * ./demo.sh --file examples/market-basket.txt --minsup 0.6 --minconf 0.7
 * ./demo.sh --n 2000 --seed 7 --minsup 0.05 --minconf 0.6 --top 15
 * </pre>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws IOException {
        double minSupport = 0.12;
        double minConfidence = 0.60;
        int transactions = 600;
        long seed = 42L;
        int top = 10;
        boolean classic = false;
        Path file = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--minsup" -> minSupport = Double.parseDouble(next(args, ++i, "--minsup"));
                case "--minconf" -> minConfidence = Double.parseDouble(next(args, ++i, "--minconf"));
                case "--n" -> transactions = Integer.parseInt(next(args, ++i, "--n"));
                case "--seed" -> seed = Long.parseLong(next(args, ++i, "--seed"));
                case "--top" -> top = Integer.parseInt(next(args, ++i, "--top"));
                case "--classic" -> classic = true;
                case "--file" -> file = Path.of(next(args, ++i, "--file"));
                case "--help" -> {
                    printHelp();
                    return;
                }
                default -> throw new IllegalArgumentException("unknown argument: " + args[i]
                        + " (try --help)");
            }
        }

        TransactionDataset dataset;
        String source;
        if (file != null) {
            dataset = TransactionDataset.load(file);
            source = "file " + file;
        } else if (classic) {
            dataset = DatasetGenerator.classicExample();
            source = "classic textbook example";
        } else {
            dataset = DatasetGenerator.syntheticMarketBasket(transactions, seed);
            source = "synthetic market baskets (seed " + seed + ", planted patterns)";
        }

        System.out.printf(Locale.ROOT,
                "Dataset: %s%n  transactions=%d  distinct items=%d  avg basket=%.2f items%n"
                        + "  minsup=%.3f (>= %d transactions)  minconf=%.2f%n%n",
                source, dataset.size(), dataset.vocabulary().size(), dataset.averageBasketSize(),
                minSupport, dataset.minSupportCount(minSupport), minConfidence);

        long aprioriStart = System.nanoTime();
        MiningResult apriori = Apriori.mine(dataset, minSupport);
        double aprioriMs = (System.nanoTime() - aprioriStart) / 1_000_000.0;

        long fpStart = System.nanoTime();
        MiningResult fpGrowth = FpGrowth.mine(dataset, minSupport);
        double fpMs = (System.nanoTime() - fpStart) / 1_000_000.0;

        printResult(apriori, aprioriMs);
        printResult(fpGrowth, fpMs);

        boolean identical = apriori.supportByKey().equals(fpGrowth.supportByKey());
        System.out.printf(Locale.ROOT, "Identical frequent itemsets: %s (%d itemsets, max size %d)%n%n",
                identical ? "YES" : "NO - BUG", apriori.frequentItemsets().size(),
                apriori.maxItemsetSize());
        if (!identical) {
            System.exit(1);
        }

        List<AssociationRule> rules = RuleGenerator.generate(apriori, dataset.size(), minConfidence);
        System.out.printf(Locale.ROOT, "Association rules with confidence >= %.2f: %d total, top %d by lift%n",
                minConfidence, rules.size(), Math.min(top, rules.size()));
        rules.stream().limit(top).forEach(rule -> System.out.println("  " + rule.tableLine()));

        if (file == null && !classic) {
            System.out.println("\nPlanted patterns rediscovered?");
            for (Map.Entry<java.util.Set<String>, Double> pattern
                    : DatasetGenerator.PLANTED_PATTERNS.entrySet()) {
                List<String> items = pattern.getKey().stream().sorted().toList();
                var support = apriori.supportOf(items);
                System.out.printf(Locale.ROOT, "  {%s} planted=%.2f  mined support=%s%n",
                        String.join(", ", items), pattern.getValue(),
                        support.isPresent()
                                ? String.format(Locale.ROOT, "%.3f (%d)",
                                        (double) support.getAsInt() / dataset.size(),
                                        support.getAsInt())
                                : "below minsup");
            }
        }
    }

    private static void printResult(MiningResult result, double elapsedMs) {
        StringBuilder bySize = new StringBuilder();
        for (int size = 1; size <= result.maxItemsetSize(); size++) {
            if (size > 1) {
                bySize.append(", ");
            }
            bySize.append("size ").append(size).append(": ").append(result.countOfSize(size));
        }
        System.out.printf(Locale.ROOT, "%s: %d frequent itemsets (%s)%n  %d %s, %d %s, %.2f ms%n",
                result.algorithm(), result.frequentItemsets().size(), bySize,
                result.workUnits(), result.workLabel(),
                result.secondaryUnits(), result.secondaryLabel(), elapsedMs);
    }

    private static String next(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException(flag + " needs a value");
        }
        return args[index];
    }

    private static void printHelp() {
        System.out.println("""
                Association Rules Lab - Apriori vs FP-Growth from scratch

                Usage: ./demo.sh [options]
                  --minsup <0..1>   minimum support fraction   (default 0.12)
                  --minconf <0..1>  minimum rule confidence    (default 0.60)
                  --n <int>         synthetic transactions     (default 600)
                  --seed <long>     synthetic dataset seed     (default 42)
                  --top <int>       rules to print             (default 10)
                  --classic         use the 5-transaction textbook example
                  --file <path>     load transactions (one per line, comma-separated)
                  --help            this text""");
    }
}
