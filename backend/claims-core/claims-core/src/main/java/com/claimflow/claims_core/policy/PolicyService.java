
package com.claimflow.claims_core.policy;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PolicyService {

    private final PolicyRepository policyRepository;

    public PolicyService(PolicyRepository policyRepository) {
        this.policyRepository = policyRepository;
    }

    @Transactional(readOnly = true)
    public List<Policy> search(
            Long companyId,
            String policyNumber,
            String registration,
            String mobile) {

        if (companyId == null || companyId <= 0) {
            throw new IllegalArgumentException("Valid company ID is required");
        }

        policyNumber = normalize(policyNumber);
        registration = normalize(registration);
        mobile = normalize(mobile);

        if (policyNumber.isEmpty()
                && registration.isEmpty()
                && mobile.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one search field is required");
        }

        return policyRepository.search(
                companyId,
                policyNumber,
                registration,
                mobile);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }
}
