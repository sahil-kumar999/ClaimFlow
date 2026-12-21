package com.claimflow.claims_core.security;

import com.claimflow.claims_core.catalog.AppUser;
import com.claimflow.claims_core.catalog.AppUserRepository;
import com.claimflow.claims_core.common.ApiException;
import com.claimflow.claims_core.domain.Role;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserService {
    private final AppUserRepository userRepository;

    public CurrentUserService(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public AppUser requireUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw ApiException.of(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required.");
        }
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> ApiException.of(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "User not found."));
    }

    public AppUser requireCompany(long companyId) {
        AppUser user = requireUser();
        if (user.getCompanyId() != companyId) {
            throw ApiException.of(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied for this company.");
        }
        return user;
    }

    public void requireRole(AppUser user, Role... roles) {
        for (Role r : roles) {
            if (user.getRole() == r) return;
        }
        throw ApiException.of(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have permission for this action.");
    }
}
