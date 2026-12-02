package com.depositcock.deposit;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomBankHeaderRepository extends JpaRepository<CustomBankHeader, Long> {

    List<CustomBankHeader> findAllByOrderByBankNameAscFileTypeAsc();

    Optional<CustomBankHeader> findByBankNameAndFileType(String bankName, StatementType fileType);
}
