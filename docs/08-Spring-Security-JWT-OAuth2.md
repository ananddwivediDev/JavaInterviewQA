# 08 · Spring Security 6, JWT & OAuth2

> 🟢 Basic · 🔵 Intermediate · 🟣 Senior · 🔴 Lead/Architect

---

## 🟢 Basic

### Q1. Authentication vs authorisation
- **Authentication (AuthN):** *who are you?* (password, token, certificate)
- **Authorisation (AuthZ):** *what are you allowed to do?* (roles, scopes, policies)
- HTTP 401 = not authenticated; 403 = authenticated but not allowed.

### Q2. How does Spring Security work at a high level?
It's a chain of **servlet filters** in front of the `DispatcherServlet`.
```mermaid
flowchart LR
    R[Request] --> DFP[DelegatingFilterProxy] --> FCP[FilterChainProxy]
    FCP --> SFC["SecurityFilterChain<br/>(matched by URL)"]
    SFC --> F1[CorsFilter] --> F2[CsrfFilter] --> F3["Authentication filter<br/>(UsernamePassword / BearerToken)"]
    F3 --> F4[ExceptionTranslationFilter] --> F5[AuthorizationFilter] --> DS[DispatcherServlet → Controller]
```
The authentication filter → `AuthenticationManager` → `AuthenticationProvider` → `UserDetailsService` + `PasswordEncoder` → on success, the `Authentication` is stored in the `SecurityContextHolder` (thread-local).

### Q3. Password storage
Never store plain text or a fast hash (MD5/SHA-256). Use **BCrypt**, **Argon2** or **SCrypt** via `PasswordEncoderFactories.createDelegatingPasswordEncoder()`, which stores `{bcrypt}$2a$10$…` so you can migrate algorithms later.

### Q4. Spring Security 6 configuration (no `WebSecurityConfigurerAdapter`)
```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity                       // enables @PreAuthorize
public class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())                       // OK for stateless token APIs only
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/api/v1/auth/**").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))   // validates Bearer JWTs
            .build();
    }

    @Bean PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
```

---

## 🔵 Intermediate

### Q5. Session-based vs token-based auth
| | Session (cookie) | Token (JWT) |
|---|---|---|
| State | Server keeps the session | Stateless; claims in the token |
| Scaling | Sticky sessions or a shared store (Redis) | Any instance can validate |
| Revocation | Easy (delete session) | Hard: short expiry + refresh tokens / deny-list |
| CSRF | Must protect | Not needed if sent in the `Authorization` header |
| Best for | Server-rendered web apps, BFF | APIs, microservices, mobile |

