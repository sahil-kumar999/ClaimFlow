package com.claimflow.claims_core.claim;

import com.claimflow.claims_core.domain.Stage;
public record TransitionClaimRequest(Stage toStage, String reason, String note) {}
