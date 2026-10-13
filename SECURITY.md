# Security Policy

Afterlens streams live camera video, so we take security reports seriously.

## Reporting a vulnerability

**Please do not open a public issue.** Use GitHub's private reporting instead:

1. Go to the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Describe the issue, affected version, steps to reproduce and impact.

## What to expect

| Step | Target |
|---|---|
| Acknowledgement | within 7 days |
| Fix for high/critical severity | within 30 days |
| Coordinated public disclosure | at most 90 days after the report, or earlier once a fix is released |

We credit reporters in the release notes unless you prefer to stay anonymous.

## Supported versions

Only the latest minor release receives security fixes. Before v1.0, only the latest pre-release is supported.

## Scope

In scope: the Afterlens apps, their network servers (RTSP/HTTP), credential handling, and the project's CI/release pipeline.
Out of scope: vulnerabilities in third-party clients (VLC, NVRs) and attacks that require a rooted/jailbroken device or physical access to an unlocked phone.

Our security design and threat model are in [docs/07-security-privacy.md](docs/07-security-privacy.md).
