package com.sos.backend.auth.repository;

import com.sos.backend.auth.entity.UserSession;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from UserSession s where s.id = :id")
    Optional<UserSession> findByIdForUpdate(@Param("id") UUID id);

    @Query("select s from UserSession s where s.userId = :userId and s.revokedAt is null")
    List<UserSession> findUnrevokedByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("update UserSession s set s.revokedAt = :now, s.revocationReason = :reason where s.userId = :userId and s.revokedAt is null")
    int revokeAllForUser(@Param("userId") UUID userId, @Param("now") Instant now,
                         @Param("reason") UserSession.RevocationReason reason);
}
