package com.claimflow.claims_core.printing;

import com.claimflow.claims_core.assessment.Assessment;
import com.claimflow.claims_core.assessment.AssessmentLineRepository;
import com.claimflow.claims_core.assessment.AssessmentRepository;
import com.claimflow.claims_core.catalog.BranchRepository;
import com.claimflow.claims_core.catalog.CompanyRepository;
import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.claim.ClaimRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.domain.Role;
import com.claimflow.claims_core.policy.PolicyRepository;
import com.claimflow.claims_core.security.CurrentUserService;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrintService {
    private final ClaimRepository claimRepository;
    private final PolicyRepository policyRepository;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentLineRepository lineRepository;
    private final CompanyRepository companyRepository;
    private final BranchRepository branchRepository;
    private final CurrentUserService currentUserService;

    public PrintService(ClaimRepository claimRepository, PolicyRepository policyRepository,
            AssessmentRepository assessmentRepository, AssessmentLineRepository lineRepository,
            CompanyRepository companyRepository, BranchRepository branchRepository, CurrentUserService currentUserService) {
        this.claimRepository = claimRepository;
        this.policyRepository = policyRepository;
        this.assessmentRepository = assessmentRepository;
        this.lineRepository = lineRepository;
        this.companyRepository = companyRepository;
        this.branchRepository = branchRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public String assessmentSheet(long companyId, long claimId) {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        if (actor.getRole() == Role.SURVEYOR && !actor.getId().equals(claim.getAssignedSurveyorId())) throw ApiException.notFound();
        var policy = policyRepository.findByIdAndCompanyId(claim.getPolicyId(), actor.getCompanyId()).orElseThrow(ApiException::notFound);
        Assessment a = assessmentRepository.findFirstByClaimIdOrderByVersionNoDesc(claimId).orElseThrow(() -> ApiException.validation("No assessment found."));
        var lines = lineRepository.findByAssessmentIdOrderByLineNo(a.getId());
        String company = companyRepository.findById(actor.getCompanyId()).map(c -> c.getName()).orElse("Company");
        String branch = branchRepository.findById(claim.getBranchId()).map(b -> b.getName() + " (" + b.getCode() + ")").orElse("");
        DateTimeFormatter df = DateTimeFormatter.ISO_LOCAL_DATE;

        StringBuilder rows = new StringBuilder();
        for (var l : lines) {
            rows.append("<tr><td>").append(l.getLineNo()).append("</td><td>").append(esc(l.getLineType().name()))
                    .append("</td><td>").append(esc(l.getPartName())).append("</td><td>").append(esc(l.getMaterial()==null?"":l.getMaterial().name()))
                    .append("</td><td class='r'>").append(l.getClaimed()).append("</td><td class='r'>").append(l.getDepPercent())
                    .append("</td><td class='r'>").append(l.getAdmissible()).append("</td><td>").append(esc(nz(l.getRemarks())))
                    .append("</td></tr>");
        }

        return """
<!doctype html><html><head><meta charset='utf-8'><title>Survey Assessment Sheet</title>
<style>
body{font-family:Arial,sans-serif;margin:24px;color:#111;} h1{font-size:20px;margin:0;} h2{font-size:14px;margin:16px 0 6px;}
.meta td{padding:3px 10px 3px 0;font-size:12px;vertical-align:top;} table.lines{width:100%%;border-collapse:collapse;font-size:12px;margin-top:8px;}
.lines th,.lines td{border:1px solid #888;padding:5px;} .lines th{background:#f2f2f2;} .r{text-align:right;}
.box{border:1px solid #888;padding:10px;margin-top:10px;font-size:12px;white-space:pre-wrap;} .footer{margin-top:30px;font-size:12px;}
@media print{button{display:none}}
</style></head><body>
<button onclick='window.print()'>Print / Save as PDF</button>
<h1>%s</h1><div style='font-size:12px;margin-bottom:8px'>Survey Assessment Sheet (Motor OD)</div>
<table class='meta'>
<tr><td><b>Claim No</b></td><td>%s</td><td><b>Branch</b></td><td>%s</td></tr>
<tr><td><b>Policy No</b></td><td>%s</td><td><b>Insured</b></td><td>%s</td></tr>
<tr><td><b>Registration</b></td><td>%s</td><td><b>Vehicle</b></td><td>%s (%s)</td></tr>
<tr><td><b>Date of loss</b></td><td>%s</td><td><b>Reported on</b></td><td>%s</td></tr>
<tr><td><b>IDV</b></td><td>%s</td><td><b>Cover</b></td><td>%s</td></tr>
<tr><td><b>Assessment version</b></td><td>%s</td><td><b>Vehicle age</b></td><td>%s</td></tr>
</table>
<h2>Assessment lines</h2>
<table class='lines'><thead><tr><th>#</th><th>Type</th><th>Part/Description</th><th>Material</th><th>Claimed</th><th>Dep %%</th><th>Admissible</th><th>Remarks</th></tr></thead>
<tbody>%s</tbody></table>
<h2>Summary</h2>
<table class='meta'>
<tr><td><b>Gross claimed</b></td><td>%s</td><td><b>Admissible total</b></td><td>%s</td></tr>
<tr><td><b>Compulsory excess</b></td><td>%s</td><td><b>Voluntary excess</b></td><td>%s</td></tr>
<tr><td><b>Payable (rounded)</b></td><td><b>%s</b></td><td><b>Stopped</b></td><td>%s (repair&gt;75%% IDV: %s, payable&gt;IDV: %s)</td></tr>
</table>
<h2>Calculation explanation</h2>
<div class='box'>%s</div>
<div class='footer'><table style='width:100%%'><tr><td>Surveyor / Assessor signature: ____________________</td><td style='text-align:right'>Date: ____________________</td></tr></table></div>
</body></html>
""".formatted(esc(company), esc(claim.getClaimNumber()), esc(branch), esc(policy.getPolicyNumber()), esc(policy.getInsuredName()),
                esc(claim.getRegistrationNumber()), esc(nz(policy.getMakeModel())), policy.getManufactureYear(),
                claim.getDateOfLoss().format(df), claim.getReportedOn().format(df), policy.getIdv(), policy.getCoverType().name(),
                a.getVersionNo(), esc(a.getVehicleAgeLabel()), rows.toString(), a.getGrossClaimed(), a.getAdmissible(),
                a.getCompulsoryExcess(), a.getVoluntaryExcess(), a.getPayable(), a.isStopped(), a.isRepairOver75(), a.isPayableOverIdv(),
                esc(a.getExplanation()));
    }

    @Transactional(readOnly = true)
    public String approvalNote(long companyId, long claimId) {
        var actor = currentUserService.requireCompany(companyId);
        Claim claim = claimRepository.findByIdAndCompanyId(claimId, actor.getCompanyId()).orElseThrow(ApiException::notFound);
        if (actor.getRole() == Role.SURVEYOR && !actor.getId().equals(claim.getAssignedSurveyorId())) throw ApiException.notFound();
        var policy = policyRepository.findByIdAndCompanyId(claim.getPolicyId(), actor.getCompanyId()).orElseThrow(ApiException::notFound);
        Assessment a = assessmentRepository.findFirstByClaimIdOrderByVersionNoDesc(claimId).orElseThrow(() -> ApiException.validation("No assessment found."));
        String company = companyRepository.findById(actor.getCompanyId()).map(c -> c.getName()).orElse("Company");
        String branch = branchRepository.findById(claim.getBranchId()).map(b -> b.getName() + " (" + b.getCode() + ")").orElse("");
        DateTimeFormatter df = DateTimeFormatter.ISO_LOCAL_DATE;
        return """
<!doctype html><html><head><meta charset='utf-8'><title>Claim Approval Note</title>
<style>body{font-family:Arial,sans-serif;margin:24px;color:#111;} h1{font-size:20px;margin:0;} .meta td{padding:4px 10px 4px 0;font-size:12px;vertical-align:top;} .box{border:1px solid #888;padding:10px;margin-top:10px;font-size:12px;white-space:pre-wrap;} @media print{button{display:none}}</style></head><body>
<button onclick='window.print()'>Print / Save as PDF</button>
<h1>%s</h1><div style='font-size:12px;margin-bottom:8px'>Claim Approval Note</div>
<table class='meta'>
<tr><td><b>Claim No</b></td><td>%s</td><td><b>Status</b></td><td>%s</td></tr>
<tr><td><b>Policy No</b></td><td>%s</td><td><b>Insured</b></td><td>%s</td></tr>
<tr><td><b>Registration</b></td><td>%s</td><td><b>Branch</b></td><td>%s</td></tr>
<tr><td><b>Date of loss</b></td><td>%s</td><td><b>Reported on</b></td><td>%s</td></tr>
<tr><td><b>IDV</b></td><td>%s</td><td><b>Cover</b></td><td>%s</td></tr>
<tr><td><b>Gross claimed</b></td><td>%s</td><td><b>Payable</b></td><td><b>%s</b></td></tr>
<tr><td><b>Compulsory excess</b></td><td>%s</td><td><b>Voluntary excess</b></td><td>%s</td></tr>
</table>
<h2 style='font-size:14px;margin:16px 0 6px;'>Assessment explanation</h2>
<div class='box'>%s</div>
<div style='margin-top:30px;font-size:12px;'><table style='width:100%%'><tr><td>Approver signature: ____________________</td><td>Designation: ____________________</td><td style='text-align:right'>Date: ____________________</td></tr></table></div>
</body></html>
""".formatted(esc(company), esc(claim.getClaimNumber()), esc(claim.getStage().name()), esc(policy.getPolicyNumber()), esc(policy.getInsuredName()),
                esc(claim.getRegistrationNumber()), esc(branch), claim.getDateOfLoss().format(df), claim.getReportedOn().format(df),
                policy.getIdv(), policy.getCoverType().name(), a.getGrossClaimed(), a.getPayable(), a.getCompulsoryExcess(), a.getVoluntaryExcess(), esc(a.getExplanation()));
    }

    private static String esc(String s) { if (s == null) return ""; return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
    private static String nz(String s) { return s == null ? "" : s; }
}
