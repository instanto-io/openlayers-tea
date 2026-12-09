package io.instanto.compat.maps;

import com.google.gwt.dom.client.DivElement;
import com.google.gwt.dom.client.Document;
import elemental2.dom.DomGlobal;
import ol.Coordinate;
import ol.Feature;
import ol.Map;
import ol.MapOptions;
import ol.OLFactory;
import ol.Overlay;
import ol.OverlayOptions;
import ol.View;
import ol.ViewOptions;
import ol.control.ScaleLine;
import ol.control.ScaleLineOptions;
import ol.event.EventListener;
import ol.format.GeoJson;
import ol.format.GeoJsonOptions;
import ol.layer.Tile;
import ol.layer.VectorLayerOptions;
import ol.mapboxstyle.OpenLayersMapboxStyle;
import ol.maplibre.MapLibreLayer;
import ol.maplibre.MapLibreLayerOptions;
import ol.maplibre.MapLibreLngLat;
import ol.maplibre.MapLibreMap;
import ol.maplibre.MapLibreMapOptions;
import ol.proj.Projection;
import ol.source.Osm;
import ol.source.VectorOptions;
import ol.style.Circle;
import ol.style.CircleOptions;
import ol.style.Fill;
import ol.style.FillOptions;
import ol.style.Stroke;
import ol.style.StrokeOptions;
import ol.style.Style;
import ol.style.StyleOptions;
import ol.utils.OpenLayersResources;

/** An OpenLayers map built entirely through the adapted Java API. */
public final class OpenLayersDemo {
  private static final String CLICK_EVENT = "click";
  private static final String ARIA_PRESSED = "aria-pressed";
  private static final String STYLE_URL = "styles/osm-raster.json";
  private static final String VECTOR_URL = "data/london.geojson";
  private static final String[] SCENES = {
    "scene-raster", "scene-style", "scene-renderer", "scene-vector"
  };
  private static final String[] TITLES = {
    "Raster map", "MapLibre style", "MapLibre renderer", "Vector & GeoJSON"
  };
  private static final String[] DESCRIPTIONS = {
    "ol.Map, ol.View and an OpenStreetMap tile layer from Java.",
    "olms.apply() turns a Mapbox/MapLibre style document into OpenLayers layers.",
    "@geoblocks/ol-maplibre-layer renders a MapLibre style inside an OpenLayers layer.",
    "A GeoJSON source, feature style and click popup built from Java."
  };

  private static final int RASTER = 0;
  private static final int STYLE = 1;
  private static final int RENDERER = 2;
  private static final int VECTOR = 3;

  private static Map map;
  private static int scene;
  private static boolean mapboxStyleReady;
  private static boolean mapboxStyleLoading;
  private static boolean mapLibreLayerReady;
  private static boolean mapLibreLayerLoading;
  private static Overlay popup;
  private static DivElement popupElement;
  private static int clicks;

  public static void main(String[] args) {
    if (DomGlobal.location.search.contains("verify-loader-error")) {
      OpenLayersResources.whenReady(
          "missing-openlayers/",
          () -> status("Unexpected load"),
          error -> DomGlobal.document.body.setAttribute("data-loader-error", error));
      return;
    }
    if (DomGlobal.location.search.contains("verify-api")) {
      OpenLayersResources.whenReady(
          () -> DomGlobal.document.body.setAttribute("data-loader-concurrent", "ready"),
          OpenLayersDemo::loadFailed);
    }
    OpenLayersResources.whenReady(OpenLayersDemo::start, OpenLayersDemo::loadFailed);
  }

  private static void loadFailed(String error) {
    status(error);
    DomGlobal.document.body.setAttribute("data-loader-error", error);
  }

  private static void start() {
    OpenLayersResources.whenReady(
        () -> DomGlobal.document.body.setAttribute("data-loader-repeated", "ready"),
        OpenLayersDemo::loadFailed);
    bindControls();
    showScene();
  }

