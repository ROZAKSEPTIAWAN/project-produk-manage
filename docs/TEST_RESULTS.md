# Verification summary

The source was compiled with OpenJDK 21 targeting Java 17 bytecode and verified on Linux.

## Automated Maven verification

Command: `mvn clean verify` (the project includes Maven Wrapper for repeatability).

| Metric | Result |
| --- | --- |
| Controller unit tests | 10 passed |
| Full Spring Boot integration tests | 1 passed |
| Failures / errors / skipped | 0 / 0 / 0 |
| JaCoCo line coverage | 92.78% (180 of 194 lines) |
| JaCoCo branch coverage | 70.45% (31 of 44 branches) |
| Required minimum line coverage | 60% (passed) |
| Spring Boot executable JAR | Built successfully |

## Live HTTP smoke test

The packaged JAR was started from a clean temporary directory using its default file-based H2 configuration. It created its database automatically. A real HTTP client performed:

- Unauthenticated redirect to login and successful rendering of login/register templates.
- Registration, login, session cookie handling, CSRF token retrieval and refresh.
- Loading the product dashboard and JavaScript resource.
- Creating, searching, editing, reading and deleting a product.
- Signing out, then being redirected to login again.

All these HTTP operations passed. Both JavaScript files passed syntax checks. Full browser-driven UI testing could not be completed in the verification environment because its Chromium executable was unavailable; reviewers should also interact with the UI locally. Windows startup has not been executed in this Linux environment; the official Windows Maven Wrapper script is provided.
