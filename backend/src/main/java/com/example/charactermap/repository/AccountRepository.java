package com.example.charactermap.repository;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Account.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByUsername(String username);

    Optional<Account> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    Optional<Account> findFirstByRoleOrderByIdAsc(Role role);
}
