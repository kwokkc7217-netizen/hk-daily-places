package com.hkdaily.places.repository;

import com.hkdaily.places.model.Place;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlaceRepository extends JpaRepository<Place, Long> {

    List<Place> findByStatusOrderByPublishedAtDesc(Place.Status status);

    Page<Place> findByStatus(Place.Status status, Pageable pageable);

    Page<Place> findByCategoryAndStatus(Place.Category category, Place.Status status, Pageable pageable);

    Optional<Place> findBySlug(String slug);

    Optional<Place> findBySlugAndStatus(String slug, Place.Status status);

    List<Place> findByCategoryAndStatusOrderByPublishedAtDesc(Place.Category category, Place.Status status);

    @Modifying
    @Query("UPDATE Place p SET p.viewCount = p.viewCount + 1 WHERE p.id = :id")
    void incrementViewCount(@Param("id") Long id);

    /** Fallback search: used when Mongo is off or down. Title + description ILIKE substring. */
    @Query("SELECT p FROM Place p WHERE p.status = :status"
            + " AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%'))"
            + " OR LOWER(p.description) LIKE LOWER(CONCAT('%', :q, '%')))"
            + " ORDER BY p.publishedAt DESC")
    List<Place> searchPublished(@Param("status") Place.Status status,
                                @Param("q") String q,
                                Pageable pageable);
}
