package foodrescuetn4das_i2.volunteer;

import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverLocationRequest;
import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverProfileRequest;
import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverReviewRequest;
import foodrescuetn4das_i2.volunteer.dto.request.CreateVehicleRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DriverDtoValidationTests {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void rejectsNonPositiveMaxTravelDistance() {
        var request = new CreateDriverProfileRequest(0);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsCoordinatesOutsideWgs84Bounds() {
        var request = new CreateDriverLocationRequest(91.0, 10.0);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsReviewScoresOutsideOneThroughFive() {
        var request = new CreateDriverReviewRequest(UUID.randomUUID(), 6, null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void acceptsValidVehicleDetails() {
        var request = new CreateVehicleRequest("VAN", new BigDecimal("125.50"), true, true);

        assertTrue(validator.validate(request).isEmpty());
    }
}
