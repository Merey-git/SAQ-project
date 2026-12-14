package kz.narxoz.saq.ml;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;
import kz.narxoz.saq.rules.PaymentRequestRule;
import kz.narxoz.saq.service.RiskScorer;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** A bounded checking workflow: learned text model + existing evidence + next checks.
 * It is not a conversational or self-training language model.
 */
@Service
public class ListingAgent {
    private final TrainedTextModel model;
    private final CarPriceModel prices;

    public ListingAgent(TrainedTextModel model, CarPriceModel prices) {
        this.model = model;
        this.prices = prices;
    }

    public Assessment analyze(ListingData listing, RiskScorer.Assessment rules) {
        var prediction = model.predict(listing.fullText());
        var market = prices.compare(listing);
        boolean disagreement = prediction.score() != null
                && (prediction.score() >= 50) != (rules.score() >= 50);
        List<String> actions = new ArrayList<>();
        if (market != null && "BELOW_REFERENCE".equals(market.status())) {
            actions.add("Цена ниже исторического диапазона похожих автомобилей. Уточните состояние, пробег, комплектацию и причину скидки; это не доказательство мошенничества.");
        }
        if (prediction.score() == null) {
            actions.add("Добавьте подробное описание: модели недостаточно знакомых слов для оценки.");
        } else if (disagreement) {
            actions.add("Модель и правила расходятся. Нужна ручная проверка объявления.");
        }
        if (rules.score() >= 50 || (prediction.score() != null && prediction.score() >= 50)) {
            actions.add("Не переводите деньги до проверки продавца и предмета сделки.");
        }
        actions.add(switch (listing.category()) {
            case RENTAL -> "Осмотрите жильё и проверьте документы собственника до подписания договора.";
            case CAR -> "Проверьте VIN, документы владельца и автомобиль на независимом СТО.";
            case GOODS -> "Проверьте товар при получении; оформляйте доставку внутри площадки.";
            case SERVICES -> "Проверьте исполнителя и договор; согласуйте оплату за выполненные этапы.";
        });
        actions.add("Не передавайте коды из SMS и CVV банковской карты.");
        return new Assessment(prediction, disagreement, actions,
                model.datasetDescription() + " Модель обучена на сообщениях, её качество на объявлениях не проверено. "
                        + "Балл не является подтверждённой вероятностью мошенничества. Низкий балл не гарантирует безопасность.", market,
                rules.signals().stream().filter(s -> PaymentRequestRule.CODE.equals(s.code())).findFirst().orElse(null), false);
    }

    public Assessment analyzeMessage(String text) {
        var prediction = model.predict(text);
        var warning = PaymentRequestRule.messageRisk(text).orElse(null);
        boolean subwordAlert = model.similarToScam(text);
        List<String> actions = new ArrayList<>();
        if (warning != null) {
            actions.add("Прервите операцию и проверьте запрос независимо от собеседника.");
        } else if (subwordAlert) {
            actions.add("Независимо проверьте отправителя и цель запроса до любых действий.");
        } else if (prediction.score() == null) {
            actions.add("Модели недостаточно знакомых слов. Проверьте отправителя через официальный канал.");
        } else if (prediction.score() >= 40 && prediction.score() <= 60) {
            actions.add("Оценка неоднозначна. Уточните, что именно просит собеседник, и проверьте его личность.");
        } else if (prediction.score() > 60) {
            actions.add("Есть сходство с подозрительными сообщениями. Не переходите по ссылке и не переводите деньги без проверки.");
        } else {
            actions.add("Низкая оценка не подтверждает подлинность сообщения. Проверьте отправителя самостоятельно.");
        }
        actions.add("Откройте приложение организации самостоятельно или свяжитесь с ней по номеру с официального сайта.");
        actions.add("Не сообщайте коды из SMS, пароль и CVV карты. Не устанавливайте приложения по просьбе незнакомцев.");
        return new Assessment(prediction, false, actions, model.datasetDescription()
                + " Небольшая исследовательская выборка; возможны ошибки. Это не проверка личности отправителя.", null, warning, subwordAlert);
    }

    public record Assessment(TrainedTextModel.Prediction model, boolean disagreement,
                             List<String> nextSteps, String limitation, CarPriceModel.Estimate market, RiskSignal warning,
                             boolean subwordAlert) { }
}
