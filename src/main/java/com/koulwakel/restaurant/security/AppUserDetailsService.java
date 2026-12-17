package com.koulwakel.restaurant.security;

import com.koulwakel.restaurant.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chargement des comptes pour Spring Security (formulaire de connexion et HTTP Basic).
 * On peut se connecter avec son identifiant ou son email. Le mot de passe est vérifié par
 * Spring Security avec le {@code BCryptPasswordEncoder} (voir PasswordConfig).
 */
@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login) {
        if (login == null || login.isBlank()) {
            throw new UsernameNotFoundException("Identifiant vide");
        }
        return userRepository.findByLogin(login.trim())
                .map(AppUserDetails::from)
                .orElseThrow(() -> new UsernameNotFoundException("Aucun compte pour l'identifiant " + login));
    }
}
