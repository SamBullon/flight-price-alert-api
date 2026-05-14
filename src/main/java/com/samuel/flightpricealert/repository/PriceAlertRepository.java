package com.samuel.flightpricealert.repository;

import com.samuel.flightpricealert.domain.PriceAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PriceAlertRepository extends JpaRepository<PriceAlert, String> {

    List<PriceAlert> findByUserId(String userId);

    List<PriceAlert> findByStatus(PriceAlert.AlertStatus status);

    List<PriceAlert> findByOriginAndDestinationAndStatus(
        String origin, String destination, PriceAlert.AlertStatus status
    );

    Optional<PriceAlert> findByIdAndUserId(String id, String userId);

    /**
     * Efficient query to find all active alerts for a specific route.
     * Called during price-check cycles to avoid full table scans.
     */
    @Query("""
        SELECT a FROM PriceAlert a
        WHERE a.origin = :origin
          AND a.destination = :destination
          AND a.status = 'ACTIVE'
    """)
    List<PriceAlert> findActiveAlertsForRoute(
        @Param("origin") String origin,
        @Param("destination") String destination
    );

    long countByUserIdAndStatus(String userId, PriceAlert.AlertStatus status);
}
