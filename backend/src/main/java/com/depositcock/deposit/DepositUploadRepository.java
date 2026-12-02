package com.depositcock.deposit;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DepositUploadRepository extends JpaRepository<DepositUpload, Long> {

    List<DepositUpload> findByAccountKeyOrderByIdDesc(String accountKey);

    Optional<DepositUpload> findByIdAndAccountKey(Long id, String accountKey);
}
