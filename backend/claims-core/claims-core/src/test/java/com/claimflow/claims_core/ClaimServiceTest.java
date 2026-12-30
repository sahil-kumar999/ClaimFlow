
package com.claimflow.claims_core;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.Branch;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.claim.ClaimEventRepository;
import com.claimflow.claims_core.claim.ClaimNumbers;
import com.claimflow.claims_core.claim.ClaimRepository;
import com.claimflow.claims_core.claim.ClaimService;
import com.claimflow.claims_core.claim.RegisterClaimRequest;
import com.claimflow.claims_core.claim.TransitionClaimRequest;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.document.ClaimDocument;
import com.claimflow.claims_core.document.ClaimDocumentRepository;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.domain.VehicleClass;
import com.claimflow.claims_core.domain.SettlementMode;
import com.claimflow.claims_core.policy.Policy;
import com.claimflow.claims_core.policy.PolicyRepository;
import com.claimflow.claims_core.security.CurrentUserService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private ClaimEventRepository eventRepository;

    @Mock
    private ClaimDocumentRepository documentRepository;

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
        actor.setUsername("manager");
        actor.setRole(Role.CLAIMS_MANAGER);
        actor.setActive(true);

        policy = new Policy();
        policy.setId(10L);
        policy.setCompanyId(1L);
        policy.setBranchId(5L);
        policy.setCoverType(
                com.claimflow.claims_core.domain.CoverType.COMPREHENSIVE);
        policy.setStartDate(LocalDate.of(2026, 1, 1));
        policy.setEndDate(LocalDate.of(2026, 12, 31));

        branch = new Branch();
        branch.setId(5L);
        branch.setCompanyId(1L);
        branch.setCode("PNQ");

        when(currentUserService.requireCompany(1L))
                .thenReturn(actor);

        lenient().when(policyRepository.findByIdAndCompanyId(10L, 1L))
        .thenReturn(Optional.of(policy));
    }

    private RegisterClaimRequest validRequest(LocalDate dateOfLoss) {

        return new RegisterClaimRequest(
                1L,
                10L,
                dateOfLoss,
                LocalDate.of(2026, 6, 15),
                "MH12AB1234",
                VehicleClass.CAR,
                1500,
                BigDecimal.ZERO,
                null,
                "Accident damage",
                "Test Garage",
                SettlementMode.CASHLESS
        );
    }

    @Test
    void registersClaimWhenPolicyIsInForce() {

        LocalDate dateOfLoss = LocalDate.of(2026, 6, 10);

        when(branchRepository.findByIdAndCompanyId(5L, 1L))
                .thenReturn(Optional.of(branch));

        when(claimNumbers.next(anyLong(), anyLong(), anyString()))
                .thenReturn(1);

        when(claimRepository.save(any(Claim.class)))
                .thenAnswer(invocation -> {
                    Claim claim = invocation.getArgument(0);
                    claim.setId(100L);
                    return claim;
                });

        Claim result = claimService.register(validRequest(dateOfLoss));

        assertNotNull(result);
        assertEquals(Stage.REGISTERED, result.getStage());
        assertEquals(1L, result.getCompanyId());
        assertEquals(10L, result.getPolicyId());

        verify(claimRepository).save(any(Claim.class));
        verify(eventRepository).save(any());
    }

    @Test
    void rejectsClaimWhenPolicyIsNotInForce() {

        LocalDate dateOfLoss = LocalDate.of(2025, 12, 31);

        assertThrows(
                ApiException.class,
                () -> claimService.register(validRequest(dateOfLoss))
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }

    @Test
    void rejectsApprovalWhenRequiredDocumentsAreMissing() {

        Claim claim = new Claim();
        claim.setId(100L);
        claim.setCompanyId(1L);
        claim.setBranchId(5L);
        claim.setStage(Stage.ASSESSED);

        when(claimRepository.lock(100L, 1L))
                .thenReturn(Optional.of(claim));

        when(documentRepository.findByClaimIdOrderByUploadedAtAsc(100L))
                .thenReturn(List.of());

        TransitionClaimRequest request =
                new TransitionClaimRequest(
                        Stage.APPROVED,
                        null,
                        null
                );

        assertThrows(
                ApiException.class,
                () -> claimService.transition(1L, 100L, request)
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }

    @Test
    void approvesClaimWhenAllRequiredDocumentsArePresent() {

        Claim claim = new Claim();
        claim.setId(100L);
        claim.setCompanyId(1L);
        claim.setBranchId(5L);
        claim.setStage(Stage.ASSESSED);

        when(claimRepository.lock(100L, 1L))
                .thenReturn(Optional.of(claim));

        List<ClaimDocument> documents = List.of(
                document(DocType.DRIVING_LICENCE),
                document(DocType.REGISTRATION_CERTIFICATE),
                document(DocType.DAMAGE_PHOTO),
                document(DocType.GARAGE_BILL)
        );

        when(documentRepository.findByClaimIdOrderByUploadedAtAsc(100L))
                .thenReturn(documents);

        TransitionClaimRequest request =
                new TransitionClaimRequest(
                        Stage.APPROVED,
                        null,
                        null
                );

        Claim result = claimService.transition(1L, 100L, request);

        assertEquals(Stage.APPROVED, result.getStage());

        verify(claimRepository).save(claim);
        verify(eventRepository).save(any());
    }

    private ClaimDocument document(DocType type) {

        ClaimDocument document = new ClaimDocument();
        document.setDocType(type);

        return document;
    }
}
