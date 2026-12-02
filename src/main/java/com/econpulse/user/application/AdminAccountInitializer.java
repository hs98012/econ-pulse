package com.econpulse.user.application;

import com.econpulse.user.domain.User;
import com.econpulse.user.domain.UserRole;
import com.econpulse.user.infrastructure.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 환경 변수로 관리자 이메일·비밀번호가 주어졌을 때만 관리자 계정을 한 번 생성한다.
 * 이미 같은 이메일이 있으면 역할이나 비밀번호를 바꾸지 않는다.
 */
@Component
@EnableConfigurationProperties(AdminAccountProperties.class)
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final AdminAccountProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminAccountInitializer(
            AdminAccountProperties properties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.configured()) {
            return;
        }
        String email = EmailNormalizer.normalize(properties.email());
        if (userRepository.existsByEmail(email)) {
            LOGGER.atInfo().addKeyValue("event", "bootstrap_admin_skipped").log("bootstrap_admin_skipped");
            return;
        }
        userRepository.save(new User(
                email,
                passwordEncoder.encode(properties.password()),
                properties.nicknameOrDefault(),
                UserRole.ADMIN
        ));
        LOGGER.atInfo().addKeyValue("event", "bootstrap_admin_created").log("bootstrap_admin_created");
    }
}
