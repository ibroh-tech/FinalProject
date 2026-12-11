# Controlled defect detection — manual suite

Date: 2026-12-11  
Command: `./scripts/run-defects.sh`  
Suite: manual JUnit 5 + REST Assured (sample-api)

| Patch | Defect | Expected detecting test | Detected | Duration |
|-------|--------|--------------------------|----------|----------|
| 01-remove-user-age-minimum.patch | Remove the minimum age validation (age 0 becomes accepted) | UserApiTest.ageOutsideRangeReturns400 | Yes | 26s |
| 02-allow-user-age-121.patch | Change the maximum age from 120 to 121 | UserApiTest.ageOutsideRangeReturns400 | Yes | 21s |
| 03-duplicate-email-wrong-status.patch | Return 400 instead of 409 for a duplicate email | UserApiTest.duplicateEmailReturns409 | Yes | 20s |
| 04-allow-cancel-shipped-order.patch | Allow a shipped order to be cancelled | OrderApiTest.cannotCancelShippedOrder | Yes | 20s |
| 05-remove-stock-check.patch | Remove the order stock check | OrderApiTest.insufficientStockReturns409 | Yes | 20s |
| 06-allow-pending-to-shipped.patch | Allow PENDING to jump directly to SHIPPED | OrderApiTest.invalidStatusTransitionReturns409 | Yes | 20s |

Detected **6/6** controlled defects.

Each patch was applied with `git apply`, the suite was run, and the patch was
reverted with `git apply -R`. Test logs are in `sample-api/target/defect-*.log`.
