package kz.narxoz.saq.rules;

import kz.narxoz.saq.model.ListingData;
import kz.narxoz.saq.model.RiskSignal;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Use the strongest matching request once, even if the message repeats it. */
@Component
public class PaymentRequestRule implements RiskRule {
    public static final String CODE = "UNSAFE_PAYMENT_REQUEST";
    private static final Pattern SECRET = unicodePattern(
            "\\b(?:[cс]\\s*v\\s*[vcс]2?|otp|(?:sms|смс)[ -]*(?:арқылы келген )?код\\p{L}*"
            + "|код\\p{L}*[ -]+(?:(?:из|в|от) )?(?:sms|смс|1414)|1414[- ](?:тен |от )?код\\p{L}*|код подтверждения|одноразовый код"
            + "|три цифры (?:на обороте|с обратной стороны)|растау код\\p{L}*"
            + "|код\\p{L}*,? (?:который |что )?(?:приш[её]л|прид[её]т|получили|жіберілген).{0,28}(?:sms|смс|1414)"
            + "|(?:sms|смс|1414)\\p{L}* (?:келген|түскен) код\\p{L}*|кодовое слово|пин[ -]?код\\p{L}*)\\b");
    private static final Pattern ASK = unicodePattern(
            "\\b(?:(?:введи|сообщи|продиктуй|отправь|отправляй|пришли|перешли|напиши|назови|укажи|передай|скинь)(?:те)?"
            + "|ввести|сообщить|продиктовать|отправить|переслать|назвать|диктуйте|скажите|скажи|жазыңыз|айтшы|жіберіңіз|жібер|жіберші|енгізіңіз|енгіз|айтыңыз|айта сал|хабарлаңыз)\\b");
    private static final Pattern LINK = unicodePattern("ссылк|сілтеме|https?://|www\\.|\\bqr(?:[ -]?код)?\\b");
    private static final Pattern PAYMENT = unicodePattern("оплат|оплач|получ\\p{L}* (?:деньги|средства|перевод)|(?:деньги|средства) (?:поступят|зачислятся)|төлем|төле|ақша\\p{L}* алу");
    private static final Pattern VISIT = unicodePattern("\\b(?:перейди|переходи|перейти|пройди|нажми|открой|отсканируй|сканируй|өтіңіз|өтіп|басыңыз|сканерлеңіз)");
    private static final Pattern ADVANCE = unicodePattern("предоплат|задаток|аванс\\b|за бронь|алдын ала төлем");
    private static final Pattern TRANSFER = unicodePattern("\\b(?:переведи|переводи|отправь|отправляй|внеси|скинь|оплати|аударыңыз|жіберіңіз)(?:те)?\\b");
    private static final Pattern NEGATION = unicodePattern("\\b(?:не|нельзя|запрещено) (?:никому |надо |нужно |следует |стоит |рекомендуем |пытайтесь |вздумайте )?$");
    private static final Pattern PRESSURE = unicodePattern("срочно|немедленно|прямо сейчас|шұғыл|тез арада|қатты қажет");
    private static final Pattern MONEY = unicodePattern("деньг|денег|тенге|тысяч|ақша|теңге|мың|₸");
    private static final Pattern BORROW = unicodePattern("одолжи|пришли|скинь|займи|нужны|выручи|жіберші|салшы|керек|қарызға бер");
    private static final Pattern FEE = unicodePattern("комисси|дополнительн\\S* платеж|комиссияны");
    private static final Pattern RELEASE = unicodePattern("вывод|разблокиров|активир|шешіп алу|ақша шығару");
    private static final Pattern IDENTITY = unicodePattern("подтверд\\S* (?:адрес|данные|личность)|обнов\\S* адрес|деректер\\S* раста|мекенжай\\S* раста");
    private static final Pattern WARNING = unicodePattern("не (?:платите|переводите|отправляйте|переходите)|остерегайтесь|алаяқтардан сақ|өтпеңіз|жібермеңіз");

    private static final Pattern REMOTE = unicodePattern("anydesk|teamviewer|rustdesk|удал[её]нн\\S* доступ|қашықтан басқар|демонстраци\\p{L}* экрана|экранды бөлісу|\\.apk\\b");
    private static final Pattern INSTALL = unicodePattern("установи|скачай|включи|предоставь|открой|орнатыңыз|жүктеңіз|қосыңыз");
    private static final Pattern SAFE = unicodePattern("(?:безопасн|резервн|защищ[её]нн|зеркальн|страховочн)\\S* (?:сч[её]т|ячейк)|(?:қауіпсіз|уақытша|айна|резервтік) (?:шот|есепшот)");
    private static final Pattern MOVE = unicodePattern("перевести|перевед|перечисл|отправ|аудар|салу керек");
    private static final Pattern RETURNS = unicodePattern("прибыл|доход|заработ|табыс|пайда");
    private static final Pattern GUARANTEE = unicodePattern("гарантирован|без риск|100 ?%|влож\\S* вдвое|тәуекелсіз|кепілдік");
    private static final Pattern PARCEL = unicodePattern("посылк|отправлени|сәлемдеме");
    private static final Pattern ADDRESS = unicodePattern("неверн\\S* адрес|неполн\\S* адрес|уточн\\S* адрес|не может быть доставлен|мекенжай\\S* (?:толық емес|қате)");
    private static final Pattern REWARD = unicodePattern("выигр|приз\\b|компенсаци|ұтыс|өтемақы|сыйлық");
    private static final Pattern VOTE = unicodePattern("проголосуй|отдай\\S* голос|дауыс бер");
    private static final Pattern ACCOUNT = unicodePattern("карт\\S* в аренду|аренд\\S* карт|карта\\S* жалға|приним\\S* (?:деньги|переводы)");
    private static final Pattern COMMISSION = unicodePattern("процент|комисси|вознаграждени|оплат|пайыз|сыйақы");

