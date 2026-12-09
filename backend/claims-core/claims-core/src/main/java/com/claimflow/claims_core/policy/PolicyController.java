package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.security.CurrentUserService;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/policies")
public class PolicyController {

    private final PolicyService policyService;
    private final CurrentUserService currentUserService;

    public PolicyController(PolicyService policyService, CurrentUserService currentUserService) {
        this.policyService = policyService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/search")
    public ResponseEntity<List<PolicyDto>> search(
            @RequestParam Long companyId,
            @RequestParam(required = false) String policyNumber,
            @RequestParam(required = false) String registration,
            @RequestParam(required = false) String mobile) {
        var user = currentUserService.requireCompany(companyId);
        return ResponseEntity.ok(PolicyDto.from(policyService.search(
                user.getCompanyId(),
                policyNumber,
                registration,
                mobile)));
    }
}
