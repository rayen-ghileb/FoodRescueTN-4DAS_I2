package foodrescuetn4das_i2.volunteer.services;

import foodrescuetn4das_i2.volunteer.dto.request.CreateDriverReviewRequest;
import foodrescuetn4das_i2.volunteer.dto.response.DriverReviewResponse;
import foodrescuetn4das_i2.volunteer.entities.DriverReview;
import foodrescuetn4das_i2.volunteer.repositories.DriverReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class DriverReviewService {

    private final DriverProfileService driverProfileService;
    private final DriverReviewRepository driverReviewRepository;

    public DriverReviewService(
            DriverProfileService driverProfileService,
            DriverReviewRepository driverReviewRepository
    ) {
        this.driverProfileService = driverProfileService;
        this.driverReviewRepository = driverReviewRepository;
    }

    public DriverReviewResponse create(UUID driverId, UUID reviewerUserId, CreateDriverReviewRequest request) {
        var driver = driverProfileService.findById(driverId);
        if (driverReviewRepository.existsByPickupIdAndReviewerUserId(request.pickupId(), reviewerUserId)) {
            throw new DomainConflictException("This reviewer has already reviewed this pickup");
        }

        DriverReview review = new DriverReview();
        review.setDriver(driver);
        review.setPickupId(request.pickupId());
        review.setReviewerUserId(reviewerUserId);
        review.setScore(request.score());
        review.setComment(request.comment());
        review.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC));
        return toResponse(driverReviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public List<DriverReviewResponse> listForDriver(UUID driverId) {
        driverProfileService.findById(driverId);
        return driverReviewRepository.findAllByDriverIdOrderByCreatedAtDescIdDesc(driverId).stream()
                .map(DriverReviewService::toResponse)
                .toList();
    }

    private static DriverReviewResponse toResponse(DriverReview review) {
        return new DriverReviewResponse(
                review.getId(),
                review.getDriver().getId(),
                review.getPickupId(),
                review.getScore(),
                review.getComment(),
                review.getCreatedAt()
        );
    }
}
