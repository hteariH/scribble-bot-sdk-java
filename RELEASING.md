# Releasing

Both artifacts are released together, from `gradle.properties`' `version`.

## One-time setup

**Maven Central** is the target that lets anyone consume the SDK with a bare dependency
declaration. GitHub Packages is published too, but reading from it requires a token, so it is a
convenience for this org, not a public distribution channel.

1. Register the `io.github.htearih` namespace on the
   [Central Portal](https://central.sonatype.com/). Verification is a one-off: the Portal names a
   repository like `hteariH/abc123xyz`, you create it public and empty, and it checks that it
   exists. The namespace then covers every group under it, `io.github.htearih.scribble` included.
2. Generate a user token in the Portal, and a GPG key for signing:

   ```bash
   gpg --quick-generate-key "Your Name <you@example.com>"
   gpg --armor --export-secret-keys <KEY_ID>      # the value for SIGNING_KEY
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   ```

3. Add four repository secrets: `CENTRAL_USERNAME`, `CENTRAL_PASSWORD` (the user token),
   `SIGNING_KEY` (the armoured private key, newlines included), `SIGNING_KEY_PASSWORD`.

## Cutting a release

1. Set the release version in `gradle.properties`, commit, tag it `v<version>` (e.g. `v0.5.0`).
   `publish.yml` refuses to run on a `-SNAPSHOT` version or a tag that does not match it.
2. Publish a GitHub release for the tag — `.github/workflows/publish.yml` builds, signs, pushes to
   GitHub Packages and Maven Central. **This cannot be undone:** a version on Central can be neither
   changed nor removed.
3. The job waits for Central to validate the bundle and fails if it is rejected. The files show up on
   `repo1.maven.org` some minutes after it succeeds.
4. Bump `gradle.properties` to the next version.

## Snapshots

Branches named `upstream/**` — the ones the sync routine opens, see
[docs/upstream-sync.md](docs/upstream-sync.md) — carry an `X.Y.Z-SNAPSHOT` version and publish to
Central's snapshot repository on every push, so a port can be tried in a consumer before it is
merged. Nothing is signed and nothing is staged: snapshots are overwritten in place and Central
deletes them after 90 days.

One-time: enable SNAPSHOT publishing for the `io.github.htearih` namespace in the Central Portal.
The workflow reuses `CENTRAL_USERNAME` / `CENTRAL_PASSWORD`. Consumers add the repository:

```kotlin
repositories {
    maven("https://central.sonatype.com/repository/maven-snapshots/")
}
```

## Locally

```bash
./gradlew publishToMavenLocal    # ~/.m2, for trying it in a consumer before releasing
./gradlew centralBundle -PsigningInMemoryKey="$(cat key.asc)" -PsigningInMemoryKeyPassword=…
```

Signing is skipped entirely when no key is supplied, so the local publish needs no GPG setup.
