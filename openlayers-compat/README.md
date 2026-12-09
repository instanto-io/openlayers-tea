# OpenLayers Java API

This module adapts 287 Java sources from
`com.github.tdesjardins:gwt-ol3:8.7.0:sources` to TeaVM and adds local
conveniences: a runtime asset loader, an ol-mapbox-style facade and a binding
for the MapLibre renderer layer. The build downloads the pinned source archive,
merges `src/main/java` over it, and writes the adapted tree to
`target/teavm-sources`. Edit `src/main/java`, never the generated copy.

The module compiles `ol`, `ol.event`, `ol.events`, `ol.layer`, `ol.source`,
`ol.style`, `ol.proj` and the rest of the inherited API. It is packaged against
OpenLayers 10.8.0 rather than the OpenLayers version gwt-ol3 originally
targeted, so verify the specific API you use.

## Asset loading

`ol.utils.OpenLayersResources` loads JavaScript and CSS once per URL and shares
concurrent requests. Provide a container with a nonzero height, serve the WebJar
contents under `webjars/`, and wait before creating a map:

```java
OpenLayersResources.whenReady(() -> createMap(), error -> showError(error));
// Or: OpenLayersResources.whenReady("/assets/openlayers/", ready, onError);
```

`whenReady` expects an OpenLayers package directory containing `ol.css` and
`dist/ol.js`, defaulting to `webjars/ol/10.8.0/`. The optional style pipeline
uses `whenMapboxStyleReady`, which loads OpenLayers, then MapLibre GL CSS and
JavaScript, then `olms.js`. Its defaults are `webjars/ol/10.8.0/`,
`webjars/maplibre-gl/5.16.0/dist/` and
`webjars/ol-mapbox-style/13.4.2/dist/`.

For the MapLibre renderer layer, `whenMapLibreLayerReady` loads OpenLayers,
MapLibre GL and the `ol-maplibre-layer.js` bundle from the
`io.instanto:ol-maplibre-layer-webjar` artifact. Its renderer directory defaults
to `webjars/ol-maplibre-layer/2.0.0/dist/`.

Each missing global (`ol`, `maplibregl`, `olms`, `olml`) is checked before the
next script is used. Loads time out after 20 seconds. A failed load removes the
inserted script or stylesheet and permits a retry. The loader never fetches map
tiles.

## Mapbasics

Construct options with `OLFactory` and pass them to the typed constructors:

```java
ViewOptions view = OLFactory.createOptions();
view.setCenter(Projection.fromLonLat(OLFactory.createCoordinate(-0.1276, 51.5072)));
view.setZoom(12);

MapOptions options = OLFactory.createOptions();
options.setTarget("map");
options.setView(new View(view));

Map map = new Map(options);
map.addLayer(new Tile(OLFactory.createLayerOptionsWithSource(new Osm())));
```

`OLFactory.createOptions()` returns a native options object, so unused setters
stay absent. A map's click listener receives `ol.MapBrowserEvent`; a lifecycle
listener can use `ol.events.Event`. Store listener references when you need to
remove selected listeners with `un(...)`.

To dispose of a map, clear its target and remove the container's children:

```java
map.setTarget((String) null);
container.innerHTML = "";
```

Remove application listeners and release layer references as required by the
host application. A detached container by itself is not a disposal signal.

## ol-mapbox-style facade

`ol.mapboxstyle.OpenLayersMapboxStyle` calls the global `olms` bundle:

```java
OpenLayersMapboxStyle.apply(map, styleUrl)
    .then(applied -> { /* style ready */ return null; })
    .catch_(error -> { /* report failure */ return null; });
```

`apply(Map, String)` and `apply(Map, String, Object)` return the native promise
from ol-mapbox-style. `applyStyle` and `applyBackground` target a vector layer
and a map or layer respectively. Loading `olms.js` requires OpenLayers to be
present first; use the resource loader rather than adding the script directly.

## MapLibre renderer layer

`ol.maplibre.MapLibreLayer` binds the `olml.MapLibreLayer` class from
`@geoblocks/ol-maplibre-layer`. It renders a Mapbox/MapLibre style with MapLibre
GL inside one OpenLayers layer, keeping center and zoom in sync with the
OpenLayers view:

```java
MapLibreMapOptions glOptions = OLFactory.createOptions();
glOptions.setStyle("styles/osm-raster.json");

MapLibreLayerOptions options = OLFactory.createOptions();
options.setMapLibreOptions(glOptions);
map.addLayer(new MapLibreLayer(options));
```

The layer adds its own container, disables MapLibre interaction and attribution,
and registers an OpenLayers attribution source. `MapLibreMapOptions` covers the
common constructor options. `MapLibreLayer.getMapLibreMap()` returns a small
`MapLibreMap` surface for `loaded()`, `isStyleLoaded()`, `setStyle(...)`,
`getCenter()`, `resize()` and `remove()`, not a complete MapLibre binding.

The runtime is provided by the `io.instanto:ol-maplibre-layer-webjar` artifact.
No upstream WebJar is published, so this repository builds one from the pinned
npm release. The WebJar packages the upstream `lib/` and metadata, plus a UMD
browser bundle. Its `manifest.json` records the npm tarball, integrity, Rollup
externals and bundle SHA-256; see the
[WebJar module](../ol-maplibre-layer-webjar/README.md).

## Vector and GeoJSON layers

The inherited API already covers vector sources, formats, styles, overlays and
hit-testing. A GeoJSON source with a feature projection and a style can be
created entirely in Java:

```java
GeoJsonOptions formatOptions = OLFactory.createOptions();
formatOptions.setFeatureProjection(Projection.get("EPSG:3857"));

VectorOptions sourceOptions = OLFactory.createOptions();
sourceOptions.setUrl("data/london.geojson");
sourceOptions.setFormat(new GeoJson(formatOptions));
ol.source.Vector source = new ol.source.Vector(sourceOptions);

VectorLayerOptions layerOptions = OLFactory.createOptions();
layerOptions.setSource(source);
map.addLayer(new ol.layer.Vector(layerOptions));
```

`feature.get("name")` reads a GeoJSON property. `map.forEachFeatureAtPixel(...)`
provides the feature and layer for a click; the showcase combines it with an
`ol.Overlay` popup.

## Adaptation boundaries

The shared `gwt-resources-compat-maven-plugin` pipeline rewrites JsInterop
declarations for TeaVM. This module opts into:

- `packageNamespace`: unannotated native classes use their Java package as the
  JavaScript namespace, matching GWT JsInterop defaults. For example,
  `new ol.Map(...)`, `new ol.View(...)` and `ol.source.OSM` map to the
  OpenLayers globals the bundle actually defines.
- `legacyJsni`: the four JSNI bodies inherited from gwt-ol3 are translated to
  TeaVM `@JSBody` methods.

Formatting, generated modification notices and any further rewrites are part of
the build. The original upstream notices remain in the generated files and in
[pinned provenance](upstream.json).

## Source and licensing

Upstream: <https://github.com/tdesjardins/gwt-ol3>. Maven pins
`com.github.tdesjardins:gwt-ol3:8.7.0:sources`; `upstream.json` records the URL
and SHA-256. The inherited API is Apache-2.0; the module license retains that
text and attribution in `src/main/resources/META-INF/LICENSE` with a matching
`NOTICE`. OpenLayers, ol-mapbox-style and MapLibre GL JS are separate WebJar
distributions under their own BSD licenses. `@geoblocks/ol-maplibre-layer` is
published as a local WebJar under BSD-3-Clause with pinned provenance. See the
repository [NOTICE](../NOTICE).
