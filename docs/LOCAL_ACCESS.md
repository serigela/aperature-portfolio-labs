# Local access-control lab

Aperture remains a single-account, loopback-only educational paper-trading simulator. Optional local access control lets two fictional identities share that same paper portfolio with different permissions. It is **not tenant isolation** and is not suitable for public deployment. Never enter real financial credentials or client data.

## Enable for local Maven runs

Use a separate terminal and set two different strong local-only passwords. No password is supplied by default.

```bash
export APERTURE_AUTH_ENABLED=true
export APERTURE_OWNER_NAME=owner
export APERTURE_OBSERVER_NAME=observer
read -rsp 'Local owner password: ' APERTURE_OWNER_PASSWORD; echo
read -rsp 'Local observer password: ' APERTURE_OBSERVER_PASSWORD; echo
export APERTURE_OWNER_PASSWORD APERTURE_OBSERVER_PASSWORD
mvn spring-boot:run
```

Use `http://127.0.0.1:8080` or `http://localhost:8080`; the browser prompts for HTTP Basic credentials. Try the two identities in separate browser profiles. Basic credentials can be cached by a browser; close the private/profile session or clear its credentials to switch users. There is intentionally no misleading application logout button.

For Docker Compose, set the same variables in the ignored local `.env` file. Use unique local-only values; environment variables are visible to processes and container administrators. Only the loopback host port is published. The host-name guard rejects unexpected host names; it is not a source-IP firewall or network authentication.

| Capability | Owner | Observer |
|---|---|---|
| Portfolio, market, positions, ledger/CSV, risk reports, streamed snapshots | Yes | Yes |
| Read-only scenario and allocation preview POSTs | Yes | Yes |
| Buy, sell, place or cancel conditional orders | Yes | No |
| Pause/change feed, demo reset | Yes | No |
| Actuator health/metrics | Yes | No |

Unknown write endpoints are denied unless explicitly authorized. Authorization is enforced on the server regardless of UI state. Missing/invalid credentials return 401, and insufficient roles or invalid CSRF return 403. Cross-origin mutation checks remain active. Authentication uses BCrypt hashes in memory and credentials are checked on each request; there is no persistent authenticated login session. The standard session-backed CSRF token is issued by GET /api/session, in a no-store response, and required for unsafe verbs even if a preview is read-only.

## CLI exercise

Use curl's interactive password prompt (`-u owner`, without an inline password). In a disposable local directory obtain the session and cookie, then submit one fictional order with the same cookie jar and token. The token is masked by Spring Security, not an account credential.

```bash
curl -u owner -c cookies.txt http://127.0.0.1:8080/api/session > local-session.json
token=$(python3 -c 'import json; print(json.load(open("local-session.json"))["csrfToken"])')
curl -u owner -b cookies.txt -H "X-CSRF-TOKEN: $token" \
  -H 'Content-Type: application/json' \
  -d '{"id":"access-lab","symbol":"AAPL","side":"buy","qty":1}' \
  http://127.0.0.1:8080/api/orders
rm -f cookies.txt local-session.json
unset token
```

Do not commit the temporary cookie/session files. Repeat in a new cookie jar as observer: a read should succeed, the mutation should be forbidden even with its own valid token, and a read-only allocation preview should succeed. Run the reconciliation API afterward to verify that denied attempts do not create ledger entries. The owner can inspect `/actuator/metrics/aperture.local.authentication.attempts` after an authentication event; counts represent authentication attempts, not unique sessions, and tags contain only fixed success/failure outcomes.

## Limitations and next design

Default demo mode remains available without credentials for backward-compatible local learning. Do not enable either mode outside loopback or use a reverse proxy to expose it. HTTP Basic credentials are only appropriate here for local testing, not a substitute for TLS or a managed identity provider; browser authentication has no application-controlled logout and BCrypt work is incurred per authenticated request. There is no login rate limiting, password recovery, MFA, durable identity store or per-account ownership. The session cookie holds CSRF verification state, expires after inactivity, and is HttpOnly/SameSite Strict. The browser obtains fresh verification tokens for each unsafe request; it never automatically resubmits a failed order.

Next: introduce an account-owned relational schema, transactional migration and authenticated account resolution; preserve all ledger, quote, risk and reset invariants with separate-account tests before allowing additional simulated portfolios.
