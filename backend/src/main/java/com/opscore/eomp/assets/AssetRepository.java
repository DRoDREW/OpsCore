package com.opscore.eomp.assets;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetRepository extends JpaRepository<AssetEntity, UUID> {
    @Query("""
            select asset from AssetEntity asset
            where asset.organization.id = :organizationId
              and asset.archivedAt is null
              and (:status is null or asset.status = :status)
              and (:query is null or lower(asset.name) like lower(concat('%', :query, '%'))
                   or lower(asset.assetTag) like lower(concat('%', :query, '%')))
            """)
    Page<AssetEntity> search(
            @Param("organizationId") UUID organizationId,
            @Param("status") AssetStatus status,
            @Param("query") String query,
            Pageable pageable);

    Optional<AssetEntity> findByIdAndOrganization_IdAndArchivedAtIsNull(UUID id, UUID organizationId);
}
