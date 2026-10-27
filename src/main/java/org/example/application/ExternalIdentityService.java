package org.example.application;

import lombok.RequiredArgsConstructor;
import org.example.domain.ExternalIdentity;
import org.example.domain.User;
import org.example.exception.AccountLinkRequiredException;
import org.example.repository.ExternalIdentityRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExternalIdentityService {

    private final ExternalIdentityRepository externalIdentityRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public Optional<User> findUserByGoogleSubject(String subject) {
        return externalIdentityRepository
                .findByProviderAndProviderSubject("google", subject)
                .map(ExternalIdentity::getUser);
    }

    @Transactional
    public User findOrCreateGoogleUser(String subject, String email, String name) {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(email, "email");

        Optional<User> oidcUser = findUserByGoogleSubject(subject);
        if (oidcUser.isPresent()) {
            return oidcUser.get();
        }

        if (userRepository.existsByEmail(email)) {
            throw new AccountLinkRequiredException("An existing account must be linked explicitly");
        }

        User newUser = userRepository.save(new User(name, email));

        ExternalIdentity newExternalIdentity = new ExternalIdentity(newUser, "google", subject);
        externalIdentityRepository.save(newExternalIdentity);

        return newUser;
    }
}
