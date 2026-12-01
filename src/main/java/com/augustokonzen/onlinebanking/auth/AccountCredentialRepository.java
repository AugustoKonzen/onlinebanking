package com.augustokonzen.onlinebanking.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountCredentialRepository extends JpaRepository<AccountCredential, Long> {

    Optional<AccountCredential> findByUsername(String username);

    boolean existsByUsername(String username);
}
