package com.hkdaily.places.repository;

import com.hkdaily.places.model.MapLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface MapLocationRepository extends JpaRepository<MapLocation, Long> {
    List<MapLocation> findByPlaceIdOrderById(Long placeId);

    /** Deleting a post also clears its branches (the FK must not leave orphan rows). */
    @Modifying
    @Transactional
    void deleteByPlaceId(Long placeId);
}