  private static void bindControls() {
    for (int i = 0; i < SCENES.length; i++) {
      int index = i;
      DomGlobal.document
          .getElementById(SCENES[i])
          .addEventListener(
              CLICK_EVENT,
              event -> {
                scene = index;
                showScene();
              });
    }
    DomGlobal.document
        .getElementById("zoom-in")
        .addEventListener(CLICK_EVENT, event -> adjustZoom(1));
    DomGlobal.document
        .getElementById("zoom-out")
        .addEventListener(CLICK_EVENT, event -> adjustZoom(-1));
    DomGlobal.document.getElementById("center").addEventListener(CLICK_EVENT, event -> recenter());
  }

  private static void showScene() {
    if (scene == STYLE && !mapboxStyleReady) {
      if (!mapboxStyleLoading) {
        mapboxStyleLoading = true;
        status("Loading the MapLibre style runtime…");
        OpenLayersResources.whenMapboxStyleReady(
            () -> {
              mapboxStyleLoading = false;
              mapboxStyleReady = true;
              if (scene == STYLE) render();
            },
            error -> {
              mapboxStyleLoading = false;
              loadFailed(error);
            });
      }
      return;
    }
    if (scene == RENDERER && !mapLibreLayerReady) {
      if (!mapLibreLayerLoading) {
        mapLibreLayerLoading = true;
        status("Loading the MapLibre renderer runtime…");
        OpenLayersResources.whenMapLibreLayerReady(
            () -> {
              mapLibreLayerLoading = false;
              mapLibreLayerReady = true;
              if (scene == RENDERER) render();
            },
            error -> {
              mapLibreLayerLoading = false;
              loadFailed(error);
            });
      }
      return;
    }
    render();
  }

  private static void render() {
    destroy();
    ViewOptions viewOptions = OLFactory.createOptions();
    viewOptions.setCenter(Projection.fromLonLat(OLFactory.createCoordinate(-0.1276, 51.5072)));
    viewOptions.setZoom(12);

    MapOptions mapOptions = OLFactory.createOptions();
    mapOptions.setTarget("map");
    mapOptions.setView(new View(viewOptions));

    Map current = new Map(mapOptions);
    map = current;
    if (scene == RASTER) {
      addRaster(current);
    } else if (scene == STYLE) {
      addMapboxStyle(current);
    } else if (scene == RENDERER) {
      addMapLibreRenderer(current);
    } else {
      addVectorGeoJson(current);
    }
    bindMapEvents(current);
    addScaleLine(current);
    sceneButtons();
    zoomLabel();
    sceneHeadings();
    status(sceneStatus());
  }

  private static void addRaster(Map current) {
    current.addLayer(new Tile(OLFactory.createLayerOptionsWithSource(new Osm())));
  }

  private static void addMapboxStyle(Map current) {
    OpenLayersMapboxStyle.apply(current, STYLE_URL)
        .then(
            applied -> {
              if (map == current) status("Ready · ol-mapbox-style");
              return null;
            })
        .catch_(
            error -> {
              if (map == current) {
                loadFailed("Could not apply the MapLibre style: " + error);
              }
              return null;
            });
  }

  private static void addMapLibreRenderer(Map current) {
    MapLibreMapOptions mapLibreOptions = OLFactory.createOptions();
    mapLibreOptions.setStyle(STYLE_URL);

    MapLibreLayerOptions layerOptions = OLFactory.createOptions();
    layerOptions.setMapLibreOptions(mapLibreOptions);

    MapLibreLayer layer = new MapLibreLayer(layerOptions);
    layer.once(
        "load",
        (EventListener<ol.events.Event>)
            event -> {
              if (map != current) return;
              MapLibreMap renderer = layer.getMapLibreMap();
              DomGlobal.document.body.setAttribute(
                  "data-maplibre-layer", String.valueOf(layer.isLoaded()));
              DomGlobal.document.body.setAttribute(
                  "data-maplibre-style-loaded",
                  String.valueOf(renderer != null && renderer.isStyleLoaded()));
              if (renderer != null) {
                DomGlobal.document.body.setAttribute(
                    "data-maplibre-zoom", String.valueOf(renderer.getZoom()));
                MapLibreLngLat center = renderer.getCenter();
                if (center != null) {
                  DomGlobal.document.body.setAttribute(
                      "data-maplibre-center",
                      round(center.getLng()) + "," + round(center.getLat()));
                }
              }
              status("Ready · MapLibre renderer");
            });
    current.addLayer(layer);
  }

