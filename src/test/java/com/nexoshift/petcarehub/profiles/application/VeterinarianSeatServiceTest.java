package com.nexoshift.petcarehub.profiles.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.IamExternalService;
import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.SubscriptionsExternalService;
import com.nexoshift.petcarehub.profiles.application.internal.seats.VeterinarianSeatService;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Clinic;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Veterinarian;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.AccountId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.ClinicId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.UserId;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.ClinicRepository;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.VeterinarianRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Seats of the clinic plan: only veterinarians with an active IAM user take one. */
class VeterinarianSeatServiceTest {

  private static final ClinicId CLINIC = new ClinicId(3L);

  private VeterinarianRepository veterinarians;
  private ClinicRepository clinics;
  private IamExternalService iam;
  private SubscriptionsExternalService subscriptions;
  private VeterinarianSeatService service;

  @BeforeEach
  void setUp() {
    veterinarians = mock(VeterinarianRepository.class);
    clinics = mock(ClinicRepository.class);
    iam = mock(IamExternalService.class);
    subscriptions = mock(SubscriptionsExternalService.class);
    service = new VeterinarianSeatService(veterinarians, clinics, iam, subscriptions);
  }

  private static Veterinarian vet(long userId) {
    return new Veterinarian(new UserId(userId), CLINIC, "vet" + userId + "@petcare.test");
  }

  @Test
  @DisplayName("Deactivated veterinarians do not take a seat")
  void countsOnlyActiveUsers() {
    when(veterinarians.findByClinicId(CLINIC)).thenReturn(List.of(vet(10L), vet(11L), vet(12L)));
    when(iam.existsActiveUser(10L)).thenReturn(true);
    when(iam.existsActiveUser(11L)).thenReturn(false);
    when(iam.existsActiveUser(12L)).thenReturn(true);

    assertThat(service.countOccupiedSeats(CLINIC)).isEqualTo(2);
  }

  @Test
  @DisplayName("The subscription is locked before the seats are counted against the plan")
  void locksThenChecks() {
    when(veterinarians.findByClinicId(CLINIC)).thenReturn(List.of(vet(10L)));
    when(iam.existsActiveUser(10L)).thenReturn(true);

    service.ensureSeatAvailable(50L, CLINIC);

    var order = inOrder(subscriptions);
    order.verify(subscriptions).lockActiveSubscription(50L);
    order.verify(subscriptions).ensureVeterinarianRegistrationAllowed(50L, 1L);
  }

  @Test
  @DisplayName("Reactivating a veterinarian checks the seats of their clinic account")
  void reactivationOfAVeterinarian() {
    when(veterinarians.findByUserId(new UserId(11L))).thenReturn(Optional.of(vet(11L)));
    when(clinics.findById(3L)).thenReturn(Optional.of(new Clinic(new AccountId(50L))));
    when(veterinarians.findByClinicId(CLINIC)).thenReturn(List.of(vet(10L), vet(11L)));
    when(iam.existsActiveUser(10L)).thenReturn(true);

    service.ensureSeatForReactivation(11L);

    verify(subscriptions).ensureVeterinarianRegistrationAllowed(50L, 1L);
  }

  @Test
  @DisplayName("A member without a veterinarian profile takes no seat")
  void reactivationOfAUserWithoutProfile() {
    when(veterinarians.findByUserId(new UserId(11L))).thenReturn(Optional.empty());

    service.ensureSeatForReactivation(11L);

    verify(subscriptions, never()).ensureVeterinarianRegistrationAllowed(anyLong(), anyLong());
  }
}
