package esprit.tn.donationofferservice.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class FoodItem {
    private String id;
    private String name;
    private String category;
    private BigDecimal quantityAvailable;
    private String unit;
    private Instant expiresAt;
}