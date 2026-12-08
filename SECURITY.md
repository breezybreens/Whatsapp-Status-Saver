# Security policy

## Reporting a vulnerability

Please **don't open a public issue** for security problems.

Report them privately through GitHub instead: go to the repository's **Security** tab and choose **Report a vulnerability**. Only the maintainer can see the report.

Please include:
- what the problem is and what someone could do with it
- steps to reproduce it, or a proof of concept
- the app version and Android version you tested on

You'll get a reply within 7 days. Fixes for confirmed problems go out in the next release, and you'll be credited in the release notes unless you'd rather not be.

## Supported versions

Only the latest release on Google Play and the `master` branch receive security fixes.

## Scope

In scope: the Android app in this repository, including how it reads status folders, saves and shares files, and handles notifications.

Out of scope: WhatsApp itself, and the Firebase and Mixpanel services the app reports to.
