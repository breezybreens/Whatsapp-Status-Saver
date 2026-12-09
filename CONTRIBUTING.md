# Contributing

Thanks for helping. Issues and pull requests are welcome. The Spanish, Portuguese, Hindi and Swahili translations are drafts, so reviews from native speakers help a lot.

For security problems, don't open an issue: follow [SECURITY.md](SECURITY.md).

## Setting up

See [Building](README.md#building) in the README. You don't need a Firebase project or any keys to build and run a debug app.

## Workflow

The project uses [GitHub Flow](https://docs.github.com/en/get-started/using-github/github-flow): `master` is always releasable, and every change goes through a pull request.

1. Branch off `master` (or fork the repository) with a name that says what the branch is for:

   | Prefix | For |
   |---|---|
   | `feature/` | new features |
   | `fix/` | bug fixes |
   | `chore/` | build, dependencies, tooling and CI |
   | `docs/` | documentation only |
   | `hotfix/` | urgent fixes to a release, branched from its `v*` tag |

2. Make your change. Keep each pull request to one change.
3. Before you push, run:

   ```bash
   ./gradlew spotlessApply       # formats the code with ktlint
   ./gradlew testDebugUnitTest   # unit tests
   ./gradlew lintDebug           # Android Lint
   ```

4. Open a pull request and fill in the template. CI runs formatting, Lint, the unit tests and a debug build. All of them must pass before the pull request is merged.

## Pull request titles

Pull requests are squash-merged, so the title becomes the commit message on `master`. Releases and the changelog are generated from these messages, so titles follow [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(<optional scope>): <description starting with a lowercase letter>
```

| Type | Use it for | In the changelog? |
|---|---|---|
| `feat` | a new feature | yes, under Features |
| `fix` | a bug fix | yes, under Bug fixes |
| `perf` | a performance improvement | yes |
| `refactor`, `test`, `docs`, `build`, `ci`, `chore`, `style`, `revert` | everything else | no |

Add `!` after the type (`feat!: ...`) for a change that breaks something users rely on.

Examples: `feat: save a status from its notification`, `fix(viewer): keep the video position after rotation`.

Commits inside the branch can be written however you like: only the title ends up on `master`.

## Code style

- Kotlin is formatted with [ktlint](https://pinterest.github.io/ktlint/) through [Spotless](https://github.com/diffplug/spotless), in the Android Studio style with a 120-column limit. The rules are in `build.gradle.kts` and `.editorconfig`, so Android Studio follows them too.
- `./gradlew spotlessApply` fixes most problems. CI fails if `spotlessCheck` finds any.
- The commit that first formatted the whole codebase is listed in `.git-blame-ignore-revs`, so `git blame` skips it. To make it skip it locally too, run:

  ```bash
  git config blame.ignoreRevsFile .git-blame-ignore-revs
  ```

## License

By contributing, you agree that your contributions are licensed under the [Apache License 2.0](LICENSE), like the rest of the project.
