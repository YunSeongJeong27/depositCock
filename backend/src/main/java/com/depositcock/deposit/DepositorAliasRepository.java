package com.depositcock.deposit;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DepositorAliasRepository extends JpaRepository<DepositorAlias, Long> {

    Optional<DepositorAlias> findByDepositorName(String depositorName);
}
