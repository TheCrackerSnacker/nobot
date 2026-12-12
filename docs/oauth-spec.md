# Implementation Specification: Backend-Assisted Onshape OAuth for onshape-to-robot

## 1. Objective

Implement OAuth2 authentication for `onshape-to-robot` using a lightweight remote backend that holds the Onshape OAuth client secret.

The primary goals are:

- Allow users to authenticate using their own Onshape accounts.
- Eliminate the need for users to generate personal API keys.
- Keep the Onshape OAuth client secret exclusively on the backend.
- Keep document retrieval, CAD processing, and other Onshape API operations local.
- Return OAuth access and refresh tokens to the local application after successful authentication.
- Support public distribution of the desktop application.

The backend is an OAuth credential-exchange service, not an API proxy.

## 2. Architecture

Three components are involved:

1. **Local application:** `onshape-to-robot`, responsible for initiating authentication, receiving the OAuth callback, and making Onshape API requests.
2. **Authentication backend:** A small HTTPS service that holds the OAuth client secret, exchanges authorization codes, and securely delivers tokens.
3. **Onshape OAuth server:** Performs user authentication and authorization.

The client secret must never be distributed with the local application.

## 3. Authentication protocol

Implement the following custom proof-of-possession protocol.

This is NOT standard PKCE. The Onshape authorization server is not assumed to support PKCE. The proof-of-possession check is implemented by the authentication backend.

### 3.1 Generate authentication secrets

Before initiating OAuth, the local application generates:

- `verifier`: 32 cryptographically random bytes, encoded using base64url without padding.
- `challenge`: SHA-256 hash of the verifier, encoded using base64url without padding.
- `state`: A separate cryptographically random value used to protect the OAuth redirect against CSRF.

Formally:

```python
verifier = base64url_encode(secure_random(32))
challenge = base64url_encode(sha256(verifier))
state = secure_random_state()
```

Keep the verifier and state in memory for the duration of authentication.

Do not persist them unnecessarily.

### 3.2 Initiate Onshape OAuth

Start a temporary HTTP server on localhost to receive the OAuth callback.

Open the user's default browser to the Onshape authorization endpoint.

Use the documented Onshape authorization-code flow with:

- `client_id`: Public application identifier.
- `response_type`: `code`.
- `redirect_uri`: Registered localhost callback URL.
- `state`: Locally generated random state.

Do not depend on Onshape supporting PKCE.

The local callback server must:

- Validate the returned state against the original state.
- Reject unexpected callbacks.
- Extract the authorization code.
- Stop accepting callbacks after successful authentication or timeout.

### 3.3 Submit authorization code to backend

After receiving a valid authorization code, the local application sends:

```http
POST /v1/oauth/exchange
Content-Type: application/json
```

Request:

```json
{
  "code": "ONSHAPE_AUTHORIZATION_CODE",
  "challenge": "BASE64URL_SHA256_VERIFIER",
  "redirect_uri": "http://localhost:8765/callback"
}
```

The backend must:

1. Validate the request structure.
2. Apply rate limits.
3. Validate that the redirect URI is registered and permitted.
4. Generate a cryptographically random session identifier.
5. Exchange the authorization code with Onshape using the backend-held client ID and client secret.
6. Store the resulting tokens in a pending session associated with the challenge.
7. Return the session identifier.

Example response:

```json
{
  "session_id": "RANDOM_SESSION_IDENTIFIER",
  "expires_in": 300
}
```

The backend must never return tokens at this stage.

### 3.4 Backend exchanges authorization code

The backend sends the documented OAuth token request to Onshape:

```http
POST https://oauth.onshape.com/oauth/token
Content-Type: application/x-www-form-urlencoded
```

Parameters:

```text
grant_type=authorization_code
code=ONSHAPE_AUTHORIZATION_CODE
client_id=BACKEND_CLIENT_ID
client_secret=BACKEND_CLIENT_SECRET
redirect_uri=REGISTERED_REDIRECT_URI
```

Important:

- Do not send `code_verifier` to Onshape unless Onshape independently confirms PKCE support.
- The backend must use the exact redirect URI associated with the authorization request.
- Handle token-exchange errors without exposing sensitive response contents.
- Do not log authorization codes, client secrets, or tokens.

Store the resulting access token and refresh token in the pending session.

### 3.5 Retrieve tokens

The local application submits its original verifier:

```http
POST /v1/oauth/retrieve
Content-Type: application/json
```

Request:

```json
{
  "session_id": "RANDOM_SESSION_IDENTIFIER",
  "verifier": "ORIGINAL_BASE64URL_VERIFIER"
}
```

The backend:

1. Looks up the pending session.
2. Checks that the session has not expired.
3. Computes `SHA256(verifier)`.
4. Compares the resulting challenge against the stored challenge using a constant-time comparison.
5. If the comparison succeeds, atomically marks the session as consumed.
6. Returns the OAuth tokens.
7. Deletes the pending session and its associated secrets.

Example successful response:

```json
{
  "access_token": "ONSHAPE_ACCESS_TOKEN",
  "refresh_token": "ONSHAPE_REFRESH_TOKEN",
  "token_type": "Bearer",
  "expires_in": 3600
}
```

The exact response fields must match Onshape's actual token response.

Invalid verifiers must not reveal whether a session exists or has expired.

A session must only be successfully retrieved once.

## 4. Backend API specification

Implement these endpoints:

| Endpoint | Method | Purpose |
|---|---|---|
| `/v1/oauth/exchange` | POST | Exchange authorization code and create pending session |
| `/v1/oauth/retrieve` | POST | Verify proof of possession and return tokens |
| `/health` | GET | Health check |

