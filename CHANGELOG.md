# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog 1.1.0](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning 2.0.0](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.2.0] - 2026-12-02

New features for the daily work of the clinic. Everything is additive: no endpoint was removed, no request changed and responses only gained new fields. The frontend keeps working without changes.

### Added
- **Clinical Attention**
    - Complete or suspend a treatment: `PUT /api/v1/clinical-consultations/{consultationId}/treatments/{treatmentId}/complete` (reason optional) and `/suspend` (reason required). Any active veterinarian of the clinic can do it, also after the consultation was completed; only `ACTIVE` treatments change (409 otherwise). `TreatmentResource` adds `statusReason`, `statusChangedAt` and `statusChangedByVeterinarianId`.
    - Clinic agenda: `GET /api/v1/clinical-consultations?clinicId={id}&status={status}` lists the consultations of the clinic, newest first; `status` is optional (`CREATED` is the waiting room). Only veterinarians of that clinic (403 otherwise).
- **Profiles & Organization**
    - Discharge a patient: `PUT /api/v1/clinics/{clinicId}/patients/{petId}/discharge` with an optional `reason`. Only the clinic admin; 409 while the pet has an open consultation in the clinic. The link is kept (`dischargedAt`, `dischargeReason` in `ClinicPatientResource`), the pet leaves the patient list and the clinic loses access to its profile and history. Registering the pet again with its `petCode` readmits it.
- **Medical History**
    - Upcoming vaccinations: `GET /api/v1/pets/{petId}/medical-history/upcoming-vaccinations?days=30` (owner or treating veterinarian) and `GET /api/v1/clinics/{clinicId}/upcoming-vaccinations?days=30` (veterinarians of the clinic, current patients only). Only the latest dose of each vaccine counts; overdue boosters are included with `overdue: true`. `days` goes from 1 to 365.
    - Void a record entered by mistake: `PUT /api/v1/pets/{petId}/medical-history/allergies/{allergyId}/void` (the owner who reported it or a treating veterinarian) and `/vaccinations/{vaccinationId}/void` (a veterinarian of the clinic that recorded it), with a required `reason`. Voided records are kept for audit (`?includeVoided=true` on `GET /medical-history`) and leave the history, the reminders and the AI context. `AllergyResource` and `VaccinationResource` add `voidedAt` and `voidReason`.

### Changed
- **Profiles & Organization**
    - A discharged patient no longer counts as a patient of the clinic anywhere: patient list, pet and owner profiles, temporary history access, consultations, exams and AI.

## [2.1.0] - 2026-11-27

Business fixes found in the final review. No endpoint was removed and no response field was renamed, but read **Changed** before updating the frontend: two requests now behave differently.

### Added
- **Profiles & Organization**
    - Archive and restore a pet: `PUT /api/v1/pets/{petId}/archive` and `PUT /api/v1/pets/{petId}/restore`. An archived pet does not count for the plan limit, cannot be edited, cannot be registered as a patient and cannot start new consultations; its history can still be read. `PetResource` adds `status` (`ACTIVE`, `ARCHIVED`) and `archivedAt`.
- **Clinical Exams**
    - When a consultation is cancelled, its exams that are still `REQUESTED` are cancelled too (reason "Consulta cancelada: ..."). Exams already in process keep going.
- **AI Assistance**
    - The clinical report PDF now shows the clinic (name, RUC, address, phone), the veterinarian (name, CMVP, specialty), the patient and the owner, the four SOAP blocks, the AI alerts and a signature line, with the PetCare Hub colours.
    - The owner chat also uses the last 3 completed vision analyses of the pet, always as orientative information.

### Changed
- **Subscriptions**
    - `POST /api/v1/accounts/{accountId}/subscriptions` while the subscription is still `PENDING` (not paid) now changes the plan and answers 201 with the same subscription; the open Stripe checkout of the old plan is expired. After a cancellation or expiration, it starts the subscription again. With an `ACTIVE` subscription it still answers 409.
- **Clinical Exams**
    - `indication` is required when requesting an exam (1 to 500 characters); without it the API answers 400.
- **Profiles & Organization**
    - Veterinarian seats of the plan count only veterinarians whose user is active: deactivating a member frees the seat, and activating them again needs a free seat (409 when the plan is full).
- **AI Assistance**
    - The owner chat only answers about the pet; for other topics it says it can only help with that pet.

### Fixed
- **Clinical Attention**
    - A pet could have several open consultations at the same time. Now a new consultation answers 409 while another one is `SCHEDULED` or `IN_PROGRESS`.
- **Profiles & Organization**
    - Pets that the owner no longer has kept counting for the plan limit forever.
    - Deactivated veterinarians kept taking a seat of the plan.
- **Subscriptions**
    - An owner or clinic that chose the wrong plan, or cancelled, could not subscribe again.

## [2.0.2] - 2026-11-26

