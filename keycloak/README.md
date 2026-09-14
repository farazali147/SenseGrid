# Keycloak development setup

Start the local realm with Docker Compose. Keycloak imports `realm/sensegrid-realm.json` on first startup at `http://localhost:8180`.

Development-only users:

- `dev-user` / `dev-user-password` with `USER`
- `dev-admin` / `dev-admin-password` with `USER`, `ADMIN`

These credentials are intentionally non-production examples. Replace them before any shared or deployed environment.

The Gateway validates tokens from `http://localhost:8180/realms/sensegrid`.
