package foodrescuetn4das_i2.volunteer;

import foodrescuetn4das_i2.volunteer.entities.AvailabilitySlot;
import foodrescuetn4das_i2.volunteer.entities.DriverLocation;
import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.entities.SlotStatus;
import foodrescuetn4das_i2.volunteer.entities.Vehicle;
import foodrescuetn4das_i2.volunteer.entities.VerificationStatus;
import foodrescuetn4das_i2.volunteer.repositories.AvailabilitySlotRepository;
import foodrescuetn4das_i2.volunteer.repositories.DriverLocationRepository;
import foodrescuetn4das_i2.volunteer.repositories.DriverProfileRepository;
import foodrescuetn4das_i2.volunteer.repositories.DriverReviewRepository;
import foodrescuetn4das_i2.volunteer.repositories.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("local-testing")
@AutoConfigureMockMvc
class LocalTestingApiTests {

    private static final UUID LOCAL_TEST_USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DriverProfileRepository driverProfileRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private DriverLocationRepository driverLocationRepository;

    @Autowired
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Autowired
    private DriverReviewRepository driverReviewRepository;

    @BeforeEach
    void cleanPersistentScenarioData() {
        driverProfileRepository.findByUserId(LOCAL_TEST_USER_ID)
                .ifPresent(driver -> driverProfileRepository.deleteById(driver.getId()));
        driverProfileRepository.flush();
    }

    @Test
    void swaggerDoesNotRequireAuthenticationInLocalTestingProfile() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/drivers'].post.security").doesNotExist());

        mockMvc.perform(get("/api/admin/drivers"))
                .andExpect(status().isOk());
    }

    @Test
    void canCreateAndReadDriverProfileWithoutCredentials() throws Exception {
        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"maxTravelKm": 25}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId", is(LOCAL_TEST_USER_ID.toString())))
                .andExpect(jsonPath("$.verificationStatus", is("PENDING")));

        mockMvc.perform(get("/api/drivers/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxTravelKm", is(25)));
    }

    @Test
    void canApproveDriverAndSearchAndBookAvailabilityWithoutCredentials() throws Exception {
        DriverProfile driver = verifiedDriver();
        AvailabilitySlot slot = availableSlot(driver);
        activeVehicle(driver);
        currentLocation(driver);

        mockMvc.perform(get("/api/drivers/available")
                        .queryParam("lat", "36.8")
                        .queryParam("lng", "10.2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].driverId", is(driver.getId().toString())))
                .andExpect(jsonPath("$[0].availableSlots[0].id", is(slot.getId().toString())));

        mockMvc.perform(post("/api/drivers/availability/{slotId}/book", slot.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("BOOKED")));

        mockMvc.perform(post("/api/drivers/availability/{slotId}/release", slot.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("FREE")));

        mockMvc.perform(patch("/api/admin/drivers/{driverId}/verification", driver.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus":"REJECTED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus", is("REJECTED")));
    }

    @Test
    void canSubmitDriverReviewWithoutCredentials() throws Exception {
        DriverProfile driver = verifiedDriver();
        UUID pickupId = UUID.randomUUID();

        mockMvc.perform(post("/api/drivers/{driverId}/reviews", driver.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pickupId":"%s","score":5,"comment":"Arrived on time"}
                                """.formatted(pickupId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.score", is(5)));

        assertEquals(1, driverReviewRepository.findAllByDriverIdOrderByCreatedAtDescIdDesc(driver.getId()).size());
    }

    private DriverProfile verifiedDriver() {
        DriverProfile driver = new DriverProfile();
        driver.setUserId(LOCAL_TEST_USER_ID);
        driver.setVerificationStatus(VerificationStatus.VERIFIED);
        driver.setMaxTravelKm(100);
        return driverProfileRepository.saveAndFlush(driver);
    }

    private AvailabilitySlot availableSlot(DriverProfile driver) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDriver(driver);
        slot.setStartsAt(OffsetDateTime.now().minusMinutes(1));
        slot.setEndsAt(OffsetDateTime.now().plusHours(1));
        slot.setStatus(SlotStatus.FREE);
        return availabilitySlotRepository.saveAndFlush(slot);
    }

    private void activeVehicle(DriverProfile driver) {
        Vehicle vehicle = new Vehicle();
        vehicle.setDriver(driver);
        vehicle.setType("VAN");
        vehicle.setCapacityKg(new BigDecimal("100.00"));
        vehicle.setRefrigerated(true);
        vehicle.setActive(true);
        vehicleRepository.saveAndFlush(vehicle);
    }

    private void currentLocation(DriverProfile driver) {
        DriverLocation location = new DriverLocation();
        location.setDriver(driver);
        location.setLatitude(36.8);
        location.setLongitude(10.2);
        location.setUpdatedAt(OffsetDateTime.now());
        driverLocationRepository.saveAndFlush(location);
    }
}