### Fixed
- Tests: the second copy of the profile facade test also used account 77, which the live Stripe tests can reach in CI.

## [2.0.1] - 2026-11-26

### Fixed
- Tests: two integration tests created a clinic for the same account, so the build failed depending on the test order.

## [2.0.0] - 2026-11-26

This is the final release of the project. It contains breaking changes for API clients: read the **BREAKING** items before updating the frontend or the mobile app.

### Added
- **IAM**
    - Sign in with Google: `POST /api/v1/authentication/google-sign-in` with a Google ID token (`GOOGLE_CLIENT_ID`).
- **Profiles & Organization**
    - The owner grants a clinic temporary access (1 to 72 hours) to the history recorded by other clinics, renews it and revokes it (`/api/v1/pets/{petId}/history-access-grants`).
- **AI Assistance**
    - AI credits: each vision analysis uses 1 computer vision credit and each LLM answer uses 1 LLM credit; the credit is released if the model fails.
- **Platform**
    - `SWAGGER_ENABLED` turns off Swagger UI and the OpenAPI document in production.
    - Startup validation: the API does not start if a Stripe, Google, OpenAI or Roboflow setting is missing, and it names each one.

### Changed
- **BREAKING – Profiles**: registering a pet or a veterinarian, including the clinic holder's veterinarian profile, requires an active subscription (`403`) and respects the plan limits (`409`). Accounts without a subscription must activate a plan first.
- **BREAKING – AI Assistance**: requires an active subscription and available credits (`403` / `409`).
- Clinical Attention, Clinical Exams, Medical History and AI Assistance show the records of other clinics only with an active access grant of the owner. Allergies are always visible.
- The AI assistant uses as backgrounds only the consultations the veterinarian can see.
- **BREAKING – Configuration**: `GOOGLE_CLIENT_ID`, `OPENAI_API_KEY`, `ROBOFLOW_API_KEY`, `ROBOFLOW_SKIN_MODEL_ID` and `ROBOFLOW_RADIOGRAPH_MODEL_ID` are required. OpenAI and Roboflow are always used outside the tests.
- **BREAKING – Subscriptions**: simulated payments are off by default also in `dev`; set `SUBSCRIPTIONS_SIMULATED_PAYMENTS_ENABLED=true` only to seed data.

### Removed
- **BREAKING**: the fake LLM, the fake vision model and the demo pets (`AI_LLM_PROVIDER=fake`, `AI_VISION_PROVIDER=fake`, `AI_ACL_MODE=stub`). They now exist only in the automated tests.

### Security
- **BREAKING**: registering a clinic patient requires the `petCode` shared by the owner (`400` without it, `403` with a wrong code).
- A clinic no longer sees the consultations, exams, vaccinations and timeline entries recorded by other clinics without the owner's permission.
- Test suite with 486 tests on an in-memory H2 database.

## [1.4.0] - 2026-11-25

### Added
- **AI Assistance**
    - LLM clinical assistant: SOAP draft for the veterinarian with the pet's backgrounds, regenerations, decision (accept, edit, reject) and PDF report of the confirmed draft.
    - Plain-language explanations for the pet owner about a consultation.
    - `fake` and `openai` LLM providers (`AI_LLM_PROVIDER`).
- **Clinical Attention**
    - Consultation summaries for other contexts (backgrounds of the AI assistant).
- **Subscriptions**
    - Simulated payments for development and demos (`SUBSCRIPTIONS_SIMULATED_PAYMENTS_ENABLED`).

### Changed
- OpenPDF is used again for the AI clinical report.
- Test suite with 450 tests on an in-memory H2 database.

## [1.3.0] - 2026-11-25

### Added
- **Medical History**
    - New bounded context: allergies, vaccinations and a timeline per pet.
    - The timeline is filled from completed consultations and validated exam results.
- **Clinical Exams**
    - `ExamResultValidatedIntegrationEvent` when a veterinarian validates a result.

### Changed
- The consultation completed integration event includes the clinic of the consultation.
- Test suite with 372 tests on an in-memory H2 database.

## [1.2.0] - 2026-11-25

### Added
- **Clinical Attention**
    - Treatments and prescriptions (1 to 15 medications) in a consultation in progress.
    - The consultation response includes `treatments` and `prescriptions`.
- Test suite with 359 tests on an in-memory H2 database.

## [1.1.0] - 2026-11-25

### Added
- **Subscriptions**
    - Plans for pet owners and clinics (`PET_OWNER_BASIC`, `PET_OWNER_PREMIUM`, `CLINIC_BASIC`, `CLINIC_PREMIUM`).
    - Subscriptions per account with Stripe checkout, webhook synchronization, payment history and invoices.
    - Scheduled cancellation and reactivation.
    - Plan entitlements, registration limits and monthly AI credits with reservations.

