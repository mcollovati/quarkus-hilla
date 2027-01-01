# Build and Test

## Build the extension

### Prerequisites:
- ☕ JDK 21 or later (JDK 17+ for versions < 25.0)
- 📦 Maven 3.8 or later

Build the extension and its required dependencies:

```bash
mvn -DskipTests -DskipITs=true install
```

<a id="vaadin-versions-on-main"></a>

### Vaadin versions on main

`main` builds against a pinned Vaadin release (`hilla.version`): the latest pre-release while
the next Vaadin minor is in development, the latest patch release afterwards. It does not build
against snapshots. A change in a Vaadin snapshot then cannot turn pull
requests red that did not cause it. Copilot is not released with every Vaadin version, so
`copilot.version` follows the version `vaadin-dev` depends on.

The nightly Snapshots Validation still builds `main` against the current snapshots and replaces
these versions itself. When it fails because Vaadin changed an API:

1. Adapt the extension in a pull request. Verify it locally against the snapshots:
   ```bash
   mvn -Dhilla.version=25.4-SNAPSHOT -Dcopilot.version=25.4-SNAPSHOT verify
   ```
2. Merge it together with raising `hilla.version` (and `copilot.version`) to the first
   release or pre-release that contains the change.

## Testing

### Run unit tests

Execute the test suite using the Maven `verify` goal:

```bash
mvn -DtrimStackTrace=false verify
```

### Run integration tests

End-to-end test modules are located in the `integration-tests` folder.  
To run integration tests, activate the Maven `it-tests` profile:

```bash
mvn -DtrimStackTrace=false -Pit-tests verify
```

### Run integration tests in production mode

Execute integration tests in production mode by activating both the `it-tests` and `production` profiles:

```bash
mvn -DtrimStackTrace=false -Pit-tests,production verify
```

### Debug tests

Run tests in debug mode and attach your IDE debugger to port `5005`:

```bash
mvn -DtrimStackTrace=false -Dmaven.surefire.debug -Pit-tests verify
```

> [!IMPORTANT]
> Integration tests use [Selenide](https://selenide.org/) for browser interaction (Chrome by default, Safari on macOS). Tests run in headless mode unless a debugger is attached via IDE or `-Dmaven.surefire.debug` flag.
