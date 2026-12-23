# Design

## Layout

```
src/main/java/lab/association/
  Itemset.java             itemset + support count, canonical sorted form
  TransactionDataset.java  immutable transactions, file loading, minsup math
  DatasetGenerator.java    seeded synthetic baskets + classic example
  Apriori.java             join + anti-monotone prune + level-wise counting
  FpGrowth.java            FP-tree, header table, conditional pattern bases
  MiningResult.java        frequent itemsets + per-algorithm work counters
  RuleMetrics.java         support/confidence/lift/leverage/conviction
  AssociationRule.java     one rule with its measures
  RuleGenerator.java       subset splits of frequent itemsets, ranked by lift
  Main.java                CLI demo comparing both miners
tests/lab/association/
  AssociationRulesTest.java  self-contained harness, no JUnit
examples/market-basket.txt   the classic example as a loadable file
```

## Decisions

**No external dependencies.** Everything is plain Java 21 compiled with
`javac`. The test harness is a `main` method with its own assertion counter,
so `./run_tests.sh` works anywhere a JDK 21 exists.

**Canonical itemsets.** Items are always stored sorted and deduplicated
(`Itemset`, and transactions in `TransactionDataset`). Equality, map keys
(`bread,butter,milk`), candidate joins, and rule subset lookups all rely on
this one representation, which removes a whole class of ordering bugs.

**Determinism.** The synthetic generator uses a seeded `java.util.Random`
and insertion-ordered maps (`LinkedHashMap`) for planted patterns and
background probabilities, because iteration order decides which random draw
each pattern receives. Same seed, same dataset, same numbers in the README,
on any JVM. Rule sorting ends with an alphabetical tie-breaker for the same
reason.

**Work counters instead of a fake benchmark.** `MiningResult` carries two
labelled counters per algorithm: candidates counted / pruned for Apriori,
FP-tree nodes visited / conditional trees built for FP-Growth. On a
600-transaction dataset, wall-clock time mostly measures JVM class loading
and JIT warm-up, so the demo prints elapsed milliseconds for curiosity but
the README draws conclusions only from the counters and the identical-output
check.

**Rules never rescan the dataset.** `RuleGenerator` reads subset supports
from the mining result. Anti-monotonicity guarantees those subsets are
frequent and therefore present; if one were missing (a miner bug), the rule
is skipped rather than fabricated from a guessed count.

**Validation at the boundary.** Empty datasets, empty transactions, blank
or comma-containing item names, and `minsup` outside `(0, 1]` are rejected
with `IllegalArgumentException`. `minSupportCount` subtracts a 1e-9 epsilon
before ceiling so an exact fraction like 0.6 x 5 does not round up to 4
through binary floating point.

## Complexity notes

- Apriori: one dataset scan per itemset level; candidate counting is
  `O(candidates x transactions x basket size)` with the naive
  `containsAll` check used here. Production implementations use hash trees
  or tidlists; at lab scale the naive scan keeps the code honest and short.
- FP-Growth: two dataset scans to build the tree, then recursion over
  conditional trees. Memory is proportional to the number of FP-tree nodes,
  which shrinks with prefix sharing.
- Rule generation: a frequent itemset of size `k` yields `2^k - 2` candidate
  rules, so very large itemsets dominate the rule count (426 rules at
  `minsup 0.08` vs 50 at `minsup 0.12` on the default dataset).

## Known limitations

- Itemsets and rules are held in memory; no streaming or disk-based mining.
- Only boolean presence is modelled — quantities, prices, and timestamps in
  a basket are ignored, as in the original papers.
- No closed/maximal itemset compression, so low `minsup` produces many
  redundant rules that differ by one item.
- The synthetic dataset is a teaching fixture with planted patterns, not
  evidence about real shoppers.
