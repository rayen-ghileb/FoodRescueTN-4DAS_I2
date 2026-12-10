package esprit.tn.donationofferservice.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "donation_offers")
@Getter
@Setter
@NoArgsConstructor
public class DonationOffer {

    @Id
    private String id;

    @Indexed
    private String donorPartnerId;

    private Instant pickupWindowStart;
    private Instant pickupWindowEnd;

    @Indexed
    private OfferStatus status;

    @CreatedDate
    private Instant createdAt;

    @Version
    private Long version;

    private List<FoodItem> items = new ArrayList<>();

    private PickupLocation pickupLocation;

    private List<OfferPhoto> photos = new ArrayList<>();
}