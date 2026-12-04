# Color-Day engineering

Read [the development workflow](docs/WORKFLOW.md) and [current handoff](docs/HANDOFF.md) before substantial work. Use GitHub as the project source of truth.

- Base focused feature and fix branches on `develop` and integrate through reviewed pull requests. The owner approves releases to `main`.
- Preserve the Android application ID, established release signing identity, and compatibility with existing family data and child-device sessions. Review Firebase rules and Cloud Functions changes together when they affect pairing.
- Keep local configuration, credentials, signing keys, and generated artifacts out of Git.
- Record the tested revision, checks, and remaining release steps in the handoff after material changes. Distinguish host checks from device tests and Firebase emulator tests.