- **Tests**
    - Stripe webhook signatures verified with the real Stripe library (wrong secret, tampered body, replayed signature).
    - Payment flow with Stripe test doubles: checkout, `checkout.session.completed` → `ACTIVE`, duplicated events, `PAST_DUE`, wrong plan and cancellation.
    - Startup validation of the Stripe settings.
    - Opt-in live tests against Stripe test mode, enabled only when `STRIPE_SECRET_KEY` starts with `sk_test_`.
- **CI**
    - The test job passes the Stripe test-mode keys from the repository secrets to the live tests when they are configured.

### Changed
- `GET /api/v1/plans` is public.
- The API validates the `STRIPE_*` variables at startup and does not start if one is missing or malformed, naming each problem.
- Stripe checkout returns to the frontend (`/subscription?checkout=success|cancelled`) by default.

### Removed
- Empty checkout controller and resource of Subscriptions.
- Test suite with 345 tests on an in-memory H2 database.

## [1.0.2] - 2026-11-12

### Changed
- CD pipeline builds the Docker image on the GitHub runner and pushes it to Azure Container Registry (ACR Tasks are not available on Azure for Students).

## [1.0.1] - 2026-11-12

### Fixed
- Swagger UI and generated URLs now use HTTPS behind the Azure Container Apps ingress (`server.forward-headers-strategy=framework`).

### Changed
- Project version set to `1.0.1` in `pom.xml`.

## [1.0.0] - 2026-11-11

First stable release, delivered at the end of **Sprint 1**.

### Added
- **IAM**
    - Sign-up for pet owner and clinic accounts, and sign-in with JWT.
    - Password recovery by e-mail with single-use, expiring tokens.
    - Clinic members with a temporary password, activation and deactivation.
    - Roles `ROLE_PET_OWNER`, `ROLE_CLINIC_ADMIN` and `ROLE_VETERINARIAN`.
- **Profiles & Organization**
    - Pet owners and pets, with a unique pet code and photo.
    - Clinics, veterinarians and clinic patients.
    - Consulting rooms and assignment of veterinarians to rooms.
- **Clinical Attention**
    - Consultation lifecycle: `CREATED`, `IN_PROGRESS`, `COMPLETED` and `CANCELLED`.
    - Anamnesis, physiological assessments, clinical findings, diagnoses and re-evaluations.
- **Clinical Exams**
    - Exam requests from a consultation, start, result registration, validation, completion and cancellation.
    - Image, video and PDF attachments up to 10 MB, stored locally or in Amazon S3.
    - Clinic worklist with filters.
- **AI Assistance**
    - Computer vision analyses for skin photos (object detection) and X-rays (classification), linked to the pet and to the consultation.
    - Offline `fake` provider for development and demos.
- **Platform**
    - Multi-stage `Dockerfile` (Maven + Eclipse Temurin 25 JRE) running as a non-root user.
    - `prod` profile ready for Azure Container Apps and Azure Database for MySQL, with files stored on Amazon S3.
    - GitHub Actions: continuous integration on every pull request and deployment to Azure on release tags.
    - Swagger UI documentation.
    - Global error handling with a common error format.
    - Test suite with 302 tests on an in-memory H2 database.

### Changed
- Upgraded to **Java 25 (LTS)** and **Spring Boot 4.1.2**.
- Upgraded jjwt to 0.13.0, springdoc-openapi to 3.2.0 and AWS SDK to 2.58.0.

### Removed
- Unused OpenPDF dependency.
- Temporary S3 test endpoint (`/api/v1/test/s3`).

### Security
- Passwords are hashed with BCrypt.
- The `prod` profile does not start without an explicit `JWT_SECRET`.
- Access rules between contexts: a veterinarian only works with patients of their clinic, and an owner only sees their own pets.
- Owners only see exam results after a veterinarian validates them.

[Unreleased]: https://github.com/NexoShift/petcarehub-web-services/compare/v2.2.0...develop
[2.2.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v2.1.0...v2.2.0
[2.1.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v2.0.2...v2.1.0
[2.0.2]: https://github.com/NexoShift/petcarehub-web-services/compare/v2.0.1...v2.0.2
[2.0.1]: https://github.com/NexoShift/petcarehub-web-services/compare/v2.0.0...v2.0.1
[2.0.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v1.4.0...v2.0.0
[1.4.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v1.3.0...v1.4.0
[1.3.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v1.2.0...v1.3.0
[1.2.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v1.1.0...v1.2.0
[1.1.0]: https://github.com/NexoShift/petcarehub-web-services/compare/v1.0.2...v1.1.0
[1.0.2]: https://github.com/NexoShift/petcarehub-web-services/releases/tag/v1.0.2
[1.0.1]: https://github.com/NexoShift/petcarehub-web-services/releases/tag/v1.0.1
[1.0.0]: https://github.com/NexoShift/petcarehub-web-services/releases/tag/v1.0.0
