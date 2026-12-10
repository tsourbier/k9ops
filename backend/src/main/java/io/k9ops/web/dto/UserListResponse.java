package io.k9ops.web.dto;

import io.k9ops.application.PageResult;
import java.util.List;

public record UserListResponse(List<UserDto> items, int page, int size, long total) {

    public static UserListResponse from(PageResult<?> page) {
        return new UserListResponse(page.items().stream()
                .map(item -> UserDto.from((io.k9ops.domain.identity.User) item))
                .toList(), page.page(), page.size(), page.total());
    }
}
