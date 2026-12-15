package kz.narxoz.saq.model;

public enum RiskLevel {
    LOW("Низкий"),
    MEDIUM("Средний"),
    HIGH("Высокий");

    private final String label;

    RiskLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static RiskLevel fromScore(int score) {
        if (score >= 60) {
            return HIGH;
        }
        if (score >= 30) {
            return MEDIUM;
        }
        return LOW;
    }
}
