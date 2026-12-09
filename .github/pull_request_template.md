<!--
The title becomes the commit message on master, so write it as a Conventional Commit:
  feat: notify about new statuses
  fix(viewer): keep the video position after rotation
Types: feat, fix, perf, refactor, docs, test, build, ci, chore, revert. Add "!" for a breaking change.
-->

## What and why

<!-- What does this change, and why is it needed? Link the issue: "Closes #123". -->

## How to test

<!-- Steps a reviewer can follow, with the device or Android version you used. -->

## Screenshots

<!-- For UI changes: before and after, light and dark. Delete this section if there's no UI change. -->

## Checklist

- [ ] `./gradlew spotlessApply testDebugUnitTest lintDebug` passes locally
- [ ] Tests added or updated for the change, where it makes sense
- [ ] New user-facing text is in `strings.xml`, not hard-coded
