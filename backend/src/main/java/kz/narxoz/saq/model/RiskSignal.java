package kz.narxoz.saq.model;

/**
 * Один сработавший признак риска.
 *
 * @param code   машинный код правила, например PRICE_BELOW_MARKET
 * @param weight вклад в риск от 1 до 100
 * @param reason объяснение для пользователя
 */
public record RiskSignal(String code, int weight, String reason) {

    public RiskSignal {
        if (weight < 1 || weight > 100) {
            throw new IllegalArgumentException("weight must be in 1..100, got " + weight);
        }
    }
}
