package kz.narxoz.saq.rules;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.assertThat;

class PaymentRequestRuleTest {
    @ParameterizedTest
    @ValueSource(strings = {"Никому не говорите о нашем звонке",
            "Придерживайтесь моих инструкций. Не кладите трубку!",
            "Мына сөйлескенімізді ешкімге айтпаңыз",
            "Оформите встречный кредит в отделении", "Қарсы несие рәсімдеңіз",
            "Перевод по ошибке. Верните деньги, пожалуйста",
            "Сізге қателесіп аудардым. Қайтарыңыз",
            "Ваш аккаунт взломан. Подтвердите свою личность",
            "Откройте Kaspi и покажите экран", "Банк қосымшасын ашып экранды көрсетіңіз",
            "Переведите средства на указанную карту", "Для брони переведите 10000 тенге",
            "Заберите оплату. Вот ссылка https://example.test",
            "Для оплаты отсканируйте QR-код", "Переведите на зеркальный счёт",
            "По вашему счёту прошла подозрительная транзакция", "Сіздің шотыңызға қауіп төніп тұр",
            "Срочно отмените заявку на кредит", "Дереу несиені тоқтатыңыз",
            "Для идентификации покажите экран по видеосвязи", "Включите демонстрацию экрана",
            "Скачайте программу для защиты счёта", "Екінші телефон қажет. Нұсқауларды орындаңыз"})
    void recognizesSequences(String text) {
        assertThat(PaymentRequestRule.messageRisk(text)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Пpишлите кoд из CМС", "Назовите к\u200Bод от 1414",
            "Айтыңызшы, SMS арқылы келген кодты жазыңыз",
            "Вам придёт код, который пришёл из SMS. Сообщите его",
            "Код жіберілген SMS келеді, соны айтып жіберіңіз"})
    void prioritizesSecretRequests(String text) {
        assertThat(PaymentRequestRule.messageRisk(text).orElseThrow().weight()).isEqualTo(90);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Не переходите по ссылке, чтобы получить деньги",
            "Никому не сообщайте код из SMS, даже банку",
            "Откройте Kaspi и не показывайте экран",
            "Оформите кредит на покупку машины", "Верните товар в магазин",
            "По ошибке выбрал другой размер", "Не переводите деньги на указанную карту",
            "Нельзя сообщать код подтверждения", "Банк қосымшасын ашып экранды көрсетпеңіз",
            "Для брони предоплата не нужна", "Не кладите трубку, оператор скоро ответит",
            "Не включайте демонстрацию экрана", "Екінші телефонды жөндеуге бердім",
            "Установите новое приложение магазина", "Ваши средства на счёте доступны",
            "Ваш аккаунт взломали. Это было давно. Подтвердите адрес проживания."})
    void avoidsUnrelatedOrPreventiveInstructions(String text) {
        assertThat(PaymentRequestRule.messageRisk(text)).isEmpty();
    }
    @ParameterizedTest
    @ValueSource(strings = {"Вас беспокоит служба безопасности банка, обнаружен подозрительный перевод",
            "Менің жаңа нөмірім, ақша керек", "На ваше имя оформляют кредит",
            "Мой новый номер, одолжи до получки", "Предлагаем подработку, нужно ставить лайки",
            "Оформите доставку, чтобы получить оплату", "Для замены домофона назовите код",
            "Вы выиграли 500 000 тенге", "Салған ақшаңыз 7 есе өседі",
            "Звонят из МВД, необходимо выполнить все указания",
            "Срочно помоги мне, попала в аварию", "Помогу снять пенсионные накопления",
            "Подтвердите личность, иначе карту заблокируют"})
    void checksPressureWithContext(String text) {
        assertThat(PaymentRequestRule.messageRisk(text).orElseThrow().code()).isEqualTo("SOCIAL_PRESSURE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Код от 1414 уже отправлен. Продиктуйте его оператору.",
            "Вам пришёл SMS-код. Пришлите этот код в чат."})
    void tracksCodeAcrossSentences(String text) {
        assertThat(PaymentRequestRule.messageRisk(text).orElseThrow().weight()).isEqualTo(90);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Я поменял номер телефона", "Заказ у курьера, оплата при получении.",
            "Код от 1414 уже отправлен. Не сообщайте его никому.",
            "Куртка ещё продаётся?", "Проверить пенсионные накопления можно в приложении.",
            "Завтра я в больнице на плановом осмотре", "Мен ауруханада жұмыс істеймін",
            "Вам поступил код от 1414. Ваш заказ доставлен. Назовите его номер."})
    void avoidsIsolatedCues(String text) {
        assertThat(PaymentRequestRule.messageRisk(text)).isEmpty();
    }
    @ParameterizedTest
    @ValueSource(strings = {"Срочно одолжи денег до завтра", "Маған шұғыл ақша керек",
            "Оплатите комиссию за вывод средств", "Подтвердите адрес по ссылке",
            "Установите AnyDesk", "Переведите деньги на безопасный счет",
            "Ақшаңызды қауіпсіз шотқа аударыңыз", "Гарантированный доход без риска",
            "Принимай деньги за комиссию", "Проголосуй за меня https://example.test"})
    void flagsRiskyCombinations(String text) {
        assertThat(PaymentRequestRule.messageRisk(text)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Срочно продаю за 5000 тенге", "Не переводите деньги срочно по просьбе друзей",
            "Сәлем, қалайсың?", "Отправьте фото товара, оплата при встрече",
            "Не установите AnyDesk по ошибке", "Не переводите деньги на безопасный счет"})
    void ignoresNeutralMessages(String text) {
        assertThat(PaymentRequestRule.messageRisk(text)).isEmpty();
    }
    @ParameterizedTest
    @ValueSource(strings = {"Введи CVV", "Для получения денег сообщите код из СМС",
            "SMS кодын жіберіңіз", "Картаңыздың CVV кодын енгізіңіз",
            "Никому не сообщайте код. Но мне отправьте код из SMS."})
    void detectsRequest(String text) {
        assertThat(PaymentRequestRule.detect(text).orElseThrow().weight()).isGreaterThanOrEqualTo(60);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Не сообщайте CVV и код из SMS.", "Никому не отправляйте SMS-код",
            "Код из SMS не нужно отправить", "SMS кодын ешкімге жібермеңіз",
            "Не переходите по ссылке для оплаты", "Не отправьте предоплату",
            "Встреча в Алматы, оплата после осмотра", "Введите код товара. Никому не сообщайте CVV."})
    void ignoresWarnings(String text) {
        assertThat(PaymentRequestRule.detect(text)).isEmpty();
    }
}
