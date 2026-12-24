# Security, privacy and deployment boundaries

This is a local educational tool, not an internet-facing application. The default bind is 127.0.0.1; Compose publishes only to localhost. The simulated account is shared across every browser accessing the server. There is no login or account authorization, so do not publish the full-stack instance on a public host.

Controls implemented:
- Cash and inventory validation occurs on the backend; values are not trusted from the UI.
- SQL parameter binding for user-supplied values.
- Database unique order ID, row lock, transactional writes and constraints.
- No brokerage API or real client data.
- Request IDs contain only a restricted character set.
- Reset requires an explicit confirmation header, and the UI warns the user.
- The container runs as an unprivileged user; DB password is injected via environment.
- No hardcoded real credentials. Keep .env and data/ out of Git.
- Actuator excludes sensitive endpoints such as env and configprops.

Before production: enforce TLS, authentication and role-based authorization; add CSRF defenses and rate limiting; separate accounts; protect secrets using a managed vault; introduce versioned migrations; implement security scanning, integration tests against PostgreSQL, backup/restore and observability; implement immutable audit storage and retention policy; perform threat modeling and external security review.

No claim of regulatory compliance is made. An actual financial application needs formal risk, security and compliance approvals.
