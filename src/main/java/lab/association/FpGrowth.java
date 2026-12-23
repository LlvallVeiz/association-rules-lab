package lab.association;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * FP-Growth frequent-itemset mining (Han, Pei &amp; Yin, 2000), from scratch.
 *
 * <p>Instead of generating candidates, FP-Growth compresses the dataset into
 * an FP-tree: transactions are filtered to frequent items, sorted by
 * descending item frequency, and inserted into a prefix tree whose nodes
 * carry counts. Shared prefixes are stored once, so the tree is usually far
 * smaller than the raw data. Mining then works item by item from the least
 * frequent: for each item, its <em>conditional pattern base</em> (the prefix
 * paths above every node of that item, weighted by node counts) is turned
 * into a smaller conditional FP-tree and mined recursively with the item
 * appended to the suffix. No candidate is ever generated or counted against
 * the dataset.
 */
public final class FpGrowth {

    private FpGrowth() {
    }

    /** One FP-tree node. The root has a {@code null} item. */
    private static final class Node {
        final String item;
        int count;
        final Node parent;
        final Map<String, Node> children = new LinkedHashMap<>();
        Node next; // next node with the same item, via the header table

        Node(String item, Node parent) {
            this.item = item;
            this.parent = parent;
        }
    }

    /** An FP-tree plus its header table: item -> (total count, first node). */
    private static final class FpTree {
        final Node root = new Node(null, null);
        final Map<String, Integer> headerCounts = new LinkedHashMap<>();
        final Map<String, Node> headerFirst = new HashMap<>();
        final Map<String, Node> headerLast = new HashMap<>();
        int nodeCount;

        void insert(List<String> items, int weight) {
            Node current = root;
            for (String item : items) {
                Node child = current.children.get(item);
                if (child == null) {
                    child = new Node(item, current);
                    current.children.put(item, child);
                    nodeCount++;
                    Node last = headerLast.get(item);
                    if (last == null) {
                        headerFirst.put(item, child);
                    } else {
                        last.next = child;
                    }
                    headerLast.put(item, child);
                }
                child.count += weight;
                headerCounts.merge(item, weight, Integer::sum);
                current = child;
            }
        }
    }

    /** Mutable counters threaded through the recursion for honest reporting. */
    private static final class Stats {
        long nodesVisited;
        long conditionalTrees;
    }

    public static MiningResult mine(TransactionDataset dataset, double minSupport) {
        int minCount = dataset.minSupportCount(minSupport);

        // First scan: frequent single items and their counts.
        Map<String, Integer> singleCounts = new HashMap<>();
        for (Set<String> transaction : dataset.transactions()) {
            for (String item : transaction) {
                singleCounts.merge(item, 1, Integer::sum);
            }
        }
        List<String> frequentItems = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : singleCounts.entrySet()) {
            if (entry.getValue() >= minCount) {
                frequentItems.add(entry.getKey());
            }
        }
        // Descending frequency (ties alphabetical) maximises prefix sharing.
        frequentItems.sort(Comparator
                .comparingInt((String item) -> singleCounts.get(item)).reversed()
                .thenComparing(Comparator.naturalOrder()));
        Map<String, Integer> rank = new HashMap<>();
        for (int i = 0; i < frequentItems.size(); i++) {
            rank.put(frequentItems.get(i), i);
        }

        // Second scan: build the FP-tree.
        FpTree tree = new FpTree();
        for (Set<String> transaction : dataset.transactions()) {
            List<String> items = new ArrayList<>();
            for (String item : transaction) {
                if (rank.containsKey(item)) {
                    items.add(item);
                }
            }
            items.sort(Comparator.comparingInt(rank::get));
            if (!items.isEmpty()) {
                tree.insert(items, 1);
            }
        }

        List<Itemset> frequent = new ArrayList<>();
        Stats stats = new Stats();
        mineTree(tree, List.of(), minCount, frequent, stats);

        return new MiningResult("FP-Growth", frequent,
                stats.nodesVisited, "FP-tree nodes visited",
                stats.conditionalTrees, "conditional FP-trees built");
    }

    /**
     * Mines one (conditional) FP-tree: for each header item, emit
     * {@code suffix + item} with the item's total count, then recurse on the
     * conditional tree built from that item's pattern base.
     */
    private static void mineTree(FpTree tree, List<String> suffix, int minCount,
                                 List<Itemset> out, Stats stats) {
        // Least frequent first: their conditional trees stay smallest.
        List<String> items = new ArrayList<>(tree.headerCounts.keySet());
        items.sort(Comparator
                .comparingInt((String item) -> tree.headerCounts.get(item))
                .thenComparing(Comparator.naturalOrder()));

        for (String item : items) {
            List<String> pattern = new ArrayList<>(suffix);
            pattern.add(item);
            out.add(new Itemset(pattern, tree.headerCounts.get(item)));

            // Conditional pattern base: prefix path above each node of item.
            List<List<String>> basePaths = new ArrayList<>();
            List<Integer> baseWeights = new ArrayList<>();
            for (Node node = tree.headerFirst.get(item); node != null; node = node.next) {
                stats.nodesVisited++;
                List<String> path = new ArrayList<>();
                for (Node up = node.parent; up != null && up.item != null; up = up.parent) {
                    path.add(up.item);
                    stats.nodesVisited++;
                }
                if (!path.isEmpty()) {
                    basePaths.add(path);
                    baseWeights.add(node.count);
                }
            }
            if (basePaths.isEmpty()) {
                continue;
            }

            // Conditional item counts; keep only items still frequent here.
            Map<String, Integer> conditionalCounts = new HashMap<>();
            for (int i = 0; i < basePaths.size(); i++) {
                for (String pathItem : basePaths.get(i)) {
                    conditionalCounts.merge(pathItem, baseWeights.get(i), Integer::sum);
                }
            }
            List<String> conditionalItems = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : conditionalCounts.entrySet()) {
                if (entry.getValue() >= minCount) {
                    conditionalItems.add(entry.getKey());
                }
            }
            if (conditionalItems.isEmpty()) {
                continue;
            }
            conditionalItems.sort(Comparator
                    .comparingInt((String it) -> conditionalCounts.get(it)).reversed()
                    .thenComparing(Comparator.naturalOrder()));
            Map<String, Integer> rank = new HashMap<>();
            for (int i = 0; i < conditionalItems.size(); i++) {
                rank.put(conditionalItems.get(i), i);
            }

            FpTree conditionalTree = new FpTree();
            for (int i = 0; i < basePaths.size(); i++) {
                List<String> path = new ArrayList<>();
                for (String pathItem : basePaths.get(i)) {
                    if (rank.containsKey(pathItem)) {
                        path.add(pathItem);
                    }
                }
                path.sort(Comparator.comparingInt(rank::get));
                if (!path.isEmpty()) {
                    conditionalTree.insert(path, baseWeights.get(i));
                }
            }
            if (conditionalTree.nodeCount > 0) {
                stats.conditionalTrees++;
                mineTree(conditionalTree, pattern, minCount, out, stats);
            }
        }
    }
}
