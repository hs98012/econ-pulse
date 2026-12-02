package com.econpulse.user.application;

import com.econpulse.user.application.port.AccessTokenIssuer;
import com.econpulse.user.domain.User;
import com.econpulse.user.domain.UserRole;
import com.econpulse.user.infrastructure.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokenIssuer
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
    }

    @Transactional
    public UserResult signup(SignupCommand command) {
        String email = EmailNormalizer.normalize(command.email());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException();
        }
        User user = new User(
                email,
                passwordEncoder.encode(command.password()),
                command.nickname().trim(),
                UserRole.USER
        );
        try {
            return UserResult.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateEmailException();
        }
    }

    @Transactional(readOnly = true)
    public LoginResult login(LoginCommand command) {
        User user = userRepository.findByEmail(EmailNormalizer.normalize(command.email()))
                .filter(found -> passwordEncoder.matches(command.password(), found.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        AccessTokenIssuer.IssuedAccessToken token = accessTokenIssuer.issue(user.getId(), user.getRole());
        return new LoginResult(token.value(), token.expiresInSeconds(), UserResult.from(user));
    }

    @Transactional(readOnly = true)
    public UserResult findById(Long userId) {
        return userRepository.findById(userId)
                .map(UserResult::from)
                .orElseThrow(UserNotFoundException::new);
    }
}
