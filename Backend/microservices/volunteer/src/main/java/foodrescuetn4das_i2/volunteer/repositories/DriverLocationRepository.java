package foodrescuetn4das_i2.volunteer.repositories;

import foodrescuetn4das_i2.volunteer.entities.DriverLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DriverLocationRepository extends JpaRepository<DriverLocation, UUID> {

    Optional<DriverLocation> findFirstByDriverIdOrderByUpdatedAtDescIdDesc(UUID driverId);
}
