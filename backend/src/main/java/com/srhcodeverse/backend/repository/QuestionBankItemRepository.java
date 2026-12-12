package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.QuestionBankItem;
import com.srhcodeverse.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionBankItemRepository extends JpaRepository<QuestionBankItem, Long> {
    List<QuestionBankItem> findByOwnerOrderByCreatedAtDesc(User owner);
    Optional<QuestionBankItem> findByIdAndOwner(Long id, User owner);
}
