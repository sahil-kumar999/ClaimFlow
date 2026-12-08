
package com.claimflow.claims_core.policy;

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

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping("/search")
    public ResponseEntity<List<Policy>> search(
            @RequestParam Long companyId,
            @RequestParam(required = false) String policyNumber,
            @RequestParam(required = false) String registration,
            @RequestParam(required = false) String mobile) {

        List<Policy> policies = policyService.search(
                companyId,
                policyNumber,
                registration,
                mobile);

        return ResponseEntity.ok(policies);
    }
}
