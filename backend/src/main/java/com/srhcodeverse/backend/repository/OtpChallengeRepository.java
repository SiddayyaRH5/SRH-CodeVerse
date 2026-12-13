package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.OtpChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from OtpChallenge c where c.email = :email and c.purpose = :purpose "
            + "and c.consumedAt is null order by c.createdAt desc")
    Optional<OtpChallenge> findActiveForUpdate(@Param("email") String email,
                                               @Param("purpose") String purpose);

    Optional<OtpChallenge> findFirstByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
            String email, String purpose);

    long countByEmailAndPurposeAndCreatedAtAfter(String email, String purpose, Instant cutoff);

    List<OtpChallenge> findByEmailAndConsumedAtIsNull(String email);

    boolean existsByEmailAndPurposeAndConsumedAtIsNotNull(String email, String purpose);
}
