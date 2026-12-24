# SmartCampus — Account Activation Guide

1. Admin creates a student (via Bulk Import) or teacher (`POST /api/v1/admin/teachers`) in `PENDING_ACTIVATION` state.
2. Admin issues a one-time `SecureRandom` token (`POST /api/v1/admin/accounts/{userId}/activation-token`); only its SHA-256 hash is stored in `account_activation_tokens`.
3. User submits `identifier`, `token`, and permanent `newPassword` to `POST /api/v1/auth/activate`.
4. `AccountActivationTokenJpaRepository.findForConsumptionByTokenHash` uses `PESSIMISTIC_WRITE` locking so concurrent requests cannot consume the same token twice.
5. Legacy `FIRST3 + DDMMYYYY` format is disabled by default and never used for production login.