### Q6. JWT structure
`header.payload.signature`, each Base64URL-encoded.
```json
// header
{ "alg": "RS256", "kid": "key-2026-01", "typ": "JWT" }
// payload (claims)
{ "sub": "user-42", "iss": "https://auth.acme.com", "aud": "orders-api",
  "exp": 1797100000, "iat": 1797099100, "scope": "orders:read orders:write", "roles": ["USER"] }
```
- It's **signed, not encrypted** (JWS): anyone can read it, so no secrets inside.
- **Validate:** signature (using the issuer's JWKS), `exp`, `nbf`, `iss`, `aud`, and the algorithm (reject `none`).
- Prefer **RS256/ES256** (asymmetric): only the auth server holds the private key.

### Q7. JWT login flow (custom auth service)
```mermaid
sequenceDiagram
    participant U as Client
    participant A as Auth endpoint
    participant API as Resource API
    U->>A: POST /auth/login {username, password}
    A->>A: AuthenticationManager.authenticate()<br/>BCrypt match
    A-->>U: access token (15 min) + refresh token (7 days, httpOnly cookie)
    U->>API: GET /orders  Authorization: Bearer <access>
    API->>API: verify signature + exp + aud → SecurityContext
    API-->>U: 200 data
    U->>A: POST /auth/refresh (refresh token)
    A-->>U: new access token (rotate refresh token)
```

### Q8. Issuing a JWT with Spring's `JwtEncoder`
```java
@Service
@RequiredArgsConstructor
class TokenService {
    private final JwtEncoder encoder;

    String issue(Authentication auth) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
            .issuer("https://auth.acme.com")
            .subject(auth.getName())
            .issuedAt(now)
            .expiresAt(now.plus(15, ChronoUnit.MINUTES))
            .claim("scope", auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority).collect(Collectors.joining(" ")))
            .build();
        return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
```
Resource server config: `spring.security.oauth2.resourceserver.jwt.issuer-uri=https://auth.acme.com` (it auto-discovers the JWKS).

### Q9. Method-level security
```java
@PreAuthorize("hasRole('ADMIN') or #userId == authentication.name")
public UserDto getUser(String userId) { ... }

@PreAuthorize("hasAuthority('SCOPE_orders:write')")
public void cancel(long orderId) { ... }

@PostAuthorize("returnObject.ownerId == authentication.name")
public Document load(long id) { ... }
```
`hasRole('ADMIN')` checks the authority `ROLE_ADMIN`. `hasAuthority` checks the exact string.

### Q10. CORS vs CSRF
- **CORS:** the browser rule that lets *your* front-end origin call the API. Configure allowed origins, methods and headers (never `*` together with credentials).
- **CSRF:** an attacker site makes the user's browser send a request with their cookies. Protect cookie-session apps with a CSRF token (`CookieCsrfTokenRepository` for SPAs). Token-in-header APIs are not vulnerable.

---

## 🟣 Senior

### Q11. OAuth 2.0 / OpenID Connect roles and flows
- **Roles:** Resource Owner (user) · Client (app) · Authorization Server (Keycloak, Okta, Auth0, Entra ID) · Resource Server (your API).
- **OIDC** adds identity on top: the **ID token** plus the `/userinfo` endpoint.

| Flow | Use |
|---|---|
| **Authorization Code + PKCE** | Web, SPA and mobile apps (the only user flow to use) |
| **Client Credentials** | Service-to-service, no user |
| Device Code | TVs, CLIs |
| ~~Implicit~~, ~~Password~~ | Deprecated in OAuth 2.1 |

```mermaid
sequenceDiagram
    participant B as Browser/SPA
    participant C as Client (BFF)
    participant AS as Authorization Server
    participant RS as Resource API
    B->>C: click Login
    C->>B: redirect to AS /authorize?code_challenge=…
    B->>AS: login + consent
    AS-->>B: redirect back with ?code=xyz
    B->>C: code
    C->>AS: POST /token (code + code_verifier)
    AS-->>C: access token + ID token + refresh token
    C->>RS: Bearer access token
    RS-->>C: data
```

### Q12. Where should a SPA keep tokens?
**Best: the BFF pattern.** A backend-for-frontend holds the tokens server-side and gives the browser an httpOnly, Secure, SameSite cookie. Tokens in `localStorage` are exposed to XSS. If you must keep tokens in the browser, keep the access token in memory with a short lifetime.

### Q13. Service-to-service security in microservices
- Client Credentials tokens with narrow scopes, cached until shortly before expiry.
- **Token relay / exchange** (RFC 8693) to pass the user's identity downstream.
- **mTLS** inside the mesh (Istio/Linkerd) for transport identity.
- Gateway validates first, *and* each service still validates (zero trust).

### Q14. Custom authorities from a JWT (Keycloak roles)
```java
@Bean
JwtAuthenticationConverter jwtAuthConverter() {
    var conv = new JwtAuthenticationConverter();
    conv.setJwtGrantedAuthoritiesConverter(jwt -> {
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        @SuppressWarnings("unchecked")
        var roles = (Collection<String>) realm.getOrDefault("roles", List.of());
        return roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).collect(Collectors.toList());
    });
    return conv;
}
```

### Q15. OWASP Top 10 — how Spring helps
| Risk | Mitigation |
|---|---|
| Broken access control | Deny by default, `@PreAuthorize`, object-level checks (IDOR) |
| Injection | JPA parameters / `PreparedStatement`, never string-concatenated SQL |
| Cryptographic failures | TLS everywhere, BCrypt/Argon2, KMS-managed keys |
| Security misconfiguration | Lock down Actuator, remove stack traces from errors |
| Vulnerable components | Dependabot/Renovate, OWASP Dependency-Check, SBOM |
| Auth failures | Rate limiting, MFA, account lockout, short-lived tokens |
| SSRF | Allow-list outbound hosts |
| Logging failures | Audit logs for auth events, no secrets/PII in logs |

### Q16. Security headers
Spring adds these by default: `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Cache-Control`, `Strict-Transport-Security` (on HTTPS). Add a **Content-Security-Policy** for web apps.

---

## 🔴 Lead / Architect

### Q17. Designing identity for a 50-service platform
- **Central IdP** (Keycloak/Okta/Entra) using OIDC, with SSO and MFA.
- **API gateway** for coarse checks: token validation, rate limits, WAF.
- **Services** for fine-grained authorisation; complex rules go to a policy engine (OPA, or Spring Authorization Manager with ABAC).
- Short-lived access tokens (5–15 min), rotating refresh tokens, JWKS key rotation (`kid`).
- Audit trail of identity events → SIEM.
- Secrets in Vault or a cloud KMS; no secrets in images or Git.

### Q18. How do you revoke JWTs?
Short expiry + refresh-token revocation (the main tool) · a deny-list of `jti` values in Redis until `exp` for emergencies · token introspection (opaque tokens) where instant revocation is required · rotate signing keys if a key is compromised.

### Q19. Threat modelling a new feature (STRIDE)
**S**poofing · **T**ampering · **R**epudiation · **I**nformation disclosure · **D**enial of service · **E**levation of privilege. Draw the data flow, mark trust boundaries, list threats per element, decide mitigations, and track them as tickets. Do it at design review, not after the pen test.


---

## More frequently asked questions (Q20–Q50)

### 🟢 Q20. What is `UserDetailsService`?
An interface with `loadUserByUsername(String)` that returns `UserDetails` (username, password hash, authorities, account flags). Implement it to load users from your DB.

### 🟢 Q21. Role vs authority
An authority is any permission string (`orders:read`). A role is an authority with the `ROLE_` prefix (`ROLE_ADMIN`). `hasRole("ADMIN")` adds the prefix; `hasAuthority` doesn't.

### 🟢 Q22. What is HTTP Basic authentication? Is it secure?
`Authorization: Basic base64(user:pass)` on every request. Base64 is not encryption, so it's only acceptable over HTTPS and for simple internal tools or tests.

### 🟢 Q23. Where is the authenticated user stored? How do you get it in a controller?
`SecurityContextHolder.getContext().getAuthentication()` (thread-local). In a controller: `@AuthenticationPrincipal Jwt jwt` or `@AuthenticationPrincipal UserDetails user`, or a `Principal` parameter.

### 🟢 Q24. What is `permitAll()` vs `anonymous()` vs `authenticated()`?
`permitAll` lets anyone in. `anonymous` matches only unauthenticated users (e.g. the login page). `authenticated` requires a logged-in user. Rules are evaluated **in order** — put specific matchers first.

### 🟢 Q25. HTTPS — why, and how in Spring Boot?
It encrypts traffic and authenticates the server. Usually TLS terminates at the load balancer or ingress; in-app you can set `server.ssl.*` with a keystore. Add HSTS and redirect HTTP to HTTPS.

### 🔵 Q26. What happens on a 401 vs a 403 inside Spring Security?
`ExceptionTranslationFilter` sends an `AuthenticationException` to the `AuthenticationEntryPoint` (401 / redirect to login) and an `AccessDeniedException` to the `AccessDeniedHandler` (403). Customise both to return `ProblemDetail` JSON.

### 🔵 Q27. How do you implement a custom JWT filter (without the resource-server starter)?
Extend `OncePerRequestFilter`: read the `Authorization` header → validate the token → build a `UsernamePasswordAuthenticationToken` with authorities → set it in the `SecurityContext` → continue the chain. Register it with `http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)`. **Prefer** `oauth2ResourceServer().jwt()`, which is well tested.

### 🔵 Q28. Access token vs refresh token
The access token is short-lived and sent to APIs. The refresh token is long-lived, sent only to the auth server to get new access tokens, stored securely (an httpOnly cookie or server-side), and **rotated** on each use (reuse detection reveals theft).

### 🔵 Q29. Symmetric (HS256) vs asymmetric (RS256) JWT signing
HS256 uses one shared secret — every verifier can also *mint* tokens. RS256/ES256 sign with a private key and verify with the public key (JWKS), so it's safe to distribute to many services.

### 🔵 Q30. What claims should you never put in a JWT?
Passwords, secrets, PII beyond what's needed (it's only Base64-encoded), and large permission lists (header size limits). Keep it small: `sub`, `iss`, `aud`, `exp`, `scope`/`roles`, `tenant`.

