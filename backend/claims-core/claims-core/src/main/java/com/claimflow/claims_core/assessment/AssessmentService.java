package com.claimflow.claims_core.assessment;

import com.claimflow.claims_core.catalog.ApprovalLimitRepository;
import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.claim.ClaimEvent;
import com.claimflow.claims_core.claim.ClaimEventRepository;
import com.claimflow.claims_core.claim.ClaimRepository;
import com.claimflow.claims_core.claim.StageRules;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.document.ClaimDocumentRepository;
import com.claimflow.claims_core.document.RequiredDocuments;
import com.claimflow.claims_core.domain.EventType;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.domain.Stage;
import com.claimflow.claims_core.policy.PolicyRepository;
import com.claimflow.claims_core.security.CurrentUserService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssessmentService {
    private final AssessmentRepository assessmentRepository;
    private final AssessmentLineRepository lineRepository;
    private final ClaimRepository claimRepository;
    private final ClaimEventRepository eventRepository;
    private final PolicyRepository policyRepository;
    private final ApprovalLimitRepository approvalLimitRepository;
    private final ClaimDocumentRepository documentRepository;
    private final CurrentUserService currentUserService;

    public AssessmentService(AssessmentRepository assessmentRepository, AssessmentLineRepository lineRepository,
            ClaimRepository claimRepository, ClaimEventRepository eventRepository, PolicyRepository policyRepository,
            ApprovalLimitRepository approvalLimitRepository, ClaimDocumentRepository documentRepository, CurrentUserService currentUserService) {
        this.assessmentRepository = assessmentRepository;
        this.lineRepository = lineRepository;
        this.claimRepository = claimRepository;
        this.eventRepository = eventRepository;
        this.policyRepository = policyRepository;
        this.approvalLimitRepository = approvalLimitRepository;
        this.documentRepository = documentRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public AssessmentDto create(long companyId, long claimId, AssessmentRequest req) {
        var actor = currentUserService.requireCompany(companyId);
        currentUserService.requireRole(actor, Role.ADMIN, Role.HEAD_OF_MOTOR_CLAIMS, Role.CLAIMS_MANAGER, Role.SURVEYOR);
        var claim = claimRepository.lock(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        if (actor.getRole() == Role.SURVEYOR && !actor.getId().equals(claim.getAssignedSurveyorId())) {
            throw ApiException.of(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the assigned surveyor can assess this claim.");
        }
        if (claim.getStage() != Stage.INSPECTED && claim.getStage() != Stage.ASSESSED) {
            throw ApiException.validation("Assessment can be created only when claim is INSPECTED or ASSESSED.");
        }
        var policy = policyRepository.findByIdAndCompanyId(claim.getPolicyId(), actor.getCompanyId())
                .orElseThrow(() -> ApiException.validation("Policy not found for claim."));
        if (req.lines() == null || req.lines().isEmpty()) throw ApiException.validation("At least one assessment line is required.");

        List<AssessmentCalculator.LineInput> inputs = new ArrayList<>();
        for (AssessmentLineRequest l : req.lines()) {
            inputs.add(new AssessmentCalculator.LineInput(l.lineType(), l.partName(), l.material(), l.claimed(),
                    l.paintMaterial(), l.paintLabour(), l.remarks()));
        }
        BigDecimal voluntary = req.voluntaryExcessOverride() != null ? req.voluntaryExcessOverride()
                : (claim.getVoluntaryExcess() == null ? BigDecimal.ZERO : claim.getVoluntaryExcess());
        String zeroDepNote = req.zeroDepApplied() ? "Zero depreciation add-on applied (as selected)." : "Zero depreciation not applied.";
        var calc = AssessmentCalculator.calculate(inputs, claim.getVehicleClass(), claim.getEngineCc(),
                policy.getManufactureYear(), claim.getDateOfLoss(), policy.getIdv(), voluntary, req.zeroDepApplied(), zeroDepNote);

        Assessment a = new Assessment();
        a.setCompanyId(claim.getCompanyId());
        a.setClaimId(claim.getId());
        a.setVersionNo(assessmentRepository.maxVersion(claim.getId()) + 1);
        a.setAssessorId(actor.getId());
        a.setZeroDepApplied(req.zeroDepApplied());
        a.setVehicleAgeLabel(calc.vehicleAgeLabel());
        a.setCompulsoryExcess(calc.compulsoryExcess());
        a.setVoluntaryExcess(calc.voluntaryExcess());
        a.setGrossClaimed(calc.grossClaimed());
        a.setAdmissible(calc.admissible());
        a.setPayable(calc.payable());
        a.setRepairOver75(calc.repairOver75());
        a.setPayableOverIdv(calc.payableOverIdv());
        a.setStopped(calc.stopped());
        a.setExplanation(calc.explanation());
        a.setCreatedAt(Instant.now());
        a = assessmentRepository.save(a);

        List<AssessmentLine> savedLines = new ArrayList<>();
        for (var lr : calc.lines()) {
            AssessmentLine line = new AssessmentLine();
            line.setCompanyId(claim.getCompanyId());
            line.setAssessmentId(a.getId());
            line.setLineNo(lr.lineNo());
            line.setLineType(lr.lineType());
            line.setPartName(lr.partName());
            line.setMaterial(lr.material());
            line.setClaimed(lr.claimed());
            line.setDepPercent(lr.depPercent());
            line.setAdmissible(lr.admissible());
            line.setRemarks(lr.remarks());
            line.setExplanation(lr.explanation());
            savedLines.add(lineRepository.save(line));
        }

        if (claim.getStage() == Stage.INSPECTED && StageRules.allowed(claim.getStage(), Stage.ASSESSED)) {
            Stage from = claim.getStage();
            claim.setStage(Stage.ASSESSED);
            claimRepository.save(claim);
            event(claim, EventType.STAGE, from, Stage.ASSESSED, "Stage changed " + from + " -> ASSESSED (assessment created).", actor.getId());
        }
        event(claim, EventType.ASSESSMENT, claim.getStage(), claim.getStage(),
                "Assessment v" + a.getVersionNo() + " created. Payable " + a.getPayable() + (a.isStopped() ? " (STOPPED)." : "."),
                actor.getId());
        return AssessmentDto.from(a, savedLines);
    }

    @Transactional(readOnly = true)
    public AssessmentDto latest(long companyId, long claimId) {
        var actor = currentUserService.requireCompany(companyId);
        var claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        if (actor.getRole() == Role.SURVEYOR && !actor.getId().equals(claim.getAssignedSurveyorId())) throw ApiException.notFound();
        var a = assessmentRepository.findFirstByClaimIdOrderByVersionNoDesc(claimId).orElseThrow(() -> ApiException.of(HttpStatus.NOT_FOUND, "NOT_FOUND", "No assessment found."));
        return AssessmentDto.from(a, lineRepository.findByAssessmentIdOrderByLineNo(a.getId()));
    }

    @Transactional
    public Claim approve(long companyId, long claimId, String note) {
        var actor = currentUserService.requireCompany(companyId);
        currentUserService.requireRole(actor, Role.CLAIMS_MANAGER, Role.HEAD_OF_MOTOR_CLAIMS, Role.ADMIN);
        var claim = claimRepository.lock(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        if (claim.getStage() != Stage.ASSESSED) throw ApiException.validation("Claim must be ASSESSED before approval.");
        var a = assessmentRepository.findFirstByClaimIdOrderByVersionNoDesc(claimId).orElseThrow(() -> ApiException.validation("No assessment found."));
        if (a.isStopped()) throw ApiException.validation("Assessment is stopped (repair >75% of IDV or payable > IDV). Cannot approve.");
        var present = documentRepository.findByClaimIdOrderByUploadedAtAsc(claim.getId()).stream().map(d -> d.getDocType()).collect(Collectors.toSet());
        var required = RequiredDocuments.forClaim(claim);
        var missing = RequiredDocuments.missing(required, present);
        if (!missing.isEmpty()) throw ApiException.validation("Required " + RequiredDocuments.claimType(claim)
                + " documents missing before approval: " + missing);
        if (a.getAssessorId().equals(actor.getId()) && actor.getRole() != Role.ADMIN) {
            throw ApiException.validation("You cannot approve your own assessment.");
        }
        enforceLimit(actor.getCompanyId(), actor.getRole(), a.getPayable());
        Stage from = claim.getStage();
        claim.setStage(Stage.APPROVED);
        claimRepository.save(claim);
        String msg = "Approved payable " + a.getPayable() + (note == null || note.isBlank() ? "." : (": " + note.trim()));
        event(claim, EventType.STAGE, from, Stage.APPROVED, msg, actor.getId());
        return claim;
    }

    private void enforceLimit(long companyId, Role role, BigDecimal payable) {
        if (role == Role.ADMIN || role == Role.HEAD_OF_MOTOR_CLAIMS) return;
        var limit = approvalLimitRepository.findByCompanyIdAndRole(companyId, role)
                .orElseThrow(() -> ApiException.validation("No approval limit configured for role " + role + "."));
        if (payable.compareTo(limit.getMaxAmount()) > 0) {
            throw ApiException.validation("Payable " + payable + " exceeds approval limit " + limit.getMaxAmount() + " for role " + role + ".");
        }
    }

    private void event(Claim c, EventType type, Stage from, Stage to, String summary, Long actorId) {
        ClaimEvent e = new ClaimEvent();
        e.setCompanyId(c.getCompanyId());
        e.setClaimId(c.getId());
        e.setEventType(type);
        e.setFromStage(from);
        e.setToStage(to);
        e.setSummary(summary.length() > 500 ? summary.substring(0, 500) : summary);
        e.setActorId(actorId);
        e.setBranchId(c.getBranchId());
        e.setCreatedAt(Instant.now());
        eventRepository.save(e);
    }
}
