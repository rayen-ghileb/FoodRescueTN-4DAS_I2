package foodrescuetn4das_i2.matching;

import feign.FeignException;
import foodrescuetn4das_i2.matching.client.DonationClient;
import foodrescuetn4das_i2.matching.client.PartnerClient;
import foodrescuetn4das_i2.matching.client.VolunteerClient;
import foodrescuetn4das_i2.matching.entity.*;
import foodrescuetn4das_i2.matching.repository.DonationMatchRepository;
import foodrescuetn4das_i2.matching.repository.OutboxEventRepository;
import foodrescuetn4das_i2.matching.service.MatchingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MatchingApplicationTests {
    private static final String BAKERY = "1", ASSOCIATION = "3";

    @Autowired MatchingService service;
    @Autowired DonationMatchRepository matches;
    @Autowired OutboxEventRepository outbox;
    @Autowired MockMvc mvc;
    @MockitoBean DonationClient donation;
    @MockitoBean PartnerClient partners;
    @MockitoBean VolunteerClient volunteers;

    private final UUID offerId = UUID.randomUUID(), driverId = UUID.randomUUID(), driverUser = UUID.randomUUID();
    private final UUID slotId = UUID.randomUUID();
    private final LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);

    @BeforeEach void otherServices() {
        when(donation.getOffer(offerId.toString())).thenReturn(offer("AVAILABLE", "40"));
        when(donation.reserve(any(), any())).thenReturn(new DonationClient.Reservation("reservation-1", "ACTIVE"));
        when(partners.getPartner(BAKERY)).thenReturn(new PartnerClient.Partner(BAKERY, "El Medina", "BAKERY", "Tunis", 82));
        when(partners.getPartner(ASSOCIATION)).thenReturn(new PartnerClient.Partner(ASSOCIATION, "Baraka", "ASSOCIATION", "Sfax", 50));
        when(partners.checkEligibility(ASSOCIATION)).thenReturn(new PartnerClient.Eligibility(true, "ok"));
        when(volunteers.getDriver(driverId)).thenReturn(new VolunteerClient.Driver(driverId, driverUser));
        when(volunteers.findAvailable(anyDouble(), anyDouble())).thenReturn(List.of(new VolunteerClient.Candidate(driverId, 2.5, new VolunteerClient.Location(36.8, 10.18),
                List.of(new VolunteerClient.Slot(slotId, OffsetDateTime.now().minusHours(1), OffsetDateTime.now().plusDays(3), "FREE")))));
    }

    private static DonationClient.Offer offer(String status, String stock) {
        return new DonationClient.Offer("offer", BAKERY, status, new DonationClient.Location("Tunis", 36.8, 10.18),
                List.of(new DonationClient.Item("bread", "Bread", "BAKERY", new BigDecimal(stock), "kg")));
    }
    private DonationMatch match(String kg) {
        return service.createMatch(offerId, ASSOCIATION, null, new BigDecimal(kg));
    }
    private static void assertStatus(HttpStatus expected, Runnable action) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, action::run).getStatusCode());
    }
    private static RequestPostProcessor as(String role, UUID user) {
        return jwt().jwt(token -> token.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test void fullLifecycleCallsTheOtherServicesAndRecordsTheDelivery() {
        DonationMatch match = match("15");
        assertEquals("PENDING", match.getStatus());
        assertEquals("reservation-1", match.getReservationId());
        assertEquals("Tunis", match.getGovernorate(), "governorate of the donor");

        Pickup pickup = service.createPickup(match.getId(), tomorrow, "test-user");
        DriverAssignment assignment = service.assignDriver(pickup.getId(), driverId, "test-user");
        assertEquals("ASSIGNED", assignment.getStatus());
        verify(volunteers).bookSlot(slotId);
        service.updatePickupStatus(pickup.getId(), "IN_TRANSIT", "test-user");
        assertNotNull(service.updatePickupStatus(pickup.getId(), "DELIVERED", "test-user").getDeliveredAt());

        assertEquals("FULFILLED", service.getMatch(match.getId()).getStatus());
        assertEquals(4, service.statusHistory(pickup.getId()).size());
        assertEquals(List.of("MatchConfirmed", "DriverAssigned", "DeliveryCompleted"),
                outbox.findAll().stream().map(OutboxEvent::getEventType).toList());
        String payload = outbox.findAll().get(2).getPayload();
        for (String field : List.of("eventId", "occurredAt", "\"foodKg\":15", "\"governorate\":\"Tunis\"", "\"donorPartnerId\":\"1\""))
            assertTrue(payload.contains(field), field + " in " + payload);
    }

    @Test void refusesAClosedOfferMissingStockAndAnUnverifiedAssociation() {
        assertStatus(HttpStatus.CONFLICT, () -> match("41"));
        when(partners.checkEligibility(ASSOCIATION)).thenReturn(new PartnerClient.Eligibility(false, "not verified"));
        assertStatus(HttpStatus.CONFLICT, () -> match("5"));
        assertStatus(HttpStatus.CONFLICT, () -> service.createMatch(offerId, BAKERY, null, BigDecimal.ONE));
        when(donation.getOffer(any())).thenReturn(offer("CANCELLED", "40"));
        assertStatus(HttpStatus.CONFLICT, () -> match("5"));
        verify(donation, never()).reserve(any(), any());
    }

    @Test void answers503WhenAnotherServiceIsDown() {
        when(partners.checkEligibility(ASSOCIATION)).thenThrow(mock(FeignException.ServiceUnavailable.class));
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> match("5"));
        when(donation.getOffer(any())).thenThrow(mock(FeignException.NotFound.class));
        assertStatus(HttpStatus.NOT_FOUND, () -> match("5"));
    }

    @Test void cancellingReleasesTheStockAndTheDriver() {
        DonationMatch pending = match("5");
        service.cancelPendingMatch(pending.getId());
        verify(donation).release("reservation-1");

        Pickup pickup = service.createPickup(match("4").getId(), tomorrow, "test");
        service.assignDriver(pickup.getId(), driverId, "test");
        service.updatePickupStatus(pickup.getId(), "CANCELLED", "test");
        verify(volunteers).releaseSlot(slotId);
        verify(donation, times(2)).release("reservation-1");
    }

    @Test void aDeliveryDoesNotFailWhenTheVolunteerServiceIsDown() {
        when(volunteers.releaseSlot(any())).thenThrow(mock(FeignException.ServiceUnavailable.class));
        Pickup pickup = service.createPickup(match("4").getId(), tomorrow, "test");
        service.assignDriver(pickup.getId(), driverId, "test");
        service.updatePickupStatus(pickup.getId(), "IN_TRANSIT", "test");
        assertEquals("DELIVERED", service.updatePickupStatus(pickup.getId(), "DELIVERED", "test").getStatus());
    }

    @Test void listsTheMatchesOfAnAssociation() {
        match("5");
        assertEquals(1, service.listMatches(null).size());
        assertEquals(1, service.listMatches(ASSOCIATION).size());
        assertEquals(0, service.listMatches("99").size());
    }

    @Test void rejectsSkipFromScheduledStraightToDelivered() {
        Pickup pickup = service.createPickup(match("10").getId(), tomorrow, "test");
        assertStatus(HttpStatus.CONFLICT, () -> service.updatePickupStatus(pickup.getId(), "DELIVERED", "test"));
    }

    @Test void allowsReassignmentAfterCancellation() {
        Pickup pickup = service.createPickup(match("4").getId(), tomorrow, "test");
        DriverAssignment first = service.assignDriver(pickup.getId(), driverId, "test");
        assertStatus(HttpStatus.CONFLICT, () -> service.assignDriver(pickup.getId(), driverId, "test"));
        service.cancelAssignment(first.getId(), "test");
        assertEquals("ASSIGNED", service.assignDriver(pickup.getId(), driverId, "test").getStatus());
    }

    @Test void refusesADriverWhoIsNotAvailable() {
        Pickup late = service.createPickup(match("4").getId(), LocalDateTime.now().plusDays(9), "test");
        assertStatus(HttpStatus.CONFLICT, () -> service.assignDriver(late.getId(), driverId, "test"));
        Pickup pickup = service.createPickup(match("4").getId(), tomorrow, "test");
        assertStatus(HttpStatus.CONFLICT, () -> service.assignDriver(pickup.getId(), UUID.randomUUID(), "test"));
    }

    @Test void aNewOfferIsProposedOnceToTheBestAssociationOfTheGovernorate() {
        when(partners.findVerifiedAssociations("Tunis")).thenReturn(new PartnerClient.PartnerPage(List.of(
                new PartnerClient.Partner("7", "Low trust", "ASSOCIATION", "Tunis", 20),
                new PartnerClient.Partner(ASSOCIATION, "Baraka", "ASSOCIATION", "Tunis", 50))));
        service.proposeMatch(offerId);
        service.proposeMatch(offerId); // same event delivered twice
        assertEquals(1, matches.count());
        assertEquals(ASSOCIATION, matches.findAll().get(0).getAssociationId());
        assertEquals(0, new BigDecimal("40").compareTo(matches.findAll().get(0).getQuantityKg()));
    }

    @Test void noAssociationInTheGovernorateLeavesTheOfferAvailable() {
        when(partners.findVerifiedAssociations("Tunis")).thenReturn(new PartnerClient.PartnerPage(List.of()));
        service.proposeMatch(offerId);
        assertEquals(0, matches.count());
    }

    @Test void rolesAreChecked() throws Exception {
        String body = "{\"offerId\":\"" + offerId + "\",\"associationId\":\"3\",\"quantityKg\":5}";
        mvc.perform(post("/api/matches").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches").with(as("DONOR", driverUser)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/api/matches").with(as("ASSOCIATION", driverUser)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(get("/api/matching/hello")).andExpect(status().isOk());
    }

    @Test void onlyTheAssignedDriverChangesTheStatus() throws Exception {
        Pickup pickup = service.createPickup(match("4").getId(), tomorrow, "test");
        service.assignDriver(pickup.getId(), driverId, "test");
        String path = "/api/pickups/" + pickup.getId() + "/status", body = "{\"status\":\"IN_TRANSIT\"}";
        mvc.perform(patch(path).with(as("DRIVER", UUID.randomUUID())).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(patch(path).with(as("DRIVER", driverUser)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }
}