### 🔵 Q31. How do you implement "remember me" or a long session safely?
Short access token + rotating refresh token; or a server-side session in Redis (Spring Session) with sliding expiry, plus re-authentication for sensitive actions (step-up auth).

### 🔵 Q32. How do you secure Actuator endpoints?
Expose only `health` and `info` publicly; put the rest behind an admin role or a separate management port (`management.server.port`) reachable only from the internal network. Never expose `/env`, `/heapdump` or `/loggers` publicly.

### 🔵 Q33. How do you configure CORS in Spring Security 6?
```java
http.cors(Customizer.withDefaults());
@Bean CorsConfigurationSource cors() {
    var c = new CorsConfiguration();
    c.setAllowedOrigins(List.of("https://app.acme.com"));
    c.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
    c.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    c.setAllowCredentials(true);
    var src = new UrlBasedCorsConfigurationSource(); src.registerCorsConfiguration("/api/**", c); return src;
}
```

### 🔵 Q34. Multiple `SecurityFilterChain`s — when and how?
Different rules per path: `/api/**` stateless JWT, `/admin/**` form login, `/actuator/**` basic auth. Each chain gets `securityMatcher(...)` and an `@Order`.

### 🔵 Q35. How do you prevent brute-force login attacks?
Rate limiting per IP and per account (gateway or Bucket4j), progressive delays or lockout, CAPTCHA after N failures, MFA, monitoring for credential stuffing, and the same error message for an unknown user and a wrong password.

### 🔵 Q36. How do you prevent SQL injection in Spring apps?
Parameterised queries everywhere (JPA parameters, `JdbcTemplate` with `?`, named parameters). Never concatenate user input into JPQL or native SQL. Validate sort fields against an allow-list (they can't be bound as parameters).

### 🔵 Q37. How do you prevent XSS in APIs?
Output encoding in the front-end framework, `Content-Type: application/json`, a CSP header, validating and sanitising rich-text input (OWASP Java HTML Sanitizer), and httpOnly cookies so scripts can't read the session.

### 🔵 Q38. What is IDOR and how do you prevent it?
Insecure Direct Object Reference: `GET /orders/123` returns another user's order. Always check ownership (`@PostAuthorize`, or `findByIdAndOwnerId`), use non-guessable IDs where useful, and test it explicitly.

### 🟣 Q39. How does Spring Security work with virtual threads or `@Async`?
The `SecurityContext` is thread-local, so new threads don't inherit it. Use `DelegatingSecurityContextExecutor`, or `SecurityContextHolder` strategy `MODE_INHERITABLETHREADLOCAL` (careful with pools); Spring's `TaskDecorator` can propagate the context.

### 🟣 Q40. Opaque tokens vs JWT — trade-offs
Opaque tokens are random strings validated by calling the auth server's introspection endpoint: instant revocation and nothing exposed, at the cost of a network call (cache it briefly). JWTs are validated locally — fast, but revocation is hard. Some platforms use opaque tokens externally and JWTs internally (the phantom token pattern).

### 🟣 Q41. How do you secure communication between microservices?
mTLS (a mesh, or a SPIFFE/SPIRE identity), plus OAuth2 client-credentials tokens with audience and scope checks, plus network policies (deny by default). Never rely only on "it's inside the VPC".

### 🟣 Q42. What is Spring Authorization Server?
A Spring project for building your own OAuth2/OIDC authorization server (authorization code, client credentials, refresh tokens, JWKS, consent). Use it when a hosted IdP (Okta, Auth0, Keycloak) doesn't fit.

### 🟣 Q43. How do you store and rotate secrets (DB passwords, API keys)?
A secret manager (Vault, AWS Secrets Manager, Azure Key Vault) via Spring Cloud Vault/AWS integration or CSI-mounted files; short-lived dynamic DB credentials where possible; automated rotation; never in Git, images or logs; scanned in CI (gitleaks).

### 🟣 Q44. How do you encrypt sensitive data at rest?
DB/disk encryption (the baseline), plus field-level encryption for highly sensitive fields (envelope encryption with KMS: a data key encrypts the field, KMS encrypts the data key), and tokenisation for card data (PCI scope reduction).

### 🟣 Q45. How do you implement multi-tenant authorisation?
The tenant ID comes from the token (never from the request body), is enforced in every query (Hibernate filter/`@TenantId`, or Postgres row-level security), with tenant-scoped caches and keys, and tests that prove cross-tenant access fails.

### 🟣 Q46. What is CSRF protection's "synchronizer token" vs "double-submit cookie"?
Synchronizer: the server stores a token in the session and the form must send it back. Double-submit: the token is in a cookie and must also be echoed in a header (`CookieCsrfTokenRepository` with SPAs). Spring Security 6 also XOR-masks tokens to defeat BREACH attacks.

### 🟣 Q47. How do you audit security events?
Listen for `AuthenticationSuccessEvent`/`AbstractAuthenticationFailureEvent` and authorisation denials. Write an immutable audit log (who, what, when, where, result) to a separate store or SIEM; protect it from tampering; and alert on anomalies.

### 🔴 Q48. A JWT signing key leaked. What do you do?
Declare an incident → generate a new key pair and publish it in JWKS → stop signing with the old key → remove the old key from JWKS (invalidating its tokens) → force refresh/re-login → review logs for misuse → find the root cause (where it leaked) → add the key to secret scanning → post-mortem.

### 🔴 Q49. How do you embed security into the SDLC?
Threat modelling at design time, secure-coding training, SAST (Semgrep/Sonar) and dependency scanning (SCA) in CI, secret scanning, container image scanning, DAST against staging, a pen test before major releases, a bug bounty, security champions in each team, and patch SLAs by severity.

### 🔴 Q50. How do you balance security with developer speed?
Secure defaults in a shared starter (auth, headers, validation), self-service tooling, automated checks instead of manual gates, risk-based reviews (deep review for auth or payment changes, light for the rest), and clear exception processes with expiry dates.

---

### Quick revision
- Filter chain → AuthenticationManager → provider → SecurityContext
- `SecurityFilterChain` bean (Security 6) · `@EnableMethodSecurity` + `@PreAuthorize`
- JWT = signed, not encrypted · validate sig/exp/iss/aud · RS256 + JWKS
- Auth Code + PKCE for users · Client Credentials for services · BFF for SPAs
