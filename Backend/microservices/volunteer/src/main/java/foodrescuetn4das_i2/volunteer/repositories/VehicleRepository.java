package foodrescuetn4das_i2.volunteer.repositories;

import foodrescuetn4das_i2.volunteer.entities.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    List<Vehicle> findAllByDriverIdOrderByIdAsc(UUID driverId);

    List<Vehicle> findAllByDriverIdAndActiveTrueOrderByIdAsc(UUID driverId);
}