    // Fold lookalikes only inside Cyrillic words so Latin brands and SMS stay intact.
    private static final Pattern MIXED = unicodePattern("\\p{L}+");
    private static final Pattern CYRILLIC = unicodePattern("\\p{IsCyrillic}");
    private static String normalize(String text) {
        String input = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("\\p{Cf}", "").replaceAll("(?U)\\s+", " ")
                .replaceAll("(?U)\\b[sѕ][mм][sѕ]\\b", "sms");
        return MIXED.matcher(input).replaceAll(m -> !CYRILLIC.matcher(m.group()).find() ? m.group() : m.group()
                .replace('a','а').replace('c','с').replace('e','е').replace('o','о')
                .replace('p','р').replace('x','х').replace('k','к').replace('y','у'));
    }

    public static Optional<RiskSignal> messageRisk(String text) {
        String value = normalize(text);
        var request = detectNormalized(value);
        if (request.isPresent()) return request;
        for (String part : value.split("[!?;]|\\.\\s+")) {
            if (WARNING.matcher(part).find()) continue;
            if (REMOTE.matcher(part).find() && requested(INSTALL, part))
                return caution("Вас просят установить программу, показать экран или дать удалённый доступ. Проверьте, кто отправил запрос.");
            if (SAFE.matcher(part).find() && requested(MOVE, part))
                return caution("Предлагают перевести средства на специальный счёт. Проверьте запрос напрямую в банке.");
            if (RETURNS.matcher(part).find() && GUARANTEE.matcher(part).find())
                return caution("Обещают доход с гарантией или без риска. Проверьте условия до перевода.");
            if (PARCEL.matcher(part).find() && ADDRESS.matcher(part).find())
                return caution("Сообщают о проблеме с адресом посылки. Проверьте статус заказа в приложении службы доставки.");
            if (REWARD.matcher(part).find() && LINK.matcher(part).find() && requested(VISIT, part))
                return caution("Предлагают получить выплату или приз по ссылке. Проверьте источник предложения.");
            if (requested(VOTE, part) && LINK.matcher(part).find())
                return caution("Просят перейти по ссылке для голосования. Свяжитесь с отправителем другим способом.");
            if (ACCOUNT.matcher(part).find() && COMMISSION.matcher(part).find())
                return caution("В тексте упоминается использование карты для чужих переводов за вознаграждение. Проверьте предложение.");
            if (PRESSURE.matcher(part).find() && MONEY.matcher(part).find()
                    && (requested(BORROW, part) || requested(TRANSFER, part)))
                return caution("Вас торопят с переводом денег. Перезвоните человеку по знакомому номеру и уточните просьбу.");
            if (FEE.matcher(part).find() && RELEASE.matcher(part).find() && PAYMENT.matcher(part).find())
                return caution("Перед доступом к деньгам упоминается платёж. Проверьте условия напрямую у организации.");
            if (IDENTITY.matcher(part).find() && LINK.matcher(part).find())
                return caution("Предлагают подтвердить данные по ссылке. Проверьте запрос в приложении организации.");
        }
        return SocialPressure.detect(value);
    }

    private static Optional<RiskSignal> caution(String reason) {
        return Optional.of(new RiskSignal("SUSPICIOUS_REQUEST", 45, reason));
    }

    private static Pattern unicodePattern(String expression) {
        return Pattern.compile(expression, Pattern.UNICODE_CHARACTER_CLASS);
    }

    @Override public String code() { return CODE; }

    @Override public Optional<RiskSignal> evaluate(ListingData listing, ListingContext context) {
        // Existing listing rules already score advance payment.
        return detect(listing.fullText()).filter(signal -> signal.weight() > 35);
    }

    private static boolean requested(Pattern action, String clause) {
        var match = action.matcher(clause);
        while (match.find()) {
            String before = clause.substring(0, match.start());
            if (!NEGATION.matcher(before).find()) return true;
        }
        return false;
    }

    public static Optional<RiskSignal> detect(String text) {
        return detectNormalized(normalize(text));
    }

    private static Optional<RiskSignal> detectNormalized(String normalized) {
        RiskSignal caution = null;
        boolean priorCode = false;
        for (String clause : normalized.split("(?U)[.!?;]|\\bно\\b|\\bбірақ\\b")) {
            if (clause.isBlank()) continue;
            boolean mentionsCode = SECRET.matcher(clause).find();
            if ((mentionsCode || priorCode && REFERENCE.matcher(clause).find()) && requested(ASK, clause)) {
                return Optional.of(new RiskSignal(CODE, 90,
                        "В тексте просят ввести или передать секретный код. Не сообщайте CVV и коды из SMS собеседнику и не вводите их по присланной ссылке."));
            }
            priorCode = mentionsCode;
            if (LINK.matcher(clause).find() && PAYMENT.matcher(clause).find() && requested(VISIT, clause)) {
                caution = new RiskSignal(CODE, 45,
                        "Для оплаты или получения денег предлагают открыть ссылку. Проверьте заказ в официальном приложении.");
            } else if (caution == null && ADVANCE.matcher(clause).find() && requested(TRANSFER, clause)) {
                caution = new RiskSignal(CODE, 35,
                        "Вас просят заплатить заранее. Проверьте товар или жильё и продавца до перевода.");
            }
        }
        return Optional.ofNullable(caution);
    }

    private static final Pattern REFERENCE = unicodePattern("\\b(?:его|этот код|код|оны|соны|кодты)\\b");
}
