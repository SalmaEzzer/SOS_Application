package com.sos.backend.resource.repository;

import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ResourceRepository extends JpaRepository<Resource, UUID>, JpaSpecificationExecutor<Resource> {

    @Query("SELECT r FROM Resource r WHERE r.id = :id AND r.publicationStatus = :pubStatus AND r.moderationStatus = :modStatus AND r.archivedAt IS NULL")
    Optional<Resource> findPublicById(
            @Param("id") UUID id,
            @Param("pubStatus") PublicationStatus pubStatus,
            @Param("modStatus") ModerationStatus modStatus
    );

    @Query("SELECT r FROM Resource r WHERE r.id IN :ids AND r.publicationStatus = :pubStatus AND r.moderationStatus = :modStatus AND r.archivedAt IS NULL")
    List<Resource> findPublicByIdIn(
            @Param("ids") Collection<UUID> ids,
            @Param("pubStatus") PublicationStatus pubStatus,
            @Param("modStatus") ModerationStatus modStatus
    );

    @Query("SELECT r FROM Resource r WHERE r.publicationStatus = 'PUBLISHED' AND r.moderationStatus = 'APPROVED' AND r.archivedAt IS NULL")
    Page<Resource> findAllPublic(Pageable pageable);
}
