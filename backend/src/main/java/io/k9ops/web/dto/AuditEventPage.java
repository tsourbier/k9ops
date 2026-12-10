package io.k9ops.web.dto;

import io.k9ops.application.PageResult;
import io.k9ops.domain.audit.AuditEvent;
import java.util.List;

public record AuditEventPage(List<AuditEventDto> items, int page, int size, long total) {

    public static AuditEventPage from(PageResult<AuditEvent> page) {
        return new AuditEventPage(page.items().stream().map(AuditEventDto::from).toList(),
                page.page(), page.size(), page.total());
    }
}
