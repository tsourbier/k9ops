package io.k9ops.domain.shared;

public class NotFoundException extends DomainException {

    public NotFoundException(String message) {
        super(ErrorCodes.NOT_FOUND, message);
    }
}
