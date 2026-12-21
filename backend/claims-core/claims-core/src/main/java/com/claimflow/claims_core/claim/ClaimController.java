package com.claimflow.claims_core.claim;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/claims")
public class ClaimController {

	private final ClaimService claimService;

	public ClaimController(ClaimService claimService) {
		this.claimService = claimService;
	}

	@PostMapping
	public ResponseEntity<ClaimDto> register(@Valid @RequestBody RegisterClaimRequest req) {
		return ResponseEntity.ok(ClaimDto.from(claimService.register(req)));
	}

	@GetMapping
	public ResponseEntity<List<ClaimDto>> list(@RequestParam Long companyId,
			@RequestParam(required = false) com.claimflow.claims_core.domain.Stage stage,
			@RequestParam(required = false) Long surveyorId,
			@RequestParam(defaultValue = "50") int limit) {
		return ResponseEntity.ok(ClaimDto.from(claimService.list(companyId, stage, surveyorId, limit)));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ClaimDto> get(@RequestParam Long companyId, @PathVariable long id) {
		return ResponseEntity.ok(ClaimDto.from(claimService.get(companyId, id)));
	}

	@PostMapping("/{id}/assign-surveyor")
	public ResponseEntity<ClaimDto> assign(@RequestParam Long companyId, @PathVariable long id,
			@RequestBody AssignSurveyorRequest req) {
		return ResponseEntity.ok(ClaimDto.from(claimService.assignSurveyor(companyId, id, req.surveyorId())));
	}

	@PostMapping("/{id}/transition")
	public ResponseEntity<ClaimDto> transition(@RequestParam Long companyId, @PathVariable long id,
			@RequestBody TransitionClaimRequest req) {
		return ResponseEntity.ok(ClaimDto.from(claimService.transition(companyId, id, req)));
	}

	@GetMapping("/{id}/events")
	public ResponseEntity<List<ClaimEvent>> events(@RequestParam Long companyId, @PathVariable long id) {
		return ResponseEntity.ok(claimService.events(companyId, id));
	}
}
