package com.opscore.eomp.organizations;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvitationRepository extends JpaRepository<InvitationEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from InvitationEntity invitation where invitation.tokenHash = :tokenHash")
    Optional<InvitationEntity> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
