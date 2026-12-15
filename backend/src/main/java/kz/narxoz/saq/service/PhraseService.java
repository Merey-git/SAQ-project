package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.AdminDtos.PhraseRequest;
import kz.narxoz.saq.dto.AdminDtos.PhraseResponse;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.entity.FraudPhrase;
import kz.narxoz.saq.exception.ApiException;
import kz.narxoz.saq.repository.FraudPhraseRepository;
import kz.narxoz.saq.rules.TextNormalizer;
import kz.narxoz.saq.rules.TextRules;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Словарь фраз текстовых правил: CRUD для администратора. */
@Service
public class PhraseService {

    private final FraudPhraseRepository repository;
    private final DbPhraseProvider provider;
    private final Clock clock;

    public PhraseService(FraudPhraseRepository repository, DbPhraseProvider provider, Clock clock) {
        this.repository = repository;
        this.provider = provider;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<PhraseResponse> list(String ruleCode, String q, Pageable pageable) {
        String rule = ruleCode == null || ruleCode.isBlank() ? null : ruleCode;
        return PageResponse.of(repository.search(rule, TextNormalizer.normalize(q), pageable), PhraseService::toResponse);
    }

    @Transactional(readOnly = true)
    public PhraseResponse get(Long id) {
        return toResponse(load(id));
    }

    @Transactional
    public PhraseResponse create(PhraseRequest request) {
        String rule = requireKnownRule(request.ruleCode());
        String phrase = TextNormalizer.normalize(request.phrase());
        if (repository.existsByRuleCodeAndPhrase(rule, phrase)) {
            throw ApiException.conflict("Такая фраза у этого правила уже есть");
        }
        FraudPhrase saved = repository.save(new FraudPhrase(rule, phrase, request.language(),
                request.active() == null || request.active(), clock.instant()));
        provider.invalidate();
        return toResponse(saved);
    }

    @Transactional
    public PhraseResponse update(Long id, PhraseRequest request) {
        FraudPhrase entity = load(id);
        String rule = requireKnownRule(request.ruleCode());
        String phrase = TextNormalizer.normalize(request.phrase());
        if (repository.existsByRuleCodeAndPhraseAndIdNot(rule, phrase, id)) {
            throw ApiException.conflict("Такая фраза у этого правила уже есть");
        }
        entity.setRuleCode(rule);
        entity.setPhrase(phrase);
        entity.setLanguage(request.language());
        if (request.active() != null) {
            entity.setActive(request.active());
        }
        provider.invalidate();
        return toResponse(entity);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(load(id));
        provider.invalidate();
    }

    private static String requireKnownRule(String ruleCode) {
        if (!TextRules.CODES.contains(ruleCode)) {
            throw ApiException.badRequest("Неизвестное текстовое правило: " + ruleCode);
        }
        return ruleCode;
    }

    private FraudPhrase load(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Фраза"));
    }

    static PhraseResponse toResponse(FraudPhrase p) {
        return new PhraseResponse(p.getId(), p.getRuleCode(), p.getPhrase(), p.getLanguage(), p.isActive(),
                p.getCreatedAt());
    }
}
