package esprit.tn.donationofferservice.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PickupLocation {
    private String id;
    private String address;
    private Double latitude;
    private Double longitude;
}