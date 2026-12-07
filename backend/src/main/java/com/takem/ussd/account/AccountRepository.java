package com.takem.ussd.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository
        extends JpaRepository<Account, UUID> {

    List<Account> findByActiveTrueOrderByFullNameAsc();

    Optional<Account> findByIdAndActiveTrue(UUID id);

    Optional<Account> findByPhoneNumberAndActiveTrue(String phoneNumber);
}