package com.samuel.flightpricealert.repository;

import com.samuel.flightpricealert.domain.FlightPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface FlightPriceRepository extends JpaRepository<FlightPrice, String> {

    Optional<FlightPrice> findByOriginAndDestinationAndCurrency(
        String origin, String destination, String currency
    );
}
