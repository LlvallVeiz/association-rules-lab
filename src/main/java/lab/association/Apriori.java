package lab.association;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Apriori frequent-itemset mining (Agrawal &amp; Srikant, 1994), from scratch.
 *
 * <p>The engine is the anti-monotone property of support: every subset of a
 * frequent itemset is frequent, so if any (k-1)-subset of a candidate is
 * infrequent, the candidate cannot be frequent and is pruned <em>before</em>
 * it is ever counted against the dataset. Candidates of size k are formed by
 * joining pairs of frequent (k-1)-itemsets that share their first k-2 items,
 * then pruned, then counted with one scan of the transactions per level.
 */
public final class Apriori {

    private Apriori() {
    }

    /** Outcome of one candidate-generation step, kept for tests and reporting. */
    public record CandidateGeneration(List<List<String>> candidates, int joined, int pruned) {
    }

    public static MiningResult mine(TransactionDataset dataset, double minSupport) {
        int minCount = dataset.minSupportCount(minSupport);
        List<Itemset> allFrequent = new ArrayList<>();
        long candidatesCounted = 0;
        long candidatesPruned = 0;

        // Level 1: count single items.
        Map<String, Integer> singleCounts = new HashMap<>();
        for (Set<String> transaction : dataset.transactions()) {
            for (String item : transaction) {
                singleCounts.merge(item, 1, Integer::sum);
            }
        }
        List<List<String>> previousLevel = new ArrayList<>();
        for (String item : dataset.vocabulary()) {
            int count = singleCounts.getOrDefault(item, 0);
            if (count >= minCount) {
                previousLevel.add(List.of(item));
                allFrequent.add(new Itemset(List.of(item), count));
            }
        }

        // Levels 2..k: join, prune, count, keep the frequent ones.
        while (previousLevel.size() >= 2) {
            CandidateGeneration generation = generateCandidates(previousLevel);
            candidatesPruned += generation.pruned();
            if (generation.candidates().isEmpty()) {
                break;
            }
            candidatesCounted += generation.candidates().size();
            Map<List<String>, Integer> counts = countCandidates(dataset, generation.candidates());
            List<List<String>> nextLevel = new ArrayList<>();
            for (List<String> candidate : generation.candidates()) {
                int count = counts.getOrDefault(candidate, 0);
                if (count >= minCount) {
                    nextLevel.add(candidate);
                    allFrequent.add(new Itemset(candidate, count));
                }
            }
            previousLevel = nextLevel;
        }

        return new MiningResult("Apriori", allFrequent,
                candidatesCounted, "candidates counted",
                candidatesPruned, "candidates pruned by anti-monotonicity");
    }

    /**
     * Joins frequent (k-1)-itemsets into size-k candidates and prunes any
     * candidate with an infrequent (k-1)-subset. Input itemsets must be
     * sorted internally; the join only merges pairs sharing a (k-2) prefix,
     * which is enough because both parents are subsets of the child.
     */
    public static CandidateGeneration generateCandidates(List<List<String>> previousFrequent) {
        if (previousFrequent.isEmpty()) {
            return new CandidateGeneration(List.of(), 0, 0);
        }
        int k = previousFrequent.get(0).size() + 1;
        Set<List<String>> previousSet = new HashSet<>(previousFrequent);
        List<List<String>> candidates = new ArrayList<>();
        int joined = 0;
        int pruned = 0;
        for (int i = 0; i < previousFrequent.size(); i++) {
            for (int j = i + 1; j < previousFrequent.size(); j++) {
                List<String> a = previousFrequent.get(i);
                List<String> b = previousFrequent.get(j);
                if (!sharePrefix(a, b, k - 2)) {
                    continue;
                }
                TreeSet<String> union = new TreeSet<>(a);
                union.addAll(b);
                if (union.size() != k) {
                    continue;
                }
                joined++;
                List<String> candidate = List.copyOf(union);
                if (isViable(candidate, previousSet)) {
                    candidates.add(candidate);
                } else {
                    pruned++;
                }
            }
        }
        return new CandidateGeneration(candidates, joined, pruned);
    }

    /**
     * Anti-monotone check: a candidate is viable only if <em>every</em>
     * (k-1)-subset of it is frequent.
     */
    public static boolean isViable(List<String> candidate, Set<List<String>> previousFrequent) {
        for (int drop = 0; drop < candidate.size(); drop++) {
            List<String> subset = new ArrayList<>(candidate);
            subset.remove(drop);
            if (!previousFrequent.contains(subset)) {
                return false;
            }
        }
        return true;
    }

    private static boolean sharePrefix(List<String> a, List<String> b, int prefixLength) {
        for (int i = 0; i < prefixLength; i++) {
            if (!a.get(i).equals(b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static Map<List<String>, Integer> countCandidates(
            TransactionDataset dataset, List<List<String>> candidates) {
        Map<List<String>, Integer> counts = new HashMap<>();
        for (List<String> candidate : candidates) {
            counts.put(candidate, 0);
        }
        for (Set<String> transaction : dataset.transactions()) {
            for (List<String> candidate : candidates) {
                if (transaction.containsAll(candidate)) {
                    counts.merge(candidate, 1, Integer::sum);
                }
            }
        }
        return counts;
    }
}
