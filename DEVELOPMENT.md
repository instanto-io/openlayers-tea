# Development

## Prerequisites

- JDK 21. The build enforces `[21,22)`.
- Maven 3.9 or newer.
- Network access on the first build for Maven dependencies, the pinned
  `gwt-ol3` source archive and the pinned `@geoblocks/ol-maplibre-layer` npm
  tarball.
- Playwright browsers for `openlayers-demo` verification. The test uses the
  Chromium build already installed by `mvn verify` in sibling projects; install
  it with Playwright if needed.

## Build

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn clean verify
```

`verify` runs SpotBugs at the high-priority threshold, compiles the adapted
sources, builds the TeaVM demo, and runs the Chromium contract. The `production`
profile selects advanced TeaVM optimization:

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -Pproduction clean verify
```

Build one module at a time when the parent and `openlayers-compat` are already in
the local repository:

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn install -N
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn install -pl openlayers-compat
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn verify -pl openlayers-demo
```

## Source adaptation

`openlayers-compat` downloads
`com.github.tdesjardins:gwt-ol3:8.7.0:sources`, merges `src/main/java` over it,
and adapts the result into `target/teavm-sources`. The generated tree is the
compiled source directory. Delete `target/` to force a clean adaptation. Never
edit generated files: change the adapter in `teavm-compat`, the local overlay in
`src/main/java`, or the dependency versions in the POM.

The module opts into `packageNamespace` and `legacyJsni`. The former gives
unannotated native classes the JavaScript namespace of their Java package; the
latter translates the inherited JSNI bodies to TeaVM `@JSBody`. See the
[API guide](openlayers-compat/README.md#adaptation-boundaries).

## Installing the shared tooling

This build expects the Instanto compatibility artifacts in the local Maven
repository:

- `io.instanto:gwt-resources-compat-maven-plugin:0.1.0-SNAPSHOT`
- `io.instanto:jsinterop-binding-generator:0.1.0-SNAPSHOT`
- `io.instanto:gwt-user-compat`, `jsinterop-base-compat` and
  `elemental2-compat:1.2.3-SNAPSHOT`

When changing the adapter, install the tooling from `teavm-compat` first and
rerun the full reactor. The `packageNamespace` option defaults to `false`, so
other consumers keep their existing global-name behavior.

## Adding an API

1. Prefer a local overlay class under `openlayers-compat/src/main/java`.
2. Add a facade for a JavaScript global only when the generated binding cannot
   express the call cleanly.
3. Keep native methods on `@JsType` classes or static `@JsMethod` facades; do
   not add an edited copy of a generated file.
4. Extend the demo and the browser contract when the API affects rendering,
   events or cleanup.
5. Run `mvn clean verify` with JDK 21 before publishing.

## Repository layout

```text
openlayers-tea/
├── ol-maplibre-layer-webjar/  pinned npm package + UMD bundle WebJar
├── openlayers-compat/         adapted ol API, loaders, mapbox-style facade
├── openlayers-demo/           TeaVM showcase and Playwright contract
├── LICENSE              Apache-2.0, local project
├── NOTICE               inherited and runtime attributions
└── spotbugs-exclude.xml generated-binding exclusions
```

## Publication

The demo sets `maven.deploy.skip=true`. The compat and WebJar artifacts use the
inherited Instanto snapshot publishing configuration. Publish only after the
full Chromium contract passes and the packaged legal documents match the source
notices.

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn deploy -pl ol-maplibre-layer-webjar
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn deploy -pl openlayers-compat
```
