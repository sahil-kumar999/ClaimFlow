package com.claimflow.claims_core.claim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.policy.PolicyRepository;
import com.claimflow.claims_core.security.CurrentUserService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTransitionTest {

    private static final long COMPANY_ID = 1L;
    private static final long CLAIM_ID = 100L;
    private static final long ACTOR_ID = 7L;

    @Mock private ClaimRepository claimRepository;
    @Mock private ClaimEventRepository eventRepository;
    @Mock private PolicyRepository policyRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private AppUserRepository userRepository;
    @Mock private ClaimNumbers claimNumbers;
    @Mock private CurrentUserService currentUserService;

    private ClaimService service;

    @BeforeEach
    void setUp() {
        service = new ClaimService(claimRepository, eventRepository, policyRepository,
                branchRepository, userRepository, claimNumbers, currentUserService);

        AppUser actor = new AppUser();
        actor.setId(ACTOR_ID);
        actor.setCompanyId(COMPANY_ID);
        // An admin may make any move, so these tests focus on the stage rules only
        actor.setRole(Role.ADMIN);
        when(currentUserService.requireCompany(COMPANY_ID)).thenReturn(actor);
    }

    private Claim claimAt(Stage stage) {
        Claim claim = new Claim();
        claim.setId(CLAIM_ID);
        claim.setCompanyId(COMPANY_ID);
        claim.setBranchId(5L);
        claim.setStage(stage);
        when(claimRepository.lock(CLAIM_ID, COMPANY_ID)).thenReturn(Optional.of(claim));
        return claim;
    }

    @ParameterizedTest
    @CsvSource({
            "REGISTERED, INSPECTED",
            "REGISTERED, APPROVED",
            "ASSESSED, REPAIRED",
            "APPROVED, SETTLED",
            "CANCELLED, REGISTERED"
    })
    void disallowedMoveIsRefusedAndNothingIsSaved(Stage from, Stage to) {
        Claim claim = claimAt(from);

        ApiException error = assertThrows(ApiException.class, () ->
                service.transition(COMPANY_ID, CLAIM_ID, new TransitionClaimRequest(to, null, null)));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.getStatus());
        assertEquals(from, claim.getStage());
        verify(claimRepository, never()).save(any());
        verify(eventRepository, never()).save(any());
    }

    @Test
    void allowedMoveChangesTheStageAndRecordsActorAndTime() {
        Claim claim = claimAt(Stage.INSPECTED);
        Instant before = Instant.now();

        service.transition(COMPANY_ID, CLAIM_ID, new TransitionClaimRequest(Stage.ASSESSED, null, null));

        assertEquals(Stage.ASSESSED, claim.getStage());

        ArgumentCaptor<ClaimEvent> captor = ArgumentCaptor.forClass(ClaimEvent.class);
        verify(eventRepository).save(captor.capture());
        ClaimEvent event = captor.getValue();

        assertEquals(Long.valueOf(ACTOR_ID), event.getActorId());
        assertEquals(Stage.INSPECTED, event.getFromStage());
        assertEquals(Stage.ASSESSED, event.getToStage());
        assertNotNull(event.getCreatedAt());
        assertFalse(event.getCreatedAt().isBefore(before));
    }
}
