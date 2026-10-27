package org.example.repository;

import org.example.domain.ExternalIdentity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ExternalIdentityRepository
        extends JpaRepository<ExternalIdentity, UUID> {
    @EntityGraph(attributePaths = "user")
    Optional<ExternalIdentity> findByProviderAndProviderSubject(String provider, String providerSubject);
}