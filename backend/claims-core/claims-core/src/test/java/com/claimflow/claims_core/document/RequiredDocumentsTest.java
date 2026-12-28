package com.claimflow.claims_core.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.claimflow.claims_core.claim.Claim;
import com.claimflow.claims_core.domain.DocType;
import com.claimflow.claims_core.domain.SettlementMode;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RequiredDocumentsTest {

    @Test
    void reimbursementRequiresAllFourDocuments() {
        Claim claim = new Claim();
        claim.setSettlementMode(SettlementMode.REIMBURSEMENT);
        assertEquals("REIMBURSEMENT", RequiredDocuments.claimType(claim));
        assertEquals(RequiredDocuments.OWN_DAMAGE, RequiredDocuments.forClaim(claim));
        assertEquals(List.of(DocType.GARAGE_BILL), RequiredDocuments.missing(
                RequiredDocuments.forClaim(claim),
                Set.of(DocType.DRIVING_LICENCE, DocType.REGISTRATION_CERTIFICATE, DocType.DAMAGE_PHOTO)));
    }

    @Test
    void cashlessRequiresOnlyIdentityAndDamagePhoto() {
        Claim claim = new Claim();
        claim.setSettlementMode(SettlementMode.CASHLESS);
        assertEquals("CASHLESS", RequiredDocuments.claimType(claim));
        assertEquals(RequiredDocuments.CASHLESS, RequiredDocuments.forClaim(claim));
        assertTrue(RequiredDocuments.missing(RequiredDocuments.forClaim(claim),
                Set.of(DocType.DRIVING_LICENCE, DocType.REGISTRATION_CERTIFICATE, DocType.DAMAGE_PHOTO)).isEmpty());
        // Garage bill is still accepted for cashless claims, just not required.
        assertTrue(RequiredDocuments.forClaim(claim).stream().noneMatch(d -> d == DocType.GARAGE_BILL));
    }
}
