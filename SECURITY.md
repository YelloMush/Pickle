# Security policy

Pickle has **no internet permission**, no accounts and no server, so the ways it can go wrong are limited to your phone. That still matters, and reports are welcome.

## Supported versions

Only the [latest release](https://github.com/YelloMush/Pickle/releases/latest) gets fixes.

## Reporting a vulnerability

Please **don't open a public issue.** Use GitHub's private reporting instead:

1. Go to the repository's [**Security** tab](https://github.com/YelloMush/Pickle/security).
2. Click **Report a vulnerability** and describe the problem, how to reproduce it, and what an attacker could do.

You'll get a reply as soon as possible. This is a one-person side project, so please allow a few days. Once a fix is released, you'll be credited in the release notes unless you'd rather not be.

## In scope

- Anything that lets the app reach the network, or leak data to other apps
- Crashes or data loss caused by crafted content (for example, `content/*.json` or imported files)
- Problems with how the APK is built or signed

Out of scope: the Android OS itself, rooted devices, and issues that need physical access to an unlocked phone.
