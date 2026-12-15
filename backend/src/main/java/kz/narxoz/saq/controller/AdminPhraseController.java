package kz.narxoz.saq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.narxoz.saq.config.OpenApiConfig;
import kz.narxoz.saq.dto.AdminDtos.PhraseRequest;
import kz.narxoz.saq.dto.AdminDtos.PhraseResponse;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.rules.TextRules;
import kz.narxoz.saq.service.PhraseService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/admin/phrases")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Админ: словарь фраз", description = "Фразы текстовых правил (ADMIN)")
public class AdminPhraseController {

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "ruleCode", "phrase");

    private final PhraseService phraseService;

    public AdminPhraseController(PhraseService phraseService) {
        this.phraseService = phraseService;
    }

    @GetMapping("/rules")
    @Operation(summary = "Коды текстовых правил для выпадающего списка")
    public List<String> ruleCodes() {
        return TextRules.CODES;
    }

    @GetMapping
    public PageResponse<PhraseResponse> list(@RequestParam(required = false) String ruleCode,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size,
                                             @RequestParam(required = false) String sort) {
        return phraseService.list(ruleCode, q, PageRequests.of(page, size, sort, SORT_FIELDS, "ruleCode,asc"));
    }

    @GetMapping("/{id}")
    public PhraseResponse get(@PathVariable Long id) {
        return phraseService.get(id);
    }

    @PostMapping
    @Operation(summary = "Добавить фразу. Сразу начинает влиять на проверки")
    public ResponseEntity<PhraseResponse> create(@Valid @RequestBody PhraseRequest request) {
        PhraseResponse created = phraseService.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/{id}")
    public PhraseResponse update(@PathVariable Long id, @Valid @RequestBody PhraseRequest request) {
        return phraseService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        phraseService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