No user accounts, persistent user database, or document storage are required.

### Backend session structure

A pending session should contain:

```json
{
  "session_id_hash": "...",
  "challenge": "...",
  "access_token": "...",
  "refresh_token": "...",
  "created_at": "...",
  "expires_at": "...",
  "status": "pending"
}
```

Prefer storing only a hash of the session identifier rather than the raw identifier.

The session storage must support atomic retrieval and expiration.

Use Redis or an equivalent temporary data store if the backend has multiple instances. An in-memory store is acceptable only for a single-instance prototype.

## 5. Local token management

After successful retrieval, the local application must:

- Store the access token.
- Store the refresh token.
- Track token expiration.
- Refresh tokens when necessary.
- Replace the stored refresh token if Onshape issues a new one.
- Handle invalid or revoked refresh tokens by requesting reauthentication.

Store credentials using the operating system's secure credential storage:

- Windows: Windows Credential Manager.
- macOS: Keychain.
- Linux: Secret Service / compatible credential store.

Do not store credentials in plaintext configuration files.

If secure credential storage is unavailable, fail with a clear error rather than silently falling back to plaintext.

## 6. Onshape API integration

Integrate OAuth authentication into the existing Onshape API client.

Use:

```http
Authorization: Bearer ACCESS_TOKEN
```

Preserve the existing API client interface wherever possible.

The authentication implementation should be isolated behind an authentication provider or equivalent abstraction.

Maintain compatibility with existing API-key authentication during development and migration.

Do not route ordinary Onshape API requests through the authentication backend.

## 7. Security requirements

### Mandatory

- HTTPS for every backend connection.
- Cryptographically secure random number generation.
- 256-bit verifier entropy.
- Separate OAuth state and verifier values.
- Exact redirect URI validation.
- Single-use token retrieval sessions.
- Short pending-session expiration (default: five minutes).
- Atomic session consumption.
- Rate limiting on both authentication endpoints.
- Constant-time challenge comparison.
- Secure storage of backend client credentials.
- Secure local token storage.
- No logging of credentials, authorization codes, or tokens.
- No tokens returned before successful verifier validation.

### Threat model

This protocol protects against:

- Interception of the authorization code without possession of the verifier.
- Unauthorized retrieval of tokens from an existing pending session.
- Replay of a previously consumed session.
- Extraction of the Onshape client secret from the distributed desktop application.

It does NOT authenticate the identity or integrity of the local executable.

Any software can independently initiate its own OAuth authorization flow. This is acceptable: Onshape user authorization is the actual authorization boundary.

The backend must not assume that a request originated from an authentic installation of `onshape-to-robot`.

## 8. Error handling

Implement clear error responses for:

- Invalid authorization code.
- Failed Onshape token exchange.
- Invalid session identifier.
- Invalid verifier.
- Expired session.
- Already-consumed session.
- Backend unavailable.
- Onshape unavailable.
- Invalid redirect URI.
- Rate limit exceeded.

Do not expose internal backend exceptions, client secrets, or Onshape credentials in error messages.

## 9. Configuration

Backend configuration must be supplied through environment variables or a secrets manager:

```text
ONSHAPE_CLIENT_ID
ONSHAPE_CLIENT_SECRET
ONSHAPE_REDIRECT_URI
SESSION_TTL_SECONDS=300
```

The local application only needs:

```text
ONSHAPE_CLIENT_ID
AUTH_BACKEND_URL
ONSHAPE_REDIRECT_URI
```

The client ID is public and may be distributed with the application.

## 10. Testing requirements

### Unit tests

- Verifier generation and encoding.
- Challenge generation.
- Challenge comparison.
- State validation.
- Session expiration.
- Single-use session enforcement.
- Token storage and retrieval.

### Integration tests

Mock the Onshape OAuth server and verify:

1. Successful authorization-code exchange.
2. Successful token retrieval with the correct verifier.
3. Rejection of an incorrect verifier.
4. Rejection of an expired session.
5. Rejection of a replayed session.
6. Failure handling when Onshape rejects an authorization code.
7. Failure handling when Onshape is unavailable.
8. Correct refresh-token behavior.

### Security tests

- Ensure the client secret never appears in local application binaries or configuration.
- Ensure tokens are never returned before proof-of-possession validation.
- Ensure session identifiers cannot be reused.
- Ensure authorization codes and tokens are not logged.
- Verify that simultaneous retrieval attempts cannot both succeed.

## 11. Implementation constraints

- Keep the backend minimal and independently deployable.
- Keep all CAD processing and document access local.
- Avoid introducing a general-purpose user-account system.
- Avoid making the backend a proxy for Onshape API calls.
- Preserve existing API-key functionality during migration.
- Keep OAuth implementation modular so standard PKCE can replace the custom proof-of-possession protocol if Onshape adds support.

## 12. Critical prerequisite

Before production implementation, verify the Onshape OAuth requirements:

- Confirm that Connected Desktop Apps support the authorization-code flow with a backend-held client secret.
- Confirm the token exchange accepts a code issued for the registered localhost redirect URI when performed by the backend.
- Confirm the exact redirect URI matching requirements.
- Confirm refresh-token rotation and client authentication requirements.

The proposed custom challenge/verifier mechanism is implemented entirely by the backend. It does not require Onshape PKCE support.

Do not claim that this protocol is standard PKCE or that it authenticates the desktop executable.

If Onshape's OAuth implementation imposes restrictions that prevent backend-assisted code exchange, stop and report the incompatibility rather than silently changing the protocol.
