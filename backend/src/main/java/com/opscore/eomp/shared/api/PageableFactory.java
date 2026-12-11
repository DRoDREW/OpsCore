package com.opscore.eomp.shared.api;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

public final class PageableFactory {
    private static final Set<String> ALLOWED_SORTS = Set.of("createdAt", "updatedAt", "name", "assetTag", "submittedAt");

    private PageableFactory() {
    }

    public static Pageable create(int page, int size, String sort, Sort.Direction direction) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_PAGINATION", "Page must be non-negative and size must be 1–100.");
        }
        if (!ALLOWED_SORTS.contains(sort)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "Sort field is not supported.");
        }
        return PageRequest.of(page, size, Sort.by(direction, sort));
    }
}
