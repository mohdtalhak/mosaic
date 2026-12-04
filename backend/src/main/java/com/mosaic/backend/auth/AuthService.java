package com.mosaic.backend.auth;

import com.mosaic.backend.common.RegisterCompanyRequest;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mosaic.backend.pipeline.PipelineStageService;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final CompanyRepository companyRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PipelineStageService pipelineStageService;

    @Transactional
    public Long registerCompany(RegisterCompanyRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new IllegalArgumentException("Email already registered");
        }

        Company company = new Company();
        company.setName(req.companyName());
        company.setBusinessType(req.businessType());
        companyRepository.save(company);
        pipelineStageService.createDefaults(company.getId());

        AppUser owner = new AppUser();
        owner.setCompanyId(company.getId());
        owner.setFullName(req.ownerName());
        owner.setEmail(req.email());
        owner.setPasswordHash(passwordEncoder.encode(req.password()));
        owner.setRole(Role.OWNER);
        userRepository.save(owner);

        return company.getId();
    }

    public LoginResponse login(LoginRequest req) {
        AppUser user = userRepository.findByEmail(req.email())
                .filter(AppUser::isActive)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        String token = jwtService.generateToken(user);
        return new LoginResponse(token, user.getCompanyId(),
                user.getRole().name(), user.getFullName());
    }
}