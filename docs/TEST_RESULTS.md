# Verification summary

The latest source was compiled using OpenJDK 21 targeting Java 17 and tested on Linux.

## Automated Maven verification

Command: `mvn clean verify` (the Maven Wrapper is included for repeatability).

| Metric | Result |
| --- | --- |
| Controller unit tests | 10 passed |
| Spring Boot integration tests | 1 passed |
| Failures / errors / skipped | 0 / 0 / 0 |
| JaCoCo line coverage | 94.19% (227 of 241 lines) |
| JaCoCo branch coverage | 70.00% (35 of 50 branches) |
| Required minimum line coverage | 60% (passed) |
| Spring Boot executable JAR | Built successfully |

The integration test covers registration, login, CSRF, session-based authorization, product CRUD, search, and cache invalidation.

## Manual verification

An earlier build was run with a file-based H2 database and tested over HTTP through the registration, login, product management, and logout flow. The database was created automatically. The Java refactor was subsequently verified with the full automated suite above.

Full browser-driven testing was not completed in the verification environment, and Windows startup was not tested there. The application includes the Windows and Linux/macOS Maven Wrapper scripts.
