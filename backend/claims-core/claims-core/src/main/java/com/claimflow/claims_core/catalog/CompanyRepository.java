package com.claimflow.claims_core.catalog;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {
	Optional<Company> findByCode(String code);
}
