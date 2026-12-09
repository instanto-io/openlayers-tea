# @geoblocks/ol-maplibre-layer WebJar

This module publishes the upstream `@geoblocks/ol-maplibre-layer` 2.0.0 npm
release as a Maven WebJar:

```xml
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>ol-maplibre-layer-webjar</artifactId>
  <version>2.0.0-SNAPSHOT</version>
</dependency>
```

The build downloads the pinned npm tarball, verifies its SHA-256, and copies the
upstream package metadata, `lib/` and `src/` trees into:

```text
META-INF/resources/webjars/ol-maplibre-layer/2.0.0/
```

The upstream `LICENSE` is packaged beside those files. The project `LICENSE` and
`NOTICE` are added under `META-INF/`.

## Browser bundle

The upstream npm package publishes ES modules. For classic-script hosts, this
WebJar also contains a UMD bundle at:

```text
META-INF/resources/webjars/ol-maplibre-layer/2.0.0/dist/ol-maplibre-layer.js
```

It exposes `globalThis.olml` and keeps OpenLayers and MapLibre GL external so
they can be loaded as their normal WebJars:

```text
maplibre-gl                 -> globalThis.maplibregl
ol/layer/Layer.js           -> globalThis.ol.layer.Layer
ol/events/Event.js          -> globalThis.ol.events.Event
ol/Observable.js            -> globalThis.ol.Observable
ol/source.js                -> globalThis.ol.source
ol/math.js                  -> globalThis.ol.math
ol/proj.js                  -> globalThis.ol.proj
ol/renderer/Layer.js        -> globalThis.ol.renderer.Layer
ol/format/GeoJSON.js        -> globalThis.ol.format.GeoJSON
ol/geom.js                  -> globalThis.ol.geom
```

The bundle was generated with Rollup 4.70.0 from the upstream
`package/lib/index.js`. Its SHA-256 and the complete provenance are recorded in
`manifest.json`.

## Publishing

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn deploy -pl ol-maplibre-layer-webjar
```

The snapshot is published to the configured Instanto Maven repository. Bump the
module version and `manifest.json` together when tracking a new upstream release.
