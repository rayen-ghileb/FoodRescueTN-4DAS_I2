package foodrescuetn4das_i2.surprise.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "surprise_baskets")
public class SurpriseBasket {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // External Donation Offer UUID; no cross-service association.
    @Column(name = "offer_id", nullable = false)
    private UUID offerId;

    // Food item of the offer and kg taken from it for one basket. Null for baskets older than V4.
    @Column(name = "food_item_id", length = 64)
    private String foodItemId;

    @Column(name = "weight_kg", precision = 10, scale = 3)
    private BigDecimal weightKg;

    // Copied from the offer, so collecting a basket does not depend on the Donation service.
    @Column(name = "donor_partner_id", length = 64)
    private String donorPartnerId;

    @Column(name = "food_category", length = 100)
    private String foodCategory;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "quantity_available", nullable = false)
    private Integer quantityAvailable;

    @Column(length = 100)
    private String governorate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private BasketStatus status;

    @OneToMany(mappedBy = "surpriseBasket", fetch = FetchType.LAZY)
    private List<BasketOrder> orders = new ArrayList<>();

    @OneToMany(mappedBy = "surpriseBasket", fetch = FetchType.LAZY)
    private List<BasketDescription> descriptions = new ArrayList<>();

    public UUID getId() {
        return id;
    }

    public UUID getOfferId() {
        return offerId;
    }

    public void setOfferId(UUID offerId) {
        this.offerId = offerId;
    }

    public String getFoodItemId() {
        return foodItemId;
    }

    public void setFoodItemId(String foodItemId) {
        this.foodItemId = foodItemId;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(BigDecimal weightKg) {
        this.weightKg = weightKg;
    }

    public String getDonorPartnerId() {
        return donorPartnerId;
    }

    public void setDonorPartnerId(String donorPartnerId) {
        this.donorPartnerId = donorPartnerId;
    }

    public String getFoodCategory() {
        return foodCategory;
    }

    public void setFoodCategory(String foodCategory) {
        this.foodCategory = foodCategory;
    }

    /** False for the baskets created before they were linked to a donation. */
    public boolean isLinkedToStock() {
        return foodItemId != null && weightKg != null;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getQuantityAvailable() {
        return quantityAvailable;
    }

    public void setQuantityAvailable(Integer quantityAvailable) {
        this.quantityAvailable = quantityAvailable;
    }

    public String getGovernorate() {
        return governorate;
    }

    public void setGovernorate(String governorate) {
        this.governorate = governorate;
    }

    public BasketStatus getStatus() {
        return status;
    }

    public void setStatus(BasketStatus status) {
        this.status = status;
    }

    public List<BasketOrder> getOrders() {
        return orders;
    }

    public List<BasketDescription> getDescriptions() {
        return descriptions;
    }
}
