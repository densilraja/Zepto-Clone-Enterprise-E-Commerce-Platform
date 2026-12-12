# Zepto backend

Spring Boot 3.5 / Java 21 API. See the [root README](../README.md) for running the whole stack and
[docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md) for the design.

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # needs the env vars from .env.example
./mvnw verify                                           # all checks and tests (Docker required)
./mvnw -Pquick verify                                   # compile + unit tests only
./mvnw spotless:apply                                   # format
```

| Profile | Use |
| --- | --- |
| `dev` | Local work: sample data, Swagger UI public, readable logs, non-secure refresh cookie for http |
| `test` | Automated tests (Testcontainers MySQL, GreenMail) |
| `prod` | Containers: JSON logs, HSTS, actuator on port 8081 |

Required environment: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `RAZORPAY_KEY_ID`,
`RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`. Everything else has a default in
`src/main/resources/application.yml`.
