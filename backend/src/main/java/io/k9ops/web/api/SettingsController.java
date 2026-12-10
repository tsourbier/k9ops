package io.k9ops.web.api;

import io.k9ops.application.policy.SettingsUpdate;
import io.k9ops.application.policy.SystemPolicyService;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.web.dto.SettingsDto;
import io.k9ops.web.dto.SettingsUpdateRequest;
import io.k9ops.web.dto.SingleOperatorModeRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/settings")
public class SettingsController {

    private final SystemPolicyService policyService;

    public SettingsController(SystemPolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping
    public SettingsDto get() {
        return SettingsDto.from(policyService.get());
    }

    @PutMapping
    public SettingsDto update(@Valid @RequestBody SettingsUpdateRequest request) {
        SettingsUpdate update = new SettingsUpdate(
                request.mfaRequiredForPrivilegedRoles(),
                request.auditRetentionDays(),
                request.checkRetentionDays(),
                request.findingStaleAfterSeconds(),
                request.findingRetentionDays(),
                request.sbomStaleAfterSeconds(),
                request.ephemeralResourceRetentionDays(),
                request.pushReportingIntervalSeconds(),
                request.pushReportingIntervalSeconds() != null,
                request.version());
        return SettingsDto.from(policyService.update(update));
    }

    @PostMapping("/single-operator-mode")
    public SettingsDto setSingleOperatorMode(@Valid @RequestBody SingleOperatorModeRequest request) {
        SystemPolicy policy = policyService.setSingleOperatorMode(request.enabled(), request.confirmation(),
                request.version());
        return SettingsDto.from(policy);
    }
}