  private static void addVectorGeoJson(Map current) {
    current.addLayer(new Tile(OLFactory.createLayerOptionsWithSource(new Osm())));

    GeoJsonOptions geoJsonOptions = OLFactory.createOptions();
    geoJsonOptions.setFeatureProjection(Projection.get("EPSG:3857"));
    VectorOptions sourceOptions = OLFactory.createOptions();
    sourceOptions.setUrl(VECTOR_URL);
    sourceOptions.setFormat(new GeoJson(geoJsonOptions));
    ol.source.Vector source = new ol.source.Vector(sourceOptions);

    VectorLayerOptions layerOptions = OLFactory.createOptions();
    layerOptions.setSource(source);
    layerOptions.setStyle(vectorStyle());
    current.addLayer(new ol.layer.Vector(layerOptions));

    source.once(
        "featuresloadend",
        (EventListener<ol.events.Event>)
            event -> {
              if (map != current) return;
              DomGlobal.document.body.setAttribute(
                  "data-vector-features", String.valueOf(source.getFeatures().length));
              status("Ready · vector GeoJSON (" + source.getFeatures().length + " features)");
            });
    source.once(
        "featuresloaderror",
        (EventListener<ol.events.Event>)
            event -> {
              if (map == current) loadFailed("Could not load " + VECTOR_URL);
            });

    addPopup(current);
  }

  private static Style vectorStyle() {
    FillOptions fillOptions = OLFactory.createOptions();
    fillOptions.setColor(new ol.color.Color(36, 120, 90, 0.28));
    Fill fill = OLFactory.createFill(fillOptions);

    StrokeOptions strokeOptions = OLFactory.createOptions();
    strokeOptions.setColor(new ol.color.Color(36, 120, 90, 1));
    strokeOptions.setWidth(2);
    Stroke stroke = OLFactory.createStroke(strokeOptions);

    CircleOptions circleOptions = OLFactory.createOptions();
    circleOptions.setRadius(7);
    circleOptions.setFill(fill);
    circleOptions.setStroke(stroke);
    Circle circle = OLFactory.createCircleStyle(circleOptions);

    StyleOptions styleOptions = OLFactory.createOptions();
    styleOptions.setFill(fill);
    styleOptions.setStroke(stroke);
    styleOptions.setImage(circle);
    return OLFactory.createStyle(styleOptions);
  }

  private static void addPopup(Map current) {
    popupElement = Document.get().createDivElement();
    popupElement.setId("popup");
    popupElement.setClassName("feature-popup");
    popupElement.setAttribute("role", "status");
    popupElement.setAttribute("aria-live", "polite");
    popupElement.getStyle().setProperty("display", "none");

    OverlayOptions popupOptions = OLFactory.createOptions();
    popupOptions.setElement(popupElement);
    popupOptions.setPositioning("bottom-center");
    popupOptions.setOffset(OLFactory.createPixel(0, -12));
    popupOptions.setStopEvent(false);
    popup = new Overlay(popupOptions);
    current.addOverlay(popup);
  }

