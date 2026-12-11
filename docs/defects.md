# Controlled defect set — Week 11

These defects are deliberate, temporary faults used to measure whether a test suite detects
behaviour changes. They are stored as patch files and are **never committed to the application
source**. The runner applies one patch, runs the manual suite, records the result, and reverts
the patch.

Apply/revert all automatically:

```bash
./scripts/run-defects.sh
```

The runner requires a clean `sample-api/src` tree and PostgreSQL. Results are written to
`docs/results/defect-detection.md`; per-defect Maven logs are in `sample-api/target/defect-*.log`.

## Defect table

| ID | Patch | File | Defect | Expected detecting test |
|----|-------|------|--------|-------------------------|
| D1 | `01-remove-user-age-minimum.patch` | `UserRequest.java` | Remove the minimum age validation, so age 0 is accepted | `UserApiTest.ageOutsideRangeReturns400` |
| D2 | `02-allow-user-age-121.patch` | `UserRequest.java` | Change the maximum age from 120 to 121 | `UserApiTest.ageOutsideRangeReturns400` |
| D3 | `03-duplicate-email-wrong-status.patch` | `DuplicateEmailException.java` | Return 400 instead of 409 for a duplicate email | `UserApiTest.duplicateEmailReturns409` |
| D4 | `04-allow-cancel-shipped-order.patch` | `OrderService.java` | Allow a shipped order to be cancelled | `OrderApiTest.cannotCancelShippedOrder` |
| D5 | `05-remove-stock-check.patch` | `OrderService.java` | Remove the stock check, so an order can exceed stock | `OrderApiTest.insufficientStockReturns409` |
| D6 | `06-allow-pending-to-shipped.patch` | `OrderService.java` | Allow `PENDING` to jump directly to `SHIPPED` | `OrderApiTest.invalidStatusTransitionReturns409` |

## Detection result

Run on 2026-12-11: **6/6 defects detected** by the manual JUnit 5 + REST Assured suite.

The full table, durations and log references are in
[`docs/results/defect-detection.md`](results/defect-detection.md).

## How to add a defect

1. Make the intended temporary change in `sample-api/src`.
2. Generate a patch from the repository root:
   `git diff -- sample-api/src > docs/defects/NN-short-name.patch`
3. Revert the source change: `git checkout -- sample-api/src`.
4. Add the patch to this table and to `docs/results/defect-detection.md` after running it.
5. Never commit the defect as application code.
