# Coverage results — Week 10

> This is the historical partial-suite result. Week 12 repeated full 15-endpoint generation three
> times; see [`experiment.md`](experiment.md) and [`experiment.csv`](experiment.csv) for the
> current comparison.

Date: 2026-12-10  
Project ID: `91`  
Approved AI tests: **4**

## Overall coverage

| Suite | Line covered | Line total | Line % | Branch covered | Branch total | Branch % |
|-------|-------------:|-----------:|-------:|---------------:|-------------:|---------:|
| Manual (JUnit + REST Assured) | 327 | 347 | 94.24% | 37 | 47 | 78.72% |
| Gemini AI suite | 110 | 347 | 31.70% | 3 | 47 | 6.38% |

## AI execution summary

- Run ID: `148708ec-08ba-4422-818e-e476145c6ba7`
- Total executed: 4
- Passed: 4
- Failed: 0
- Invalid: 0
- Error: 0
- Skipped: 0
- Duration: 1028 ms

## Per-class comparison

| Class | Manual line | Manual branch | AI line | AI branch |
|-------|------------:|--------------:|--------:|----------:|
| `com.example.sampleapi.SampleApiApplication` | 33.33% | 0.00% | 100.00% | 0.00% |
| `com.example.sampleapi.auth.Account` | 81.82% | 0.00% | 18.18% | 0.00% |
| `com.example.sampleapi.auth.AuthController` | 100.00% | 0.00% | 50.00% | 0.00% |
| `com.example.sampleapi.auth.AuthResponse` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.auth.AuthService` | 100.00% | 87.50% | 19.44% | 0.00% |
| `com.example.sampleapi.auth.AuthSession` | 78.95% | 0.00% | 10.53% | 0.00% |
| `com.example.sampleapi.auth.DuplicateAccountException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.auth.InvalidCredentialsException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.auth.LoginRequest` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.auth.PasswordConfig` | 100.00% | 0.00% | 100.00% | 0.00% |
| `com.example.sampleapi.auth.RefreshTokenRequest` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.auth.RegisterRequest` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.common.ApiException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.common.ErrorResponse` | 100.00% | 50.00% | 100.00% | 50.00% |
| `com.example.sampleapi.common.GlobalExceptionHandler` | 60.00% | 0.00% | 45.00% | 0.00% |
| `com.example.sampleapi.common.OpenApiConfig` | 100.00% | 0.00% | 100.00% | 0.00% |
| `com.example.sampleapi.order.InsufficientStockException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.order.Order` | 100.00% | 0.00% | 8.70% | 0.00% |
| `com.example.sampleapi.order.OrderConflictException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.order.OrderController` | 100.00% | 0.00% | 42.86% | 0.00% |
| `com.example.sampleapi.order.OrderNotFoundException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.order.OrderRequest` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.order.OrderResponse` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.order.OrderService` | 96.23% | 79.31% | 9.43% | 0.00% |
| `com.example.sampleapi.order.OrderStatus` | 100.00% | 0.00% | 100.00% | 0.00% |
| `com.example.sampleapi.order.OrderUpdateRequest` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.product.Product` | 100.00% | 0.00% | 72.22% | 0.00% |
| `com.example.sampleapi.product.ProductController` | 100.00% | 0.00% | 50.00% | 0.00% |
| `com.example.sampleapi.product.ProductNotFoundException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.product.ProductRequest` | 100.00% | 0.00% | 100.00% | 0.00% |
| `com.example.sampleapi.product.ProductResponse` | 100.00% | 0.00% | 100.00% | 0.00% |
| `com.example.sampleapi.product.ProductService` | 96.00% | 75.00% | 48.00% | 50.00% |
| `com.example.sampleapi.user.DuplicateEmailException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.user.User` | 100.00% | 0.00% | 13.33% | 0.00% |
| `com.example.sampleapi.user.UserController` | 100.00% | 0.00% | 37.50% | 0.00% |
| `com.example.sampleapi.user.UserNotFoundException` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.user.UserRequest` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.user.UserResponse` | 100.00% | 0.00% | 0.00% | 0.00% |
| `com.example.sampleapi.user.UserService` | 95.00% | 75.00% | 15.00% | 0.00% |

## Stored evaluation reports

| Approach | Line % | Branch % |
|----------|-------:|---------:|
| MANUAL | 94.24% | 78.72% |
| CLOUD_AI | 31.70% | 6.38% |

## Reproduction

```bash
PROJECT_ID=91 ./scripts/run-coverage.sh
```

Manual HTML report: `sample-api/target/site/jacoco/index.html`  
AI HTML report: `sample-api/target/site/jacoco-ai/index.html`
