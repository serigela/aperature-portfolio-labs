# Security, privacy and deployment boundaries

This is a local educational tool, not an internet-facing application. The default bind is 127.0.0.1; Compose publishes only to localhost. The simulated account is shared across every browser accessing the server. Default demo mode has no login. Optional local owner/observer authorization is available, but both identities see the same fictional account. Never publish the full-stack instance on a public host.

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

Before production: enforce TLS, managed authentication and durable account-scoped authorization; extend CSRF defenses and add rate limiting; separate accounts; protect secrets using a managed vault; introduce versioned migrations; implement security scanning, integration tests against PostgreSQL, backup/restore and observability; implement immutable audit storage and retention policy; perform threat modeling and external security review.

No claim of regulatory compliance is made. An actual financial application needs formal risk, security and compliance approvals.

### Additional local browser controls
- Non-cacheable API responses; deny framing, disable MIME sniffing and suppress referrer URL disclosure.
- Reject cross-origin browser API mutations using Origin and Fetch Metadata. Header-less local CLI traffic is intentionally still allowed; direct clients can forge headers. The origin check alone is not authentication, full CSRF protection, rate limiting or tenant authorization.
- Server-generated request correlation UUIDs are returned in response headers and scoped to the synchronous request thread's logging context. Incoming IDs are not trusted; these IDs never determine execution idempotency.
- The reconciliation monitor logs bounded status names and snapshot numbers instead of SQL, balances or exception messages.

Keep the running service bound to loopback; a public source repository does not make a deployed instance safe to expose.

### Optional authenticated local mode
- Spring Security checks BCrypt-encoded owner/observer credentials per request; default demo mode remains intentionally unauthenticated. No credential is returned to the terminal.
- Explicit write allowlist and owner-only Actuator diagnostics. Both roles may run read-only POST previews with standard session-bound CSRF protection.
- Local Host allowlist mitigates common browser DNS-rebinding attempts, but is not a network firewall. Do not override the loopback deployment boundary.
- Fixed authentication outcome metrics contain neither usernames nor credentials. The client revokes capabilities after session verification failure and never automatically retries writes.
- See [local access setup and limitations](LOCAL_ACCESS.md). Separate account ownership remains unimplemented.

### Ownership boundary (single-account foundation)

V7 marks account-owned rows and scopes persistence reads/writes to the fixed,
server-side local account. Neither the owner nor observer role maps to a
different portfolio; a caller cannot select a different account. This is not
multi-tenant authentication or tenant isolation. Before enabling multiple
accounts, introduce principal-to-account membership, composite business keys,
per-account consumer checkpoints, authorization checks and cross-account
negative tests. Shared simulated quote state must also be separated from
account reset behavior.
