<p align="center">
  <img src="etc/quarkus-hilla-banner.png" alt="Quarkus-Hilla"/>
</p>

<h2 align="center">
A <a href="https://quarkus.io">Quarkus</a> extension to run <a href="https://vaadin.com/hilla">Hilla</a> applications on Quarkus
</h2>

<p align="center">
  <strong>Build modern full-stack Java applications with reactive TypeScript frontends powered by Quarkus</strong>
</p>

<p align="center">
  <a href="https://central.sonatype.com/artifact/com.github.mcollovati/quarkus-hilla"><img alt="Maven Central 25.x" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=25." /></a>
  <a href="https://www.apache.org/licenses/LICENSE-2.0"><img alt="Apache License 2.0" src="https://img.shields.io/github/license/mcollovati/quarkus-hilla?style=for-the-badge&logo=apache" /></a>
</p>

<p align="center">
  <a href="#-quick-start">🚀 Quick Start</a> &nbsp; • &nbsp;
  <a href="#-feature-overview">💎 Features</a> &nbsp; • &nbsp;
  <a href="#-compatibility-matrix">📦 Compatibility</a> &nbsp; • &nbsp;
  <a href="#%EF%B8%8F-configuration">⚙️ Configuration</a> &nbsp; • &nbsp;
  <a href="#-documentation">📚 Documentation</a>
</p>

---

## 📖 About

