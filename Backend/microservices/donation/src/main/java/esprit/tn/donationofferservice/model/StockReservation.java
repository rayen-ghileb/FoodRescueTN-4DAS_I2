package esprit.tn.donationofferservice.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "stock_reservations")
@Getter
@Setter
@NoArgsConstructor
public class StockReservation {

    @Id
    private String id;

    @Indexed
    private String offerId;
    private String foodItemId;

    private String sourceType;
    private String sourceId;
    private BigDecimal quantity;
    private Instant expiresAt;
    private ReservationStatus status;
}