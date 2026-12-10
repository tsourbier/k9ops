package io.k9ops.web.dto;

public record UserCreateResponse(UserDto user, String temporaryPassword) {
}
