# OpenLayers for TeaVM

This project brings the **gwt-ol3 Java API for OpenLayers** to TeaVM, plus a
small Java facade for **ol-mapbox-style**, a binding for the **MapLibre GL
renderer layer** and the runtime assets those integrations need. It adapts the
pinned `gwt-ol3` source archive during the Maven build, so the repository keeps
adapter inputs rather than a maintained copy of the upstream Java sources.

**Alpha — `0.1.0-SNAPSHOT`.** The showcase and browser contract cover the
features described here. Other inherited APIs still need review.

[Showcase](https://instanto-io.github.io/openlayers-tea/) · [API guide](openlayers-compat/README.md)

## Maven modules and coordinates

| Module | Purpose |
| --- | --- |
| `ol-maplibre-layer-webjar` | Pinned `@geoblocks/ol-maplibre-layer` 2.0.0 npm package and browser bundle as a publishable WebJar |
| `openlayers-compat` | gwt-ol3 8.7.0 sources adapted to TeaVM, the asset loader, the ol-mapbox-style facade and the MapLibre renderer layer binding |
| `openlayers-demo` | Static showcase and Chromium browser contract |

```xml
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>openlayers-compat</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>ol-maplibre-layer-webjar</artifactId>
  <version>2.0.0-SNAPSHOT</version>
</dependency>
```

`openlayers-compat` brings the WebJar transitively. No upstream WebJar exists
for `@geoblocks/ol-maplibre-layer`, so this project publishes its own from the
pinned npm release.

Use `openlayers-compat` in a TeaVM application with the Instanto compatibility
toolchain. The artifact replaces `com.github.tdesjardins:gwt-ol3`; both define
the same `ol` classes and should not be included together. This is a TeaVM
binding, not an OpenLayers reimplementation.

## Viewing the showcase

With the prerequisites in [Development](DEVELOPMENT.md) installed:

```sh
mvn clean verify
python3 -m http.server 8770 --bind 127.0.0.1 \
  --directory openlayers-demo/target/site
```

Open <http://127.0.0.1:8770/>. The page needs a network connection for
OpenStreetMap tiles; JavaScript and CSS are served locally from the packaged
WebJars. The Maven `verify` phase also runs the Chromium contract and writes
screenshots to `openlayers-demo/target/`.

The showcase has ten scenes: raster OSM; the same local Mapbox/MapLibre style
rendered through `olms.apply()` and through a MapLibre GL layer; a vector-tile
scene using a MapLibre style translated to native OpenLayers layers; a GeoJSON
vector scene with a click popup; a projection switcher between Web Mercator and
WGS84 with rotation, a WMS base layer, a zoom slider and an overview map; an
editable GeoJSON scene with select, modify, snap, draw and delete interactions;
a KML scene parsed with `ol.format.Kml`; an annotations scene contrasting world
markers and DOM overlays with a screen-fixed HUD and pixel conversion; and a
clustering scene with count labels and programmatic expansion. It also exercises
map events, scene switching and loader concurrency.

## Load the runtime

The dependency includes the `ol` 10.8.0, `ol-mapbox-style` 13.4.2,
`maplibre-gl` 5.16.0 and `ol-maplibre-layer` 2.0.0 WebJars. Serve their
`META-INF/resources/` contents from your application, or copy them into the
static output as shown in the [demo POM](openlayers-demo/pom.xml). The WebJar
layout is expected below `webjars/`.

Provide a container with a height:

```html
<div id="map" style="height:480px"></div>
```

Load OpenLayers before creating a map:

```java
import ol.utils.OpenLayersResources;

OpenLayersResources.whenReady(
    () -> createMap(),
    error -> showError(error));
```

The default directory is `webjars/ol/10.8.0/`, relative to the host page.
Repeated calls share the load; a failed load removes its inserted nodes and can
be retried. An existing `ol` global is reused.

For styles, load OpenLayers, MapLibre GL and ol-mapbox-style in order:

```java
OpenLayersResources.whenMapboxStyleReady(
    () -> applyStyleScene(),
    error -> showError(error));
```

The default directories are `webjars/ol/10.8.0/`,
`webjars/maplibre-gl/5.16.0/dist/` and
`webjars/ol-mapbox-style/13.4.2/dist/`.

For the MapLibre renderer layer, load OpenLayers, MapLibre GL and the
`ol-maplibre-layer` WebJar bundle; ol-mapbox-style is not required:

```java
OpenLayersResources.whenMapLibreLayerReady(
    () -> addRendererLayer(),
    error -> showError(error));
```

The default renderer directory is
`webjars/ol-maplibre-layer/2.0.0/dist/`.

## Create a map and add layers

Inside the ready callback, use `OLFactory` and the option types:

```java
import ol.*;
import ol.layer.Tile;
import ol.proj.Projection;
import ol.source.Osm;

ViewOptions view = OLFactory.createOptions();
view.setCenter(
    Projection.fromLonLat(OLFactory.createCoordinate(-0.1276, 51.5072)));
view.setZoom(12);

MapOptions options = OLFactory.createOptions();
options.setTarget("map");
options.setView(new View(view));

Map map = new Map(options);
map.addLayer(new Tile(OLFactory.createLayerOptionsWithSource(new Osm())));
```

Keep the map and layer references with the owning component. `setTarget(String)`
attaches the map to the container. A null target detaches it. Remove the
container's children and release application-held layer, listener and callback
references when the view is discarded. Listeners registered with `map.on(...)`
belong to that map instance; creating a new map does not carry them over.

OpenLayers uses `[longitude, latitude]` for geographic functions such as
`Projection.fromLonLat(...)` and map view coordinates in the default
`EPSG:3857` projection.

## Apply a MapLibre style

`ol-mapbox-style` turns a Mapbox/MapLibre style document into OpenLayers layers:

```java
import ol.mapboxstyle.OpenLayersMapboxStyle;

OpenLayersMapboxStyle.apply(map, "styles/osm-raster.json")
    .then(
        applied -> {
          // Style and sources are ready.
          return null;
        })
    .catch_(
        error -> {
          // Report the load or style error.
          return null;
        });
```

`apply` resolves with the map after its style has been applied. The facade also
exposes `applyStyle`, `applyBackground` and the overload that accepts
ol-mapbox-style options. Styles may come from a URL or a JSON string. A style
document can reference raster, vector, GeoJSON and other sources; support still
depends on the OpenLayers build and the style's source types.

## Render a style through MapLibre GL

`ol-maplibre-layer` hosts a MapLibre map inside an OpenLayers layer and keeps
its center and zoom synchronized with the OpenLayers view:

```java
import ol.maplibre.MapLibreLayer;
import ol.maplibre.MapLibreLayerOptions;
import ol.maplibre.MapLibreMapOptions;

MapLibreMapOptions glOptions = OLFactory.createOptions();
glOptions.setStyle("styles/osm-raster.json");

MapLibreLayerOptions options = OLFactory.createOptions();
options.setMapLibreOptions(glOptions);

MapLibreLayer layer = new MapLibreLayer(options);
layer.once(
    "load",
    (EventListener<ol.events.Event>) event -> {
      // The MapLibre style is loaded and rendering.
    });
map.addLayer(layer);
```

The layer disables MapLibre interaction and attribution; OpenLayers remains the
interaction owner and adds an attribution source. Use
`layer.getMapLibreMap()` for the small `MapLibreMap` surface (`loaded()`,
`isStyleLoaded()`, `setStyle(...)`, `getCenter()`, `resize()` and `remove()`).
This is not a complete MapLibre binding; add typed methods as needed.

## Vector layers and GeoJSON

Load a GeoJSON document through an OpenLayers vector source and style the
features with ordinary `ol.style` values:

```java
GeoJsonOptions formatOptions = OLFactory.createOptions();
formatOptions.setFeatureProjection(Projection.get("EPSG:3857"));

VectorOptions sourceOptions = OLFactory.createOptions();
sourceOptions.setUrl("data/london.geojson");
sourceOptions.setFormat(new GeoJson(formatOptions));
ol.source.Vector source = new ol.source.Vector(sourceOptions);

VectorLayerOptions layerOptions = OLFactory.createOptions();
layerOptions.setSource(source);
layerOptions.setStyle(style);
map.addLayer(new ol.layer.Vector(layerOptions));
```

Use `source.once("featuresloadend", ...)` to react after the documents loads.
Feature properties can be read with `feature.get("name")`, and map clicks can
hit-test with `map.forEachFeatureAtPixel(event.getPixel(), ...)`. The showcase
uses that path to fill an `ol.Overlay` popup.

## Compatibility and licensing

The build compiles 287 adapted gwt-ol3 sources against the shared TeaVM
compatibility layer, with GWT JsInterop package namespaces and JSNI translated
to `@JSBody`. Source adaptation is intentionally partial: it rewrites known
GWT-specific declarations and leaves the API shape intact. APIs outside the
showcase have not all been exercised in a browser.

[OpenLayers](https://openlayers.org/), [ol-mapbox-style](https://github.com/openlayers/ol-mapbox-style)
and [MapLibre GL JS](https://maplibre.org/) are separate BSD-licensed WebJar
distributions. [@geoblocks/ol-maplibre-layer](https://github.com/geoblocks/ol-maplibre-layer)
is BSD-3-Clause. No upstream WebJar is published, so this repository builds and
publishes `io.instanto:ol-maplibre-layer-webjar` from the pinned npm release,
with provenance in the packaged
[manifest.json](ol-maplibre-layer-webjar/src/main/resources/META-INF/resources/webjars/ol-maplibre-layer/2.0.0/manifest.json).
Their license files are retained under the packaged `webjars/` directories and
linked from the showcase. The adapted Java API is based on
[gwt-ol3](https://github.com/tdesjardins/gwt-ol3), Copyright 2014-2025 gwt-ol
contributors, under the Apache License 2.0. See [NOTICE](NOTICE),
[LICENSE](LICENSE) and the module's
[pinned provenance](openlayers-compat/upstream.json). The showcase mirrors the
project and module notices under `legal/`.
