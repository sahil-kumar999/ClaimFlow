
package com.claimflow.claims_core;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.Branch;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.claim.*;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.domain.*;
import com.claimflow.claims_core.policy.Policy;
import com.claimflow.claims_core.policy.PolicyRepository;
import com.claimflow.claims_core.security.CurrentUserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private ClaimEventRepository eventRepository;

    @Mock
    private PolicyRepository policyRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private AppUserRepository userRepository;

    @Mock
    private ClaimNumbers claimNumbers;

    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private ClaimService claimService;

    private AppUser actor;
    private Policy policy;
    private Branch branch;

    @BeforeEach
    void setUp() {
        actor = new AppUser();
        actor.setId(1L);
        actor.setCompanyId(1L);
        actor.setRole(Role.CLAIMS_MANAGER);

        policy = new Policy();
        policy.setId(10L);
        policy.setCompanyId(1L);
        policy.setBranchId(5L);
        policy.setCoverType(CoverType.COMPREHENSIVE);
        policy.setStartDate(LocalDate.of(2026, 1, 1));
        policy.setEndDate(LocalDate.of(2026, 12, 31));

        branch = new Branch();
        branch.setId(5L);
        branch.setCompanyId(1L);
        branch.setCode("PNQ");

        when(currentUserService.requireCompany(1L))
                .thenReturn(actor);

        when(policyRepository.findByIdAndCompanyId(10L, 1L))
                .thenReturn(Optional.of(policy));
    }

    private RegisterClaimRequest validRequest(LocalDate lossDate) {
        return new RegisterClaimRequest(
                1L,
                10L,
                lossDate,
                lossDate.plusDays(1),
                "MH12AB1234",
                VehicleClass.CAR,
                1200,
                BigDecimal.ZERO,
                null,
                "Vehicle accident",
                null,
                SettlementMode.CASHLESS
        );
    }

    @Test
    void registersClaimWhenPolicyIsInForceOnDateOfLoss() {

        when(branchRepository.findByIdAndCompanyId(5L, 1L))
                .thenReturn(Optional.of(branch));

        when(claimNumbers.next(anyLong(), anyLong(), anyString()))
                .thenReturn(1);

        when(claimRepository.save(any(Claim.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Claim result = claimService.register(
                validRequest(LocalDate.of(2026, 6, 15)));

        assertNotNull(result);
        assertEquals(Stage.REGISTERED, result.getStage());
        assertEquals(LocalDate.of(2026, 6, 15), result.getDateOfLoss());

        verify(claimRepository).save(any(Claim.class));
    }

    @Test
    void rejectsClaimWhenPolicyIsNotInForceOnDateOfLoss() {

        RegisterClaimRequest request =
                validRequest(LocalDate.of(2025, 12, 31));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> claimService.register(request)
        );

        assertEquals(
                "Policy was not in force on the date of loss.",
                exception.getMessage()
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }
}
