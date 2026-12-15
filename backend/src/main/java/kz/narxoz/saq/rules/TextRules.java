package kz.narxoz.saq.rules;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Текстовые признаки типичных схем мошенничества (русский и казахский язык).
 * Фразы для каждого правила хранятся в таблице fraud_phrase; стартовый набор — в seed-миграции.
 */
public final class TextRules {

    /** Коды всех текстовых правил — для выпадающего списка в админ-панели. */
    public static final List<String> CODES = List.of(
            "PREPAYMENT_REQUEST", "MESSENGER_REDIRECT", "URGENCY_PRESSURE", "REMOTE_SELLER", "TOO_GOOD_TO_BE_TRUE");

    private TextRules() {
    }

    /** Просьба заплатить до просмотра или получения товара. */
    @Component
    public static class PrepaymentRule extends KeywordRule {
        public PrepaymentRule(PhraseProvider phrases) {
            super("PREPAYMENT_REQUEST", 35, "Требуется оплата до просмотра или получения («%s»)", phrases);
        }
    }

    /** Перевод общения из площадки в мессенджер, где нет защиты и модерации. */
    @Component
    public static class MessengerRedirectRule extends KeywordRule {
        public MessengerRedirectRule(PhraseProvider phrases) {
            super("MESSENGER_REDIRECT", 20, "Продавец уводит общение в мессенджер («%s»)", phrases);
        }
    }

    /** Давление срочностью, чтобы человек не успел проверить. */
    @Component
    public static class UrgencyRule extends KeywordRule {
        public UrgencyRule(PhraseProvider phrases) {
            super("URGENCY_PRESSURE", 15, "Давление срочностью («%s»)", phrases);
        }
    }

    /** Продавец или хозяин «не может встретиться»: в другом городе, за границей. */
    @Component
    public static class RemoteSellerRule extends KeywordRule {
        public RemoteSellerRule(PhraseProvider phrases) {
            super("REMOTE_SELLER", 30, "Продавец недоступен для личной встречи («%s»)", phrases);
        }
    }

    /** Обещания «слишком хорошо, чтобы быть правдой»: гарантии, лёгкий заработок. */
    @Component
    public static class TooGoodToBeTrueRule extends KeywordRule {
        public TooGoodToBeTrueRule(PhraseProvider phrases) {
            super("TOO_GOOD_TO_BE_TRUE", 30, "Нереалистичные обещания («%s»)", phrases);
        }
    }
}
