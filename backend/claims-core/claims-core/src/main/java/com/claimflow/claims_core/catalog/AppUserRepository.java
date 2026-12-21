package com.claimflow.claims_core.catalog;

import com.claimflow.claims_core.domain.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
	Optional<AppUser> findByUsername(String username);
	List<AppUser> findByCompanyIdAndRoleAndActive(Long companyId, Role role, boolean active);
	boolean existsByUsername(String username);
}
