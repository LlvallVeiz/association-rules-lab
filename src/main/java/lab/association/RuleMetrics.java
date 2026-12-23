package lab.association;

/**
 * The interest measures of an association rule, computed from raw counts.
 * Kept separate from rule generation so the formulas can be unit-tested
 * directly against hand-computed values, including the independence case
 * where lift must be exactly 1 and leverage exactly 0.
 */
public final class RuleMetrics {

    private RuleMetrics() {
    }

    /** All measures for one rule, bundled. */
    public record Metrics(double support, double confidence, double lift,
                          double leverage, double conviction) {
    }

    /**
     * @param bothCount       transactions containing antecedent and consequent
     * @param antecedentCount transactions containing the antecedent
     * @param consequentCount transactions containing the consequent
     * @param transactionCount total transactions N
     */
    public static Metrics compute(int bothCount, int antecedentCount,
                                  int consequentCount, int transactionCount) {
        if (transactionCount <= 0) {
            throw new IllegalArgumentException("transactionCount must be > 0");
        }
        if (antecedentCount <= 0 || consequentCount <= 0) {
            throw new IllegalArgumentException("antecedent/consequent counts must be > 0");
        }
        if (bothCount < 0 || bothCount > Math.min(antecedentCount, consequentCount)) {
            throw new IllegalArgumentException("bothCount out of range: " + bothCount);
        }
        double support = (double) bothCount / transactionCount;
        double antecedentSupport = (double) antecedentCount / transactionCount;
        double consequentSupport = (double) consequentCount / transactionCount;
        double confidence = (double) bothCount / antecedentCount;
        double lift = confidence / consequentSupport;
        double leverage = support - antecedentSupport * consequentSupport;
        double conviction;
        if (confidence >= 1.0) {
            conviction = consequentSupport >= 1.0 ? 1.0 : Double.POSITIVE_INFINITY;
        } else {
            conviction = (1.0 - consequentSupport) / (1.0 - confidence);
        }
        return new Metrics(support, confidence, lift, leverage, conviction);
    }
}
