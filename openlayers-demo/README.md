# OpenLayers showcase

The showcase is a TeaVM-compiled page with six scenes:

1. a raster OpenLayers map using `ol.Map`, `ol.View` and `ol.source.OSM`;
2. a MapLibre-style scene built from the local `styles/osm-raster.json`
   document through `olms.apply()`;
3. the same style rendered by MapLibre GL through the `ol-maplibre-layer`
   binding;
4. a GeoJSON vector layer with shared point/polygon styling, a scale line and
   an overlay popup that reads feature properties on click;
5. a projection switcher that renders the same features in Web Mercator or
   WGS84, with view rotation, a zoom slider and an overview map;
6. an editable GeoJSON scene with select, modify, snap, draw and delete
   interactions.

All scenes come from Java. The page also demonstrates map events, zoom and
recenter controls, scene destruction/recreation, loader sharing and packaged
legal documents.

## Run it

From the repository root:

```sh
mvn clean verify
python3 -m http.server 8770 --bind 127.0.0.1 \
  --directory openlayers-demo/target/site
```

Open <http://127.0.0.1:8770/>. The page fetches OpenStreetMap raster tiles, so
it needs a network connection. The OpenLayers, ol-mapbox-style and MapLibre
JavaScript and CSS are copied from WebJars into `target/site/webjars/`, including
the local `io.instanto:ol-maplibre-layer-webjar` artifact.

## Browser contract

`OpenLayersDemoIT` starts an in-process HTTP server for `target/site`, launches
Chromium through Playwright, and:

- checks the packaged project, module and WebJar licenses;
- verifies loader concurrency, repeated calls and failure cleanup;
- confirms the raster canvas appears, the scale line exists and the OSM tile
  endpoint is requested;
- clicks the map and checks the Java-rendered coordinate;
- switches to the style scene and waits for the `olms.apply()` promise;
- switches to the MapLibre renderer scene, checks the style and MapLibre map
  state, canvas size and shared script loads;
- switches to the vector scene, checks the GeoJSON feature count, clicks the
  centre feature and reads the popup properties;
- switches to the projection scene, checks Mercator/WGS84 switching, rotation,
  the zoom slider and the overview map;
- switches to the edit scene, draws a point, selects it, deletes it and checks
  the feature count;
- switches back to the raster scene and checks that listeners do not leak;
- validates the legal page links.

The tile endpoint is intercepted with a generated PNG, so the contract is
deterministic and does not depend on the public tile service. Screenshots are
written to `target/openlayers-raster.png`, `target/openlayers-mapbox-style.png`,
`target/openlayers-maplibre-layer.png`, `target/openlayers-vector.png`,
`target/openlayers-projection.png` and `target/openlayers-edit.png`.

To run only the browser contract after a build:

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn verify -pl openlayers-demo
```

The static `target/site` directory can also be served by an application web
server. Keep the `webjars/`, `legal/`, `styles/` and `data/` directories
together with `index.html` and `maps.js`.
