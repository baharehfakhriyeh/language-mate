# PostgreSQL integration testing

PostgreSQL integration tests use a dedicated local database. Do not point the `postgres-integration` Maven profile at the application database: the Flyway migration test intentionally cleans and recreates its test schema.

## One-time database setup

Create the disposable test database as a PostgreSQL administrator or a role with `CREATEDB`:

```sql
CREATE DATABASE language_mate_test OWNER fkhr;
```

Connect to `language_mate_test` as a PostgreSQL administrator and enable pgvector in `public`:

```sql
CREATE EXTENSION vector WITH SCHEMA public;
```

The application role must own `language_mate_test` or have permission to create the `languagemate_test` schema. The test profile uses that schema by default and includes `public` in the connection search path so it can resolve the pgvector type and operators.

## Run the tests

Copy `application-local.example.yml` to `application-local.yml` in the project root and replace its placeholder connection values. The root-level local file is ignored by Git. For the integration suite, point it at `language_mate_test`.

```powershell
.\mvnw.cmd '-Dmaven.repo.local=target/m2repo' -Ppostgres-integration verify
```

The regular `mvn verify` run executes unit tests and leaves PostgreSQL integration tests disabled. The `postgres-integration` profile explicitly enables them.

The migration test refuses to clean unless the JDBC URL names exactly `language_mate_test`. It resets only the configured application schema, not `public`, so the administrator-installed vector extension remains intact. It then applies Flyway migrations, verifies the stable reference rows and vector dimensions, and starts the application with Hibernate schema validation enabled.