Hilla is an open source framework, provided by [Vaadin Ltd.](https://vaadin.com), that integrates a Spring Boot Java backend with a reactive TypeScript frontend.

**Quarkus-Hilla** replaces the Spring Boot backend with **Quarkus Context & Dependency Injection (CDI)** and **RESTEasy Reactive** for a simpler integration with Quarkus, while preserving the main features of the Hilla Framework, such as [Endpoints](https://vaadin.com/docs/latest/hilla/guides/endpoints), [Reactive Endpoints](https://vaadin.com/docs/latest/hilla/guides/reactive-endpoints), and [Security](https://vaadin.com/docs/latest/hilla/guides/security).

It is also currently the **only Quarkus integration with Vaadin Copilot support** — the official Flow-only [Vaadin Quarkus extension](https://github.com/vaadin/flow/tree/main/vaadin-quarkus) doesn't offer it yet.

> [!NOTE]
> This is an **unofficial community extension**, and it is **neither** directly related to **nor** supported by Vaadin Ltd.

---

## 💎 Feature Overview

- ✨ **[Vaadin Copilot Integration](docs/features.md#vaadin-copilot-integration)** _(since 25.1.2 — Quarkus-Hilla exclusive)_
- 🖥️ [Quarkus Dev UI Integration](docs/features.md#quarkus-dev-ui-integration)
- 🏗️ [Auto CRUD, Auto Grid and Auto Form](docs/features.md#auto-crud-auto-grid-and-auto-form) _(React UI, Lit / React services)_
- 🔄 [Endpoints Live Reload](docs/features.md#endpoints-live-reload)
- ⚡ [Mutiny Multi Support](docs/features.md#mutiny-multi-support)
- 🚀 [Native Image Support](docs/features.md#native-image-support)
- 🎯 [Custom Endpoint Prefix](docs/features.md#custom-endpoint-prefix)
- 🔌 [Vaadin Quarkus Alignment](docs/features.md#vaadin-quarkus-alignment)
- 📦 [Production builds via the official Vaadin Quarkus extension](https://vaadin.com/docs/latest/flow/integrations/quarkus#production-mode)

> [!WARNING]
> Known limitations:
> - Vaadin Copilot support does not include JPA/Data helpers, Spring Security user switching, or full JVM hotswap integration
> - Hilla's Spring Security based [Stateless Authentication](https://vaadin.com/docs/latest/hilla/guides/security/spring-stateless) is not supported. Quarkus [OIDC and JWT authentication](docs/configuration.md#authentication-mechanisms) are supported

---

## 🚀 Quick Start

> [!IMPORTANT]
> **On v24 or older?** This README targets v25. Go to the [v24 Docs](docs/v24-docs.md) for legacy setup, or the [v24 → v25 Migration Guide](docs/migration-v24-to-v25.md) if you're upgrading.

> [!TIP]
> - 📘 [Quick Start Guide](../../wiki/QuickStart) — Detailed setup instructions
> - 🎬 [Starter Project](https://github.com/mcollovati/quarkus-hilla-starter) — Download and start coding immediately
> - ⚙️ [Configuration Reference](docs/configuration.md) — All configuration options

### Setup

Choose your frontend framework:

**React** (recommended):
```xml
<dependency>
    <groupId>com.github.mcollovati</groupId>
    <artifactId>quarkus-hilla-react</artifactId>
    <version>25.2.x</version>
</dependency>
```

**Lit**:
```xml
<dependency>
    <groupId>com.github.mcollovati</groupId>
    <artifactId>quarkus-hilla</artifactId>
    <version>25.2.x</version>
</dependency>
```

> [!NOTE]
> Hilla prioritizes React, so new features are typically available first or exclusively for React.

### Create Your First Endpoint

```java
@BrowserCallable
@AnonymousAllowed
public class GreetingService {

    public String greet(String name) {
        return "Hello, " + name + "!";
    }
}
```

That's it! The TypeScript client is automatically generated and type-safe.

---

## 📦 Compatibility Matrix

Each row applies from its Quarkus-Hilla version up to the next row above it.

|                                                                                          Quarkus-Hilla                                                                                          |                                                             Quarkus                                                              |                                                          Vaadin / Hilla                                                          |
|:-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:---------------------------------------------------------------------------------------------------------------------------------:|:---------------------------------------------------------------------------------------------------------------------------------:|
| <picture><img alt="Development 25.4-SNAPSHOT" src="https://img.shields.io/badge/25.4--SNAPSHOT-orange?style=for-the-badge&logo=github"></picture> | <picture><img alt="Quarkus 3.40.2" src="https://img.shields.io/badge/QUARKUS-v3.40.2-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 25.4" src="https://img.shields.io/badge/VAADIN-v25.4-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 25.3.0" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=25.3.0"></picture> | <picture><img alt="Quarkus 3.33" src="https://img.shields.io/badge/QUARKUS-v3.33-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 25.3.3" src="https://img.shields.io/badge/VAADIN-v25.3.3-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 25.2.0" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=25.2.0"></picture> | <picture><img alt="Quarkus 3.33" src="https://img.shields.io/badge/QUARKUS-v3.33-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 25.2" src="https://img.shields.io/badge/VAADIN-v25.2-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 25.1.0" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=25.1.0"></picture> | <picture><img alt="Quarkus 3.32" src="https://img.shields.io/badge/QUARKUS-v3.32-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 25.1" src="https://img.shields.io/badge/VAADIN-v25.1-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 25.0.2" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=25.0.2"></picture> | <picture><img alt="Quarkus 3.32" src="https://img.shields.io/badge/QUARKUS-v3.32-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 25.0.9" src="https://img.shields.io/badge/VAADIN-v25.0.9-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 25.0.0" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=25.0.0"></picture> | <picture><img alt="Quarkus 3.27" src="https://img.shields.io/badge/QUARKUS-v3.27-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 25.0" src="https://img.shields.io/badge/VAADIN-v25.0-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 24.9" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=24.9"></picture>     | <picture><img alt="Quarkus 3.20" src="https://img.shields.io/badge/QUARKUS-v3.20-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 24.9" src="https://img.shields.io/badge/VAADIN-v24.9-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 2.5" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=2.5"></picture>        | <picture><img alt="Quarkus 3.1" src="https://img.shields.io/badge/QUARKUS-v3.1-blue?style=for-the-badge&logo=Quarkus"></picture>   | <picture><img alt="Vaadin 24.2" src="https://img.shields.io/badge/VAADIN-v24.2-blue?style=for-the-badge&logo=Vaadin"></picture> |
| <picture><img alt="Maven Central 1.x" src="https://img.shields.io/maven-central/v/com.github.mcollovati/quarkus-hilla?style=for-the-badge&logo=apache-maven&versionPrefix=1"></picture>          | <picture><img alt="Quarkus 2.16" src="https://img.shields.io/badge/QUARKUS-v2.16-blue?style=for-the-badge&logo=Quarkus"></picture> | <picture><img alt="Vaadin 23.3" src="https://img.shields.io/badge/VAADIN-v23.3-blue?style=for-the-badge&logo=Vaadin"></picture> |

> [!NOTE]
> Quarkus-Hilla's major/minor version matches Vaadin/Hilla. The Quarkus and Vaadin columns show minimum versions, which can shift within a line — e.g. Vaadin `25.0.9` raised the [Vaadin Quarkus extension](https://github.com/vaadin/flow/tree/main/vaadin-quarkus) baseline from Quarkus `3.27` to `3.32`, so Quarkus-Hilla `25.0.2` needs the newer Quarkus. Vaadin `25.4` raised it from `3.33` to `3.40.2`. The Quarkus column is what the bundled Vaadin Quarkus extension requires, not the version Quarkus-Hilla is built with.
>
> From Vaadin `25.4` on, the Vaadin Quarkus extension is developed in the [Flow repository](https://github.com/vaadin/flow/tree/main/vaadin-quarkus) and `com.vaadin:vaadin-quarkus` has the same version as Flow (`25.4.x` instead of `3.x`). The `quarkus.version` in the Flow root POM is the version it is built with; the minimum is stated in the Vaadin release notes. Up to Vaadin `25.3` it is developed in [vaadin/quarkus](https://github.com/vaadin/quarkus).
>
> Quarkus 4: supported _(since 25.4)_ alongside Quarkus 3. The published artifacts are built against Quarkus 3 and run unchanged on Quarkus 4; CI tests both lines, including the Quarkus 3 build running on Quarkus 4. The Vaadin Quarkus extension `25.4` itself targets Quarkus 3; its Quarkus 4 support is tracked in [vaadin/flow#28001](https://github.com/vaadin/flow/issues/28001). Known limitation: native images built with Quarkus 4 do not find the available translation locales (`vaadin-i18n`), see [vaadin/flow#28036](https://github.com/vaadin/flow/pull/28036).
>
> On v24 or older? See [v24 Docs](docs/v24-docs.md) for setup notes and workarounds.

### Known incompatible Quarkus versions

| Quarkus version | Status | Details |
| --- | --- | --- |
| `3.37.0`, `3.37.1` | Avoid | These versions can drop `ObjectNode` request body fields in Quarkus REST Jackson when reflection-free serializers are enabled. Upgrade to Quarkus `3.37.2` or newer. If upgrading is not possible, set `quarkus.rest.jackson.optimization.enable-reflection-free-serializers=false`. See [quarkusio/quarkus#55254](https://github.com/quarkusio/quarkus/issues/55254). Quarkus-Hilla 25.4 and newer read the request body without Quarkus REST Jackson and are not affected. |

### Known incompatible Vaadin versions

| Vaadin version | Status | Details |
| --- | --- | --- |
| `25.3.0` – `25.3.2` | Avoid with Quarkus-Hilla `25.3` | They manage Hilla `25.3.0` – `25.3.2`: in development mode, the TypeScript checker can report `TS2307` for `Frontend/generated/file-routes`. Use Vaadin `25.3.3` or newer. See [vaadin/hilla#6040](https://github.com/vaadin/hilla/issues/6040). |
| `25.3.0` – `25.3.5` | Workaround needed for Kotlin projects | Copilot bundles an unrelocated Kotlin compiler, so Kotlin hot reload in development mode fails with `Error restarting Quarkus`. Use Vaadin `25.3.6` or newer, or exclude `com.vaadin:copilot` on the `quarkus-hilla` (or `quarkus-hilla-react`) dependency, see [Copilot: Kotlin Projects](docs/copilot-integration.md#kotlin-projects) and [vaadin/copilot#160](https://github.com/vaadin/copilot/issues/160). |

---

## ⚙️ Configuration

All settings go in `application.properties`. See the [Configuration Reference](docs/configuration.md):

- 🔄 [Live Reload](docs/configuration.md#live-reload)
- 🎯 [Endpoints](docs/configuration.md#endpoints)
- 🔒 [Security](docs/configuration.md#security)
- ✨ [Copilot](docs/configuration.md#copilot)
- 🏗️ [Vaadin Build](docs/configuration.md#vaadin-build)

---

## 📚 Documentation

**Guides**

- 📖 [Wiki Documentation](../../wiki)
- 💎 [Feature Details](docs/features.md)
- ⚙️ [Configuration Reference](docs/configuration.md)
- ✨ [Vaadin Copilot Integration](docs/copilot-integration.md)
- 🔧 [CRUD & Repository Services](../../wiki/Crud-List-repository-service)
- ⬆️ [v24 → v25 Migration Guide](docs/migration-v24-to-v25.md)
- 🗃️ [v24 Docs](docs/v24-docs.md) — setup notes and workarounds for v24 and older

**External**

- 📘 [Hilla Official Docs](https://vaadin.com/docs/latest/hilla)
- 🚀 [Quarkus Guides](https://quarkus.io/guides/)

**Maintainer**

- 🛠️ [Build and Test](docs/build-and-test.md)
- 🚢 [Release Process](docs/release-process.md)
- 🧬 [Update Codestarts](docs/update-codestarts.md)
- 🔢 [Bump Project Version](docs/bump-project-version.md)

---

## 📊 Usage Statistics

The extension reports itself to Vaadin's usage statistics mechanism (see [Hilla issue #211](https://github.com/vaadin/hilla/issues/211)) to help demonstrate adoption and encourage official support from Vaadin.

- 📈 Statistics are collected **only during development mode**
- 🔒 **No sensitive data** is collected
- 🚫 [How to opt out](https://github.com/vaadin/vaadin-usage-statistics#opting-out)

---

## 🤝 Contributors

Thanks goes to these wonderful people ([emoji key](https://allcontributors.org/docs/en/emoji-key)):

<!-- ALL-CONTRIBUTORS-LIST:START - Do not remove or modify this section -->
<!-- prettier-ignore-start -->
<!-- markdownlint-disable -->
<table>
  <tbody>
    <tr>
      <td align="center" valign="top" width="14.28%"><a href="https://github.com/mcollovati"><img src="https://avatars.githubusercontent.com/u/4648894?s=100" width="100px;" alt="Marco Collovati"/><br /><sub><b>Marco Collovati</b></sub></a><br /><a href="https://github.com/mcollovati/quarkus-hilla/commits?author=mcollovati" title="Code">💻</a> <a href="#maintenance-mcollovati" title="Maintenance">🚧</a></td>
      <td align="center" valign="top" width="14.28%"><a href="https://github.com/Dudeplayz"><img src="https://avatars.githubusercontent.com/u/15174076?v=4?s=100" width="100px;" alt="Dario Götze"/><br /><sub><b>Dario Götze</b></sub></a><br /><a href="https://github.com/mcollovati/quarkus-hilla/commits?author=Dudeplayz" title="Code">💻</a> <a href="#maintenance-Dudeplayz" title="Maintenance">🚧</a></td>
    </tr>
  </tbody>
</table>
<!-- markdownlint-restore -->
<!-- prettier-ignore-end -->

<!-- ALL-CONTRIBUTORS-LIST:END -->

This project follows the [all-contributors](https://github.com/all-contributors/all-contributors) specification. Contributions of any kind are welcome!

---

## 🙏 Credits

The banner for this project was created using the awesome [Banner Maker](https://github.com/obarlik/banner-maker) by [@obarlik](https://github.com/obarlik).
