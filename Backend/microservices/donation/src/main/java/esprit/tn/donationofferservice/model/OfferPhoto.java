package esprit.tn.donationofferservice.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class OfferPhoto {
    private String id;
    private String fileUrl;
    private Instant uploadedAt;
}