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

### Quick revision
- Filter chain → AuthenticationManager → provider → SecurityContext
- `SecurityFilterChain` bean (Security 6) · `@EnableMethodSecurity` + `@PreAuthorize`
- JWT = signed, not encrypted · validate sig/exp/iss/aud · RS256 + JWKS
- Auth Code + PKCE for users · Client Credentials for services · BFF for SPAs
