package com.smartcampus.security;

import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads {@link SmartCampusUserDetails} by normalized login identifier (USN, Faculty ID, or Admin ID).
 */
@Service
public class SmartCampusUserDetailsService implements UserDetailsService {

    private final UserJpaRepository userRepository;

    public SmartCampusUserDetailsService(UserJpaRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String rawIdentifier) throws UsernameNotFoundException {
        if (rawIdentifier == null || rawIdentifier.trim().isEmpty()) {
            throw new UsernameNotFoundException("Invalid credentials");
        }
        String normalized = rawIdentifier.trim().toUpperCase();
        return userRepository.findByLoginIdentifier(normalized)
                .map(SmartCampusUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
}
