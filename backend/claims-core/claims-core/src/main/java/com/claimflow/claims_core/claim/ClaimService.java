
package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.document.ClaimDocumentRepository;
import com.claimflow.claims_core.document.RequiredDocuments;
import com.claimflow.claims_core.domain.CoverType;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.domain.EventType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.policy.PolicyRepository;
import com.claimflow.claims_core.security.CurrentUserService;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClaimService {

    private static final Set<String> REJECTION_REASONS = Set.of(
            "POLICY_NOT_IN_FORCE", "NOT_COVERED", "LATE_INTIMATION",
            "FRAUD_SUSPECTED", "INSUFFICIENT_DOCUMENTS",
            "DUPLICATE_CLAIM", "OTHER");

    private final ClaimRepository claimRepository;
    private final ClaimEventRepository eventRepository;
    private final ClaimDocumentRepository documentRepository;
    private final PolicyRepository policyRepository;
    private final BranchRepository branchRepository;
    private final AppUserRepository userRepository;
    private final ClaimNumbers claimNumbers;
    private final CurrentUserService currentUserService;

    public ClaimService(
            ClaimRepository claimRepository,
            ClaimEventRepository eventRepository,
            ClaimDocumentRepository documentRepository,
            PolicyRepository policyRepository,
            BranchRepository branchRepository,
            AppUserRepository userRepository,
            ClaimNumbers claimNumbers,
            CurrentUserService currentUserService) {

        this.claimRepository = claimRepository;
        this.eventRepository = eventRepository;
        this.documentRepository = documentRepository;
        this.policyRepository = policyRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.claimNumbers = claimNumbers;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public Claim register(RegisterClaimRequest req) {
        var actor = currentUserService.requireCompany(req.companyId());

        currentUserService.requireRole(
                actor,
                Role.ADMIN,
                Role.HEAD_OF_MOTOR_CLAIMS,
                Role.CLAIMS_MANAGER,
                Role.CLAIMS_OFFICER);

        var policy = policyRepository
                .findByIdAndCompanyId(req.policyId(), actor.getCompanyId())
                .orElseThrow(() ->
                        ApiException.validation("Policy not found for company."));

        if (policy.getCoverType() == CoverType.THIRD_PARTY) {
            throw ApiException.validation(
                    "A third-party-only policy cannot be the subject of an own-damage claim.");
        }

        if (req.dateOfLoss().isAfter(req.reportedOn())) {
            throw ApiException.validation(
                    "Date of loss cannot be after reported date.");
        }

        if (!CoverRules.inForce(
                policy.getStartDate(),
                policy.getEndDate(),
                req.dateOfLoss())) {
            throw ApiException.validation(
                    "Policy was not in force on the date of loss.");
        }

        if (CoverRules.late(req.dateOfLoss(), req.reportedOn())
                && (req.managerNote() == null || req.managerNote().isBlank())) {
            throw ApiException.validation(
                    "Claim reported more than 7 days after loss requires the claims manager's note.");
        }

        var branch = branchRepository
                .findByIdAndCompanyId(policy.getBranchId(), actor.getCompanyId())
                .orElseThrow(() ->
                        ApiException.validation("Policy branch not found."));

        String fy = ClaimNumbers.financialYear(req.reportedOn());
        int seq = claimNumbers.next(actor.getCompanyId(), branch.getId(), fy);
        String number = ClaimNumbers.format(branch.getCode(), fy, seq);

        Claim c = new Claim();
        c.setCompanyId(actor.getCompanyId());
        c.setBranchId(branch.getId());
        c.setPolicyId(policy.getId());
        c.setClaimNumber(number);
        c.setSequenceNumber(seq);
        c.setFinancialYear(fy);
        c.setStage(Stage.REGISTERED);
        c.setDateOfLoss(req.dateOfLoss());
        c.setReportedOn(req.reportedOn());
        c.setRegistrationNumber(req.registrationNumber().trim().toUpperCase());
        c.setVehicleClass(req.vehicleClass());
        c.setEngineCc(req.engineCc());
        c.setVoluntaryExcess(
                req.voluntaryExcess() == null
                        ? java.math.BigDecimal.ZERO
                        : req.voluntaryExcess());
        c.setManagerNote(blankToNull(req.managerNote()));
        c.setIncidentNote(req.incidentNote().trim());
        c.setGarageName(blankToNull(req.garageName()));
        c.setSettlementMode(req.settlementMode());
        c.setCreatedBy(actor.getId());
        c.setCreatedAt(Instant.now());

        c = claimRepository.save(c);

        String summary = "Claim registered. "
                + (CoverRules.late(req.dateOfLoss(), req.reportedOn())
                ? "Reported late (manager note recorded)."
                : "Reported in time.");

        event(c, EventType.STAGE, null, Stage.REGISTERED,
                summary, actor.getId(), c.getBranchId());

        return c;
    }

    @Transactional(readOnly = true)
    public Claim get(long companyId, long id) {
        var actor = currentUserService.requireCompany(companyId);

        Claim c = claimRepository
                .findByIdAndCompanyId(id, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceClaimVisibility(actor, c);

        return c;
    }

    @Transactional(readOnly = true)
    public List<Claim> list(
            long companyId,
            Stage stage,
            Long surveyorId,
            int limit) {

        var actor = currentUserService.requireCompany(companyId);

        Long effectiveSurveyor = surveyorId;

        if (actor.getRole() == Role.SURVEYOR) {
            effectiveSurveyor = actor.getId();
        }

        return claimRepository.list(
                actor.getCompanyId(),
                stage,
                effectiveSurveyor,
                true,
                List.of(),
                PageRequest.of(0, Math.min(Math.max(limit, 1), 200)));
    }

    @Transactional
    public Claim assignSurveyor(
            long companyId,
            long claimId,
            long surveyorId) {

        var actor = currentUserService.requireCompany(companyId);

        currentUserService.requireRole(
                actor,
                Role.ADMIN,
                Role.HEAD_OF_MOTOR_CLAIMS,
                Role.CLAIMS_MANAGER);

        var claim = claimRepository
                .lock(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        var surveyor = userRepository
                .findById(surveyorId)
                .orElseThrow(() ->
                        ApiException.validation("Surveyor not found."));

        if (surveyor.getRole() != Role.SURVEYOR
                || !surveyor.isActive()
                || !surveyor.getCompanyId().equals(actor.getCompanyId())) {

            throw ApiException.validation(
                    "User is not an active surveyor in this company.");
        }

        claim.setAssignedSurveyorId(surveyor.getId());
        claimRepository.save(claim);

        event(
                claim,
                EventType.ASSIGNMENT,
                claim.getStage(),
                claim.getStage(),
                "Assigned to surveyor " + surveyor.getUsername() + ".",
                actor.getId(),
                claim.getBranchId());

        return claim;
    }

    @Transactional
    public Claim transition(
            long companyId,
            long claimId,
            TransitionClaimRequest req) {

        var actor = currentUserService.requireCompany(companyId);

        var claim = claimRepository
                .lock(claimId, actor.getCompanyId())
                .orElseThrow(ApiException::notFound);

        enforceClaimVisibility(actor, claim);

        Stage to = req.toStage();

        if (to == null) {
            throw ApiException.validation("toStage is required.");
        }

        if (!StageRules.allowed(claim.getStage(), to)) {
            throw ApiException.validation(
                    "Transition not allowed from "
                            + claim.getStage() + " to " + to + ".");
        }

        enforceTransitionRole(actor, claim, to);

        // Validate required documents before approving an assessed claim.
        if (claim.getStage() == Stage.ASSESSED
                && to == Stage.APPROVED) {

            Set<DocType> present = documentRepository
                    .findByClaimIdOrderByUploadedAtAsc(claim.getId())
                    .stream()
                    .map(document -> document.getDocType())
                    .collect(Collectors.toSet());

            List<DocType> missing = RequiredDocuments.missing(present);

            if (!missing.isEmpty()) {
                String missingNames = missing.stream()
                        .map(DocType::label)
                        .collect(Collectors.joining(", "));

                throw ApiException.validation(
                        "Required documents are missing: " + missingNames);
            }
        }

        if (to == Stage.SURVEY_ASSIGNED
                && claim.getAssignedSurveyorId() == null) {

            throw ApiException.validation(
                    "Assign a surveyor before moving to SURVEY_ASSIGNED.");
        }

        if (to == Stage.REJECTED) {
            String reason = normalize(req.reason());

            if (reason == null || !REJECTION_REASONS.contains(reason)) {
                throw ApiException.validation(
                        "Rejection reason is required from fixed list: "
                                + REJECTION_REASONS);
            }

            if (blankToNull(req.note()) == null) {
                throw ApiException.validation(
                        "A rejection note is mandatory.");
            }
        }

        if (to == Stage.CANCELLED) {
            if (blankToNull(req.reason()) == null) {
                throw ApiException.validation(
                        "Cancellation reason is required.");
            }

            if (blankToNull(req.note()) == null) {
                throw ApiException.validation(
                        "Cancellation note is required.");
            }
        }

        Stage from = claim.getStage();

        claim.setStage(to);
        claimRepository.save(claim);

        String note = blankToNull(req.note());
        String reason = normalize(req.reason());

        String summary = "Stage changed " + from + " -> " + to
                + (reason == null ? "" : " reason=" + reason)
                + (note == null ? "." : (": " + note));

        event(
                claim,
                EventType.STAGE,
                from,
                to,
                summary,
                actor.getId(),
                claim.getBranchId());

        return claim;
    }

    @Transactional(readOnly = true)
    public List<ClaimEvent> events(long companyId, long claimId) {
        get(companyId, claimId);

        return eventRepository
                .findByClaimIdOrderByCreatedAtAscIdAsc(claimId);
    }

    private void enforceClaimVisibility(
            com.claimflow.claims_core.catalog.AppUser actor,
            Claim claim) {

        if (actor.getRole() == Role.SURVEYOR
                && !actor.getId().equals(claim.getAssignedSurveyorId())) {

            throw ApiException.notFound();
        }
    }

    private void enforceTransitionRole(
            com.claimflow.claims_core.catalog.AppUser actor,
            Claim claim,
            Stage to) {

        if (actor.getRole() == Role.ADMIN
                || actor.getRole() == Role.HEAD_OF_MOTOR_CLAIMS) {
            return;
        }

        switch (to) {
            case SURVEY_ASSIGNED ->
                    currentUserService.requireRole(
                            actor, Role.CLAIMS_MANAGER, Role.CLAIMS_OFFICER);

            case INSPECTED -> {
                currentUserService.requireRole(actor, Role.SURVEYOR);

                if (!actor.getId().equals(claim.getAssignedSurveyorId())) {
                    throw ApiException.of(
                            org.springframework.http.HttpStatus.FORBIDDEN,
                            "FORBIDDEN",
                            "Only the assigned surveyor can mark inspected.");
                }
            }

            case ASSESSED ->
                    currentUserService.requireRole(
                            actor,
                            Role.SURVEYOR,
                            Role.CLAIMS_MANAGER,
                            Role.CLAIMS_OFFICER);

            case APPROVED, REJECTED ->
                    currentUserService.requireRole(
                            actor, Role.CLAIMS_MANAGER);

            case REPAIRED, SETTLED, CLOSED ->
                    currentUserService.requireRole(
                            actor,
                            Role.CLAIMS_MANAGER,
                            Role.CLAIMS_OFFICER,
                            Role.FINANCE);

            case CANCELLED ->
                    currentUserService.requireRole(
                            actor, Role.CLAIMS_MANAGER, Role.CLAIMS_OFFICER);

            default ->
                    currentUserService.requireRole(
                            actor, Role.CLAIMS_MANAGER);
        }
    }

    private void event(
            Claim c,
            EventType type,
            Stage from,
            Stage to,
            String summary,
            Long actorId,
            Long branchId) {

        ClaimEvent e = new ClaimEvent();

        e.setCompanyId(c.getCompanyId());
        e.setClaimId(c.getId());
        e.setEventType(type);
        e.setFromStage(from);
        e.setToStage(to);
        e.setSummary(
                summary.length() > 500
                        ? summary.substring(0, 500)
                        : summary);
        e.setActorId(actorId);
        e.setBranchId(branchId);
        e.setCreatedAt(Instant.now());

        eventRepository.save(e);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private static String normalize(String s) {
        return (s == null || s.isBlank())
                ? null
                : s.trim().toUpperCase();
    }
}
