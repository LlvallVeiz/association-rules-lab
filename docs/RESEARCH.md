# Research notes

Association rule mining asks a deceptively simple question: which items show
up together more often than chance would predict? The field grew out of
market-basket analysis — a retailer with millions of receipts wants to know
that customers who buy diapers also tend to buy beer — but the same machinery
is used for web clickstreams, medical co-occurrence, and recommender systems.

## The two-step decomposition

Every approach in this lab follows the decomposition from the original
papers:

1. **Frequent itemset mining.** Find every itemset whose *support* (the
   fraction of transactions containing it) reaches a threshold `minsup`.
2. **Rule generation.** Split each frequent itemset into antecedent and
   consequent in every possible way, and keep splits whose *confidence*
   `P(consequent | antecedent)` reaches `minconf`.

Step 2 is cheap once step 1 is done, because anti-monotonicity guarantees
every subset of a frequent itemset is frequent, so all counts needed for the
metrics are already known. Step 1 is where the combinatorics explode: with
16 items there are 65,535 non-empty subsets, and with 1,000 items the subset
space is astronomically larger than any dataset. Both algorithms here are
strategies for avoiding that enumeration.

## Apriori and anti-monotonicity

Agrawal & Srikant (1994) observed that support is *anti-monotone* (also
called downward closed): if an itemset is frequent, all of its subsets are
frequent; equivalently, if any subset is infrequent, every superset is
infrequent too. Apriori exploits this level by level. Frequent itemsets of
size `k-1` are joined into candidates of size `k`, any candidate with an
infrequent `(k-1)`-subset is pruned without ever touching the data, and the
survivors are counted in one scan of the transactions.

The weakness is visible in the demo numbers: even with pruning, Apriori
still generates and counts candidates (127 counted, 24 pruned on the default
dataset) and rescans the dataset once per level. At low `minsup` the
candidate count explodes — try `./demo.sh --minsup 0.05` and compare.

## FP-Growth and the FP-tree

Han, Pei & Yin (2000) removed candidate generation entirely. Transactions
are filtered to frequent items, sorted by descending item frequency, and
inserted into a prefix tree (the FP-tree) whose nodes carry counts. Because
frequent items come first, transactions share long prefixes and the tree is
typically far smaller than the raw data. Mining proceeds from the least
frequent item: the prefix paths above that item's nodes form its
*conditional pattern base*, which is compressed into a smaller conditional
FP-tree and mined recursively. The dataset itself is scanned only twice.

On the default dataset FP-Growth builds 18 conditional FP-trees and visits
2,553 tree nodes, generating zero candidates, and returns exactly the same
53 frequent itemsets as Apriori. (Wall-clock times on 600 transactions are
dominated by JVM warm-up, so this lab reports work counters, not a speed
benchmark.)

## Interest measures beyond confidence

Confidence alone is misleading: a rule `A -> B` can have high confidence
simply because B is everywhere. Brin, Motwani & Silverstein (1997) proposed
*lift* (they called it interest) to correct for the base rate:
`lift = confidence / P(B)`. Lift 1 means independence, above 1 means A and B
co-occur more than chance, below 1 means they repel each other. This lab
also reports:

- **Leverage** `P(A,B) - P(A)P(B)` — the absolute excess co-occurrence;
  0 under independence. Unlike lift it favours common itemsets.
- **Conviction** `(1 - P(B)) / (1 - confidence)` — how much more often the
  rule would be wrong if A and B were independent; infinite for a perfect
  rule whose consequent is not universal.

The classic textbook example shows why this matters: `bread -> milk` has
confidence 0.75, which sounds strong, but lift 0.938 — milk is so common
(support 0.8) that bread buyers are actually slightly *less* likely than
average to buy it.

## References

- R. Agrawal and R. Srikant. "Fast Algorithms for Mining Association Rules."
  *Proceedings of the 20th International Conference on Very Large Data
  Bases (VLDB)*, 1994.
- J. Han, J. Pei, and Y. Yin. "Mining Frequent Patterns without Candidate
  Generation." *Proceedings of the 2000 ACM SIGMOD International Conference
  on Management of Data*, 2000.
- S. Brin, R. Motwani, and C. Silverstein. "Beyond Market Baskets: Generalizing
  Association Rules to Correlations." *Proceedings of the 1997 ACM SIGMOD
  International Conference on Management of Data*, 1997.
- J. Han and M. Kamber. *Data Mining: Concepts and Techniques* — source of
  the five-transaction bread/milk/diaper/beer example used in the tests.

No DOIs are listed because they were not verified while writing this lab;
the venue and year above are the well-established citations for these works.
