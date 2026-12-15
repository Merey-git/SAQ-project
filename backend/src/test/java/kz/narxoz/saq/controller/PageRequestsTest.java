package kz.narxoz.saq.controller;

import kz.narxoz.saq.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageRequestsTest {

    private static final Set<String> FIELDS = Set.of("createdAt", "title");

    @Test
    void parsesSortAndAddsStableTieBreaker() {
        var pageable = PageRequests.of(2, 20, "title,asc", FIELDS, "createdAt,desc");

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("title").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(pageable.getSort().getOrderFor("id")).isNotNull();
    }

    @Test
    void rejectsUnknownSortFieldAndTooLargePage() {
        assertThatThrownBy(() -> PageRequests.of(0, 10, "passwordHash,asc", FIELDS, "createdAt,desc"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PageRequests.of(0, 500, null, FIELDS, "createdAt,desc"))
                .isInstanceOf(ApiException.class);
    }
}
