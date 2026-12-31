package com.mosaic.backend.auth;

import com.mosaic.backend.common.RegisterCompanyRequest;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mosaic.backend.pipeline.PipelineStageService;
import com.mosaic.backend.blueprint.BlueprintService;
import com.mosaic.backend.billing.BillingService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final CompanyRepository companyRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PipelineStageService pipelineStageService;
    private final BlueprintService blueprintService;

    // When true, password sign-in needs a verified email. Off by default so local testing is unchanged.
    @Value("${mosaic.auth.require-email-verification:false}")
    private boolean requireEmailVerification;

    public boolean isEmailVerificationRequired() {
        return requireEmailVerification;
    }

    @Transactional
    public Long registerCompany(RegisterCompanyRequest req) {
        return createCompany(req, false, null);
    }

    // Same as registerCompany, but the owner's email was proven by Google
    @Transactional
    public Long registerCompanyWithGoogle(RegisterCompanyRequest req, String googleSub) {
        return createCompany(req, true, googleSub);
    }

    private Long createCompany(RegisterCompanyRequest req, boolean emailVerified, String googleSub) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email already registered");
        }
        String code = (req.blueprintCode() == null || req.blueprintCode().isBlank())
                ? null : req.blueprintCode().trim();
        if (code != null && !blueprintService.exists(code)) {
            throw new IllegalArgumentException("Unknown blueprintCode");
        }
        if (req.personalization() != null && code == null) {
            throw new IllegalArgumentException("personalization needs a blueprintCode");
        }

        Company company = new Company();
        company.setName(req.companyName());
        company.setBusinessType(req.businessType());
        company.setPlanStatus("TRIAL");
        company.setTrialEndsAt(Instant.now().plus(BillingService.TRIAL_DAYS, ChronoUnit.DAYS));
        companyRepository.save(company);

        AppUser owner = new AppUser();
        owner.setCompanyId(company.getId());
        owner.setFullName(req.ownerName());
        owner.setEmail(email);
        owner.setPasswordHash(passwordEncoder.encode(req.password()));
        owner.setRole(Role.OWNER);
        owner.setEmailVerified(emailVerified);
        owner.setGoogleSub(googleSub);
        userRepository.save(owner);

        if (code != null) {
            blueprintService.applyToCompany(company.getId(), code,
                    Boolean.TRUE.equals(req.sampleData()), req.personalization());
        } else {
            pipelineStageService.createDefaults(company.getId());
        }
        return company.getId();
    }

    public LoginResponse login(LoginRequest req) {
        AppUser user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .filter(AppUser::isActive)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        // Checked only after the password is right, so a stranger learns nothing about the account
        if (requireEmailVerification && !user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        String token = jwtService.generateToken(user);
        return new LoginResponse(token, user.getCompanyId(),
                user.getRole().name(), user.getFullName());
    }
}