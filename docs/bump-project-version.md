# Bump Project Version

This document describes how to bump the project to a new development version (the next `MAJOR.MINOR-SNAPSHOT`) and fork off the previous version line as a maintenance branch.

## Overview

When a new minor is opened on `main` (e.g. moving from `25.2-SNAPSHOT` to `25.3-SNAPSHOT`), the previous version becomes a maintenance branch. CI workflows, the Dependabot configuration and the README need to be updated so that active lines keep building, get dependency updates and are reflected in the documentation.

The `etc/UpdateProjectVersion.java` [JBang](https://www.jbang.dev) script automates this process.

## Prerequisites

- JDK 21 or later
- Maven 3.8 or later
- [JBang](https://www.jbang.dev/download) installed
- The `pom.xml` `<revision>` property must end with `-SNAPSHOT`; `<hilla.version>` may be a snapshot or a pinned pre-release

## Usage

```bash
jbang etc/UpdateProjectVersion.java <project-folder> <new-version>
```

For example, to bump the current project from `25.2-SNAPSHOT` to `25.3-SNAPSHOT`:

```bash
jbang etc/UpdateProjectVersion.java . 25.3
```

The new version must be in `MAJOR.MINOR` format (no `-SNAPSHOT`, no patch).

### Options

| Option                    | Description                                                                          |
|---------------------------|--------------------------------------------------------------------------------------|
| `-y`, `--yes`             | Skip the interactive confirmation prompt                                             |
| `-n`, `--dry-run`         | Print the actions that would be taken without writing any file                       |
| `--skip-readme`           | Do not update `README.md`                                                            |
| `-m`, `--maven-home PATH` | Use the given Maven installation instead of the one on `PATH`                        |

## What it changes

Given a current version `C` (read from the `<revision>` property in `pom.xml`) and a target version `N` (the script argument), the following files are updated:

### `pom.xml`

The Maven properties are bumped via `mvn versions:set-property`:

- `<revision>` → `<N>-SNAPSHOT`
- `<hilla.version>` → `<N>-SNAPSHOT`; pin it to the first `<N>.0-alphaN` once released, see [Build and Test](build-and-test.md#vaadin-versions-on-main)

### `.github/workflows/`

The previous version `C` is added as a target/branch entry alongside `main`, so the maintenance branch keeps running CI:

- `release.yaml` — `on.workflow_dispatch.inputs.target-branch.options`
- `update-npm-deps.yaml` — same options list for manual recovery runs; its weekly schedule remains limited to `main`
- `prepare-vaadin-npm-deps.yaml` — `on.pull_request.branches`
- `validation.yaml` — `on.push.branches`
- `validation-nightly.yaml` — `jobs.snapshot-main.strategy.matrix.branch`

Vaadin/Hilla Dependabot updates on maintenance branches trigger `prepare-vaadin-npm-deps.yaml`. It regenerates the
frontend package manifests and passes them to the privileged `apply-vaadin-npm-deps.yaml` workflow, which commits the
generated files into the same Dependabot pull request. The preparation workflow runs pull request code with read-only
permissions; write credentials remain isolated in the applying workflow. The applying workflow writes the merge-gate
check directly to the pull request head revision, independent of the target branch's workflow files. After pushing
generated dependencies, it adds `+ npm dependencies` to the pull request title, appends a short note to the pull request
description and posts a comment linking the bot commit.

Configure `NPM dependency sync gate` as a required status check for every active maintenance branch. Until the check
reports success, the original Dependabot revision has no successful gate. The check passes only after the bot commit has
been validated on the new revision. Without the required-check rule, GitHub does not enforce this merge gate.

### `.github/dependabot.yml`

A new `updates` entry is inserted, targeting branch `C` with `daily` schedule and ignoring `semver-major` and `semver-minor` updates of `com.vaadin.hilla:*` and `com.vaadin:*`.

### `README.md`

Unless `--skip-readme` is passed:

- The SNAPSHOT row at the top of the Compatibility Matrix is updated (`<C>-SNAPSHOT` → `<N>-SNAPSHOT` and the Vaadin column from `<C>` to `<N>`).
- The Quick Start XML examples are updated to reference `<C>.x` (the previous minor, which has now become the latest maintenance branch).
- A new release row for version `<C>` is inserted below the SNAPSHOT row, cloning the Quarkus column from the previous top release row. The script prints a warning to verify this value manually.

The Maven Central badges at the top of the README are **not** touched.

### ⚠️ Always verify the cloned Quarkus baseline

The script clones the previous row's Quarkus column as a starting point, not a verified value, and prints a warning when it does. Vaadin's [Vaadin Quarkus extension](https://github.com/vaadin/flow/tree/main/vaadin-quarkus) has silently raised its minimum Quarkus version between **patch** releases before — e.g. Vaadin `25.0.9` moved the baseline from Quarkus `3.27` to `3.32` after Flow adopted Jackson `3.1.x`, with no corresponding Quarkus-Hilla minor bump to hang the change on. Before trusting the cloned value, check the Quarkus version the new release requires, not just what the previous minor used: since Vaadin 25.4 it is the `quarkus.version` property in the [Flow root POM](https://github.com/vaadin/flow/blob/main/pom.xml) at the tag of the Flow version that the platform manages; for older lines, check the branch in [vaadin/quarkus](https://github.com/vaadin/quarkus).

## Idempotency

Each file mutation skips itself if the version is already present. However, the script refuses to run once `<revision>` already equals `<N>-SNAPSHOT` — which is exactly the state left behind by a failure *after* the Maven property update. To recover from such a partial run, either apply the remaining YAML/README mutations manually or temporarily revert the `pom.xml` properties and re-run.

## Manual follow-up

After running the script:

1. Review the diff (`git diff`) to confirm the changes look right.
2. Create the actual `<C>` maintenance branch on the remote (`git checkout -b <C>` from the commit before the bump, then push).
3. Apply the same `prepare-vaadin-npm-deps.yaml` and `validation.yaml` branch lists on `<C>`. `pull_request` and `push` workflows run the file from the target branch, so `<C>` must be listed in its own copy.
4. Keep automation focused on `main` plus the last three active 25.x lines. Remove older lines such as 24.x from workflow matrices and Dependabot when they are no longer maintained.
5. Historical compatibility rows may remain in the README, but move bulky old setup/workaround notes to a legacy document.
6. Update the wiki and any external references that pin a specific version.
