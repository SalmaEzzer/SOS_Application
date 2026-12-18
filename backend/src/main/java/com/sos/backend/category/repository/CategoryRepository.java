package com.sos.backend.category.repository;

import com.sos.backend.category.entity.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CategoryRepository extends JpaRepository<Category, UUID> {
    Optional<Category> findByCode(String code);
    List<Category> findByParentIdAndIsActiveTrue(UUID parentId);
    Page<Category> findByIsActiveTrue(Pageable pageable);
    Page<Category> findByParentIdAndIsActiveTrue(UUID parentId, Pageable pageable);
}
