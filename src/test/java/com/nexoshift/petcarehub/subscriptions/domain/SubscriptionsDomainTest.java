package com.nexoshift.petcarehub.subscriptions.domain;

import com.nexoshift.petcarehub.subscriptions.domain.exceptions.AiCreditLimitExceededException;
import com.nexoshift.petcarehub.subscriptions.domain.exceptions.InvalidAiCreditReservationStateException;
import com.nexoshift.petcarehub.subscriptions.domain.exceptions.InvalidSubscriptionStatusException;
import com.nexoshift.petcarehub.subscriptions.domain.exceptions.PaymentSynchronizationException;
import com.nexoshift.petcarehub.subscriptions.domain.exceptions.RegistrationLimitExceededException;
import com.nexoshift.petcarehub.subscriptions.domain.model.aggregates.AiCreditPeriod;
import com.nexoshift.petcarehub.subscriptions.domain.model.aggregates.Plan;
import com.nexoshift.petcarehub.subscriptions.domain.model.aggregates.Subscription;
import com.nexoshift.petcarehub.subscriptions.domain.model.commands.CreateSubscriptionCommand;
import com.nexoshift.petcarehub.subscriptions.domain.model.valueobjects.AiCreditType;
import com.nexoshift.petcarehub.subscriptions.domain.model.valueobjects.PlanCode;
import com.nexoshift.petcarehub.subscriptions.domain.model.valueobjects.PlanLimits;
import com.nexoshift.petcarehub.subscriptions.domain.model.valueobjects.SubscriptionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SubscriptionsDomainTest {

  private static Plan plan(PlanCode code, PlanLimits limits) {
    var plan = new Plan(code, code.name(), new BigDecimal("10.00"), limits);
    ReflectionTestUtils.setField(plan, "id", 1L);
    return plan;
  }

  private static Subscription pending(Plan plan) {
    var subscription = new Subscription(new CreateSubscriptionCommand(7L, 1L), plan);
    ReflectionTestUtils.setField(subscription, "id", 3L);
    return subscription;
  }

  private static Subscription active(Plan plan) {
    var subscription = pending(plan);
    var start = Instant.now().minus(1, ChronoUnit.DAYS);
    subscription.synchronizeBilling("cus_1", "sub_1", SubscriptionStatus.ACTIVE,
        start, start.plus(30, ChronoUnit.DAYS), false);
    return subscription;
  }

  private static Plan ownerBasic() {
    return plan(PlanCode.PET_OWNER_BASIC, new PlanLimits(2, null, 1, 2));
  }

  @Test
  @DisplayName("Plan limits need exactly one of max pets or max veterinarians")
  void planLimitsNeedOneResource() {
    assertThatThrownBy(() -> new PlanLimits(2, 3, 1, 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PlanLimits(null, null, 1, 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PlanLimits(0, null, 1, 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("Registration limit allows below the maximum and rejects at the maximum")
  void registrationLimit() {
    var limits = new PlanLimits(2, null, 1, 1);

    limits.ensurePetRegistrationAllowed(1);
    assertThatThrownBy(() -> limits.ensurePetRegistrationAllowed(2))
        .isInstanceOf(RegistrationLimitExceededException.class);
  }

  @Test
  @DisplayName("A new subscription is PENDING and not active")
  void newSubscriptionIsPending() {
    var subscription = pending(ownerBasic());

    assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.PENDING);
    assertThat(subscription.isActive()).isFalse();
  }

  @Test
  @DisplayName("A paid period activates the subscription")
  void paidPeriodActivates() {
    assertThat(active(ownerBasic()).isActive()).isTrue();
  }

  @Test
  @DisplayName("Billing for an expired period leaves the subscription PAST_DUE")
  void expiredPeriodIsPastDue() {
    var subscription = pending(ownerBasic());
    var start = Instant.now().minus(40, ChronoUnit.DAYS);

    subscription.synchronizeBilling("cus_1", "sub_1", SubscriptionStatus.ACTIVE,
        start, start.plus(30, ChronoUnit.DAYS), false);

    assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.PAST_DUE);
    assertThat(subscription.isActive()).isFalse();
  }

  private static Plan ownerPremium() {
    var plan = plan(PlanCode.PET_OWNER_PREMIUM, new PlanLimits(6, null, 4, 15));
    ReflectionTestUtils.setField(plan, "id", 2L);
    return plan;
  }

  @Test
  @DisplayName("A subscription that was never paid can change its plan; the old checkout is forgotten")
  void changesPlanBeforePayment() {
    var subscription = pending(ownerBasic());
    subscription.startCheckoutAttempt();
    subscription.assignCheckoutSession("cs_1", "https://checkout.stripe.com/c/pay/cs_1",
        Instant.now().plus(1, ChronoUnit.HOURS));

    subscription.changePlanBeforePayment(ownerPremium());

    assertThat(subscription.getPlan().getCode()).isEqualTo(PlanCode.PET_OWNER_PREMIUM);
    assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.PENDING);
    assertThat(subscription.getStripeCheckoutSessionId()).isNull();
    assertThat(subscription.hasCheckoutAttempt()).isFalse();
  }

  @Test
  @DisplayName("A paid subscription cannot change its plan before payment, nor restart while ACTIVE")
  void paidSubscriptionKeepsItsPlan() {
    var subscription = active(ownerBasic());

    assertThat(subscription.allowsPlanChangeBeforePayment()).isFalse();
    assertThat(subscription.allowsNewSubscription()).isFalse();
    assertThatThrownBy(() -> subscription.changePlanBeforePayment(ownerPremium()))
        .isInstanceOf(InvalidSubscriptionStatusException.class);
    assertThatThrownBy(() -> subscription.restart(ownerPremium()))
        .isInstanceOf(InvalidSubscriptionStatusException.class);
  }

  @Test
  @DisplayName("A cancelled subscription restarts as PENDING with the new plan and no Stripe data")
  void restartsAfterCancellation() {
    var subscription = active(ownerBasic());
    var start = Instant.now().minus(1, ChronoUnit.DAYS);
    subscription.synchronizeBilling("cus_1", "sub_1", SubscriptionStatus.CANCELED,
        start, start.plus(30, ChronoUnit.DAYS), false);
    assertThat(subscription.allowsNewSubscription()).isTrue();

    subscription.restart(ownerPremium());

    assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.PENDING);
    assertThat(subscription.getPlan().getCode()).isEqualTo(PlanCode.PET_OWNER_PREMIUM);
    assertThat(subscription.getStripeSubscriptionId()).isNull();
    assertThat(subscription.getStripeCustomerId()).isNull();
    assertThat(subscription.getCurrentPeriodEnd()).isNull();
    assertThat(subscription.isActive()).isFalse();

    // The new payment binds a new Stripe customer and subscription.
    subscription.synchronizeBilling("cus_2", "sub_2", SubscriptionStatus.ACTIVE,
        Instant.now().minus(1, ChronoUnit.HOURS), Instant.now().plus(30, ChronoUnit.DAYS), false);
    assertThat(subscription.isActive()).isTrue();
  }

  @Test
  @DisplayName("Billing cannot switch to another Stripe subscription")
  void billingCannotChangeStripeSubscription() {
    var subscription = active(ownerBasic());
    var start = Instant.now();

    assertThatThrownBy(() -> subscription.synchronizeBilling("cus_1", "sub_other",
        SubscriptionStatus.ACTIVE, start, start.plus(30, ChronoUnit.DAYS), false))
        .isInstanceOf(PaymentSynchronizationException.class);
  }

  @Test
  @DisplayName("Credits: reserve, confirm and release keep the balance right")
  void creditLifecycle() {
    var period = new AiCreditPeriod(active(ownerBasic()));

    period.reserve(AiCreditType.LLM);
    period.reserve(AiCreditType.LLM);
    assertThat(period.getLlmAvailable()).isZero();

    period.confirm(AiCreditType.LLM);
    period.release(AiCreditType.LLM);

    assertThat(period.getLlmConsumed()).isEqualTo(1);
    assertThat(period.getLlmReserved()).isZero();
    assertThat(period.getLlmAvailable()).isEqualTo(1);
  }

  @Test
  @DisplayName("Credits: no reservation beyond the monthly limit")
  void creditLimit() {
    var period = new AiCreditPeriod(active(ownerBasic()));
    period.reserve(AiCreditType.COMPUTER_VISION);

    assertThatThrownBy(() -> period.reserve(AiCreditType.COMPUTER_VISION))
        .isInstanceOf(AiCreditLimitExceededException.class);
  }

  @Test
  @DisplayName("Credits: confirming without a reservation is rejected")
  void confirmWithoutReservation() {
    var period = new AiCreditPeriod(active(ownerBasic()));

    assertThatThrownBy(() -> period.confirm(AiCreditType.COMPUTER_VISION))
        .isInstanceOf(InvalidAiCreditReservationStateException.class);
  }
}
