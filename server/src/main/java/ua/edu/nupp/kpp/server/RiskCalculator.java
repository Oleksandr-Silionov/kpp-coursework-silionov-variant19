package ua.edu.nupp.kpp.server;

public final class RiskCalculator {

    private RiskCalculator() {
    }

    public static double calculate(double f1, double f2, double f3) {
        validate(f1, "F1");
        validate(f2, "F2");
        validate(f3, "F3");

        return 0.40 * f1 + 0.35 * f2 + 0.25 * f3;
    }

    private static void validate(double value, String factor) {
        if (!Double.isFinite(value) || value < 0 || value > 100) {
            throw new IllegalArgumentException(
                    factor + " має бути в діапазоні від 0 до 100"
            );
        }
    }
}