# Association Rules Lab

Association rule mining from first principles in Java 21: **Apriori** and
**FP-Growth** implemented from scratch (no ML libraries, no external
dependencies), run side by side on the same market-basket data, and verified
to return identical frequent itemsets. Rules are scored with support,
confidence, lift, leverage, and conviction, and a seeded synthetic dataset
with planted co-purchase patterns checks that the miners rediscover
structure that was deliberately hidden in the data.

Built by [Muhammad Rivaldy Pratama](https://github.com/LlvallVeiz) (LlvallVeiz).

## Headline results (verified run, default settings)

Dataset: 600 synthetic baskets, seed 42, 16 distinct items, average basket
4.31 items. `minsup = 0.12` (at least 72 transactions), `minconf = 0.60`.

| | Apriori | FP-Growth |
|---|---|---|
| Frequent itemsets | 53 (size 1: 14, size 2: 28, size 3: 10, size 4: 1) | 53 (identical) |
| Work done | 127 candidates counted, 24 pruned by anti-monotonicity | 2,553 FP-tree nodes visited, 18 conditional FP-trees built, 0 candidates generated |

Both miners return exactly the same 53 itemsets with the same support
counts — the demo checks this and exits non-zero if they ever disagree.
From those itemsets, 50 rules reach confidence >= 0.60. Strongest by lift:

```
{pasta} -> {cheese, tomato}   supp=0.217 (130)  conf=0.726  lift=3.228  lev=+0.1495
{cheese, tomato} -> {pasta}   supp=0.217 (130)  conf=0.963  lift=3.228  lev=+0.1495
{diaper} -> {beer}            supp=0.252 (151)  conf=0.848  lift=2.624  lev=+0.1557
{coffee} -> {sugar}           supp=0.280 (168)  conf=0.796  lift=2.232  lev=+0.1546
{bread} -> {milk}             supp=0.345 (207)  conf=0.784  lift=1.852  lev=+0.1587
```

All four planted patterns are recovered as frequent itemsets:

| Planted pattern | Planted rate | Mined support |
|---|---|---|
| {bread, butter, milk} | 0.35 | 0.332 (199/600) |
| {coffee, sugar} | 0.30 | 0.280 (168/600) |
| {beer, diaper} | 0.25 | 0.252 (151/600) |
| {cheese, pasta, tomato} | 0.22 | 0.217 (130/600) |

Wall-clock milliseconds are printed by the demo but not reported here: on 600
transactions they mostly measure JVM warm-up, so the work counters above are
the honest comparison.

## The classic example, by hand

`--classic` runs the five-transaction textbook dataset (bread / milk /
diaper / beer / eggs / cola). At `minsup 0.6` both miners find 8 frequent
itemsets, and the rules expose why confidence alone misleads:

- `{beer} -> {diaper}`: confidence 1.000, lift 1.250, conviction infinite.
- `{bread} -> {milk}`: confidence 0.750, but lift 0.938 — milk's support is
  0.8, so bread buyers buy milk slightly *less* often than average.

Every number in this example is asserted in the test harness against
hand-computed values.

## Theory in brief

- **Support** `P(A)` — fraction of transactions containing itemset A.
- **Confidence** `P(C | A)` — how often the consequent follows the antecedent.
- **Lift** `confidence / P(C)` — 1.0 is independence; above 1 is genuine
  co-occurrence beyond the base rate (Brin et al., 1997).
- **Leverage** `P(A,C) - P(A)P(C)` — absolute excess co-occurrence; 0 is
  independence.
- **Conviction** `(1 - P(C)) / (1 - confidence)` — infinite for a perfect
  rule whose consequent is not universal.

**Apriori** (Agrawal & Srikant, 1994) grows itemsets level by level. Support
is anti-monotone — every subset of a frequent itemset is frequent — so any
candidate with an infrequent subset is pruned before counting. **FP-Growth**
(Han, Pei & Yin, 2000) skips candidates entirely: transactions are compressed
into an FP-tree (frequent items first, shared prefixes stored once), and each
item is mined recursively through its conditional pattern base. Background
and citations: [docs/RESEARCH.md](docs/RESEARCH.md). Design decisions:
[docs/DESIGN.md](docs/DESIGN.md).

## Build, run, test

Requires **JDK 21** (`javac`/`java` on PATH, or set `JAVA_HOME`). No build
tool and no dependencies — plain `javac` via the included scripts or Makefile.

```bash
./run_tests.sh     # 76 checks, exits non-zero on failure
./demo.sh          # synthetic baskets, defaults above
./demo.sh --classic --minsup 0.6 --minconf 0.7
./demo.sh --file examples/market-basket.txt --minsup 0.6 --minconf 0.7
./demo.sh --n 2000 --seed 7 --minsup 0.05 --minconf 0.6 --top 15
./demo.sh --help   # all options
make test          # same as run_tests.sh
make demo          # same as demo.sh
```

If your JDK 21 is not on PATH: `JAVA_HOME=/path/to/jdk-21 ./demo.sh`.

Options: `--minsup`, `--minconf`, `--n`, `--seed`, `--top`, `--classic`,
`--file` (one transaction per line, comma-separated items, `#` comments).

## What the tests verify

76 checks in a self-contained harness (no JUnit), including:

- Hand-computed support/confidence/lift/leverage/conviction on the classic
  example.
- Anti-monotone pruning: `{a,b}` + `{a,c}` frequent but `{b,c}` infrequent
  means candidate `{a,b,c}` is pruned before counting.
- Apriori == FP-Growth (same itemsets, same counts) on 5 datasets x 5
  minimum-support values, plus agreement with brute-force subset enumeration
  on a small dataset.
- Independence gives lift exactly 1, leverage 0, conviction 1; a perfect
  rule gives infinite conviction.
- All planted patterns are found, with `bread -> milk`, `diaper -> beer`,
  and `coffee -> sugar` recovered at high confidence and lift.
- Rule support counts match a direct recount; parsing and validation edges
  (duplicate items, comments, invalid `minsup`) behave as documented.

## Project layout

```
src/main/java/lab/association/   Itemset, TransactionDataset, DatasetGenerator,
                                 Apriori, FpGrowth, MiningResult, RuleMetrics,
                                 AssociationRule, RuleGenerator, Main (CLI)
tests/lab/association/           AssociationRulesTest (harness)
examples/market-basket.txt       classic example as a loadable file
docs/RESEARCH.md                 background, measures, references
docs/DESIGN.md                   decisions, complexity, limitations
run_tests.sh / demo.sh / Makefile
```

## Skills

Java 21, association rule mining, Apriori, FP-Growth / FP-tree, frequent
itemset mining, market-basket analysis, lift / leverage / conviction,
combinatorial pruning (anti-monotonicity), recursive conditional pattern
bases, seeded synthetic data generation, hand-verified unit testing without
frameworks, CLI design.

## Limitations

- In-memory only; no streaming, quantities, prices, or timestamps — boolean
  item presence, as in the original papers.
- No closed/maximal itemset compression, so low `minsup` yields many
  near-duplicate rules (426 rules at `minsup 0.08` vs 50 at `0.12`).
- Apriori candidate counting is a naive dataset scan per level (no hash tree
  or tidlists); fine at lab scale, not a production miner.
- The synthetic baskets are a teaching fixture with planted patterns, not
  evidence about real shoppers. Association is not causation: a high-lift
  rule describes co-occurrence, not why it happens.

## License

MIT — see [LICENSE](LICENSE).
