package lab.association;

import java.util.List;
import java.util.Locale;

/**
 * One association rule {@code antecedent -> consequent} with its interest
 * measures. All fractions are relative to the transaction count N:
 *
 * <ul>
 *   <li><b>support</b> = P(A and C)</li>
 *   <li><b>confidence</b> = P(C | A) = support(A and C) / support(A)</li>
 *   <li><b>lift</b> = confidence / P(C); 1.0 means independence</li>
 *   <li><b>leverage</b> = P(A and C) - P(A) * P(C); 0 means independence</li>
 *   <li><b>conviction</b> = (1 - P(C)) / (1 - confidence);
 *       infinite when confidence is 1 and the consequent is not universal</li>
 * </ul>
 */
public record AssociationRule(
        List<String> antecedent,
        List<String> consequent,
        int supportCount,
        double support,
        double confidence,
        double lift,
        double leverage,
        double conviction) {

    public AssociationRule {
        antecedent = List.copyOf(antecedent);
        consequent = List.copyOf(consequent);
        if (antecedent.isEmpty() || consequent.isEmpty()) {
            throw new IllegalArgumentException("both sides of a rule must be non-empty");
        }
    }

    /** {@code {bread} -> {butter, milk}} */
    public String describe() {
        return "{" + String.join(", ", antecedent) + "} -> {"
                + String.join(", ", consequent) + "}";
    }

    /** One fixed-width line for the demo table. */
    public String tableLine() {
        String convictionText = Double.isInfinite(conviction)
                ? "inf"
                : String.format(Locale.ROOT, "%.3f", conviction);
        return String.format(Locale.ROOT,
                "%-42s supp=%.3f (%4d)  conf=%.3f  lift=%.3f  lev=%+.4f  conv=%s",
                describe(), support, supportCount, confidence, lift, leverage, convictionText);
    }
}