  private static void bindMapEvents(Map current) {
    current.on(
        "click",
        (EventListener<ol.MapBrowserEvent>)
            event -> {
              clicks++;
              Coordinate coordinate = event.getCoordinate();
              DomGlobal.document.getElementById("clicks").textContent = "Map clicks: " + clicks;
              DomGlobal.document.getElementById("position").textContent =
                  "Last click: " + round(coordinate.getX()) + ", " + round(coordinate.getY());
              if (scene == VECTOR) showFeature(current, event);
            });
    current.on("moveend", (EventListener<ol.events.Event>) event -> zoomLabel());
  }

  private static void showFeature(Map current, ol.MapBrowserEvent event) {
    if (popup == null || popupElement == null) return;
    popup.setPosition(null);
    popupElement.getStyle().setProperty("display", "none");
    current.forEachFeatureAtPixel(
        event.getPixel(),
        (feature, layer) -> {
          popupElement.setInnerHTML(
              "<strong>"
                  + property(feature, "name")
                  + "</strong><span>"
                  + property(feature, "kind")
                  + "</span>");
          popupElement.getStyle().setProperty("display", "block");
          popup.setPosition(event.getCoordinate());
          return true;
        });
  }

  private static String property(Feature feature, String key) {
    Object value = feature.get(key);
    return value == null ? "" : String.valueOf(value);
  }

  private static void addScaleLine(Map current) {
    ScaleLineOptions scaleOptions = OLFactory.createOptions();
    scaleOptions.setUnits("metric");
    scaleOptions.setBar(false);
    current.addControl(new ScaleLine(scaleOptions));
  }

  private static void destroy() {
    if (map != null) {
      map.setTarget((String) null);
      map = null;
    }
    popup = null;
    popupElement = null;
    elemental2.dom.Element container = DomGlobal.document.getElementById("map");
    container.innerHTML = "";
    DomGlobal.document.body.removeAttribute("data-maplibre-layer");
    DomGlobal.document.body.removeAttribute("data-maplibre-style-loaded");
    DomGlobal.document.body.removeAttribute("data-maplibre-zoom");
    DomGlobal.document.body.removeAttribute("data-maplibre-center");
    DomGlobal.document.body.removeAttribute("data-vector-features");
  }

  private static void adjustZoom(double delta) {
    if (map == null) return;
    View view = map.getView();
    view.setZoom(view.getZoom() + delta);
    zoomLabel();
    status("Zoom set to " + view.getZoom());
  }

  private static void recenter() {
    if (map == null) return;
    map.getView().setCenter(Projection.fromLonLat(OLFactory.createCoordinate(-0.1276, 51.5072)));
    zoomLabel();
    status("Centered on London");
  }

  private static void sceneButtons() {
    for (int i = 0; i < SCENES.length; i++) {
      DomGlobal.document
          .getElementById(SCENES[i])
          .setAttribute(ARIA_PRESSED, String.valueOf(scene == i));
    }
  }

  private static void sceneHeadings() {
    DomGlobal.document.getElementById("scene-title").textContent = TITLES[scene];
    DomGlobal.document.getElementById("scene-description").textContent = DESCRIPTIONS[scene];
  }

  private static String sceneStatus() {
    if (scene == RASTER) return "Ready · OpenLayers OSM";
    if (scene == STYLE) return "Applying ol-mapbox-style…";
    if (scene == RENDERER) return "Loading MapLibre renderer…";
    return "Loading vector GeoJSON…";
  }

  private static void zoomLabel() {
    if (map == null) {
      DomGlobal.document.getElementById("zoom").textContent = "Zoom: —";
      return;
    }
    double zoom = map.getView().getZoom();
    DomGlobal.document.getElementById("zoom").textContent =
        "Zoom: " + (zoom == (long) zoom ? String.valueOf((long) zoom) : round(zoom));
  }

  private static String round(double value) {
    return String.valueOf(Math.round(value * 10000.0) / 10000.0);
  }

  private static void status(String text) {
    DomGlobal.document.getElementById("status").textContent = text;
  }
}
