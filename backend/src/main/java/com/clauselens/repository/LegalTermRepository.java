package com.clauselens.repository;

import com.clauselens.entity.LegalTerm;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface LegalTermRepository extends JpaRepository<LegalTerm, UUID> {

    @Query("""
            select t from LegalTerm t
            where (:search is null or lower(t.term) like lower(concat('%', :search, '%')))
              and (:category is null or upper(t.category) = upper(:category))
            """)
    Page<LegalTerm> search(@Param("search") String search, @Param("category") String category, Pageable pageable);

    Optional<LegalTerm> findByTermIgnoreCase(String term);
}
