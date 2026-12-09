package io.instanto.compat.maps;

import com.google.gwt.dom.client.DivElement;
import com.google.gwt.dom.client.Document;
import elemental2.dom.DomGlobal;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import ol.Coordinate;
import ol.Feature;
import ol.Map;
import ol.MapOptions;
import ol.OLFactory;
import ol.Overlay;
import ol.OverlayOptions;
import ol.View;
import ol.ViewOptions;
import ol.control.OverviewMap;
import ol.control.OverviewMapOptions;
import ol.control.ScaleLine;
import ol.control.ScaleLineOptions;
import ol.control.ZoomSlider;
import ol.event.EventListener;
import ol.format.GeoJson;
import ol.format.GeoJsonOptions;
import ol.interaction.Draw;
import ol.interaction.DrawOptions;
import ol.interaction.Modify;
import ol.interaction.ModifyOptions;
import ol.interaction.Select;
import ol.interaction.SelectOptions;
import ol.interaction.Snap;
import ol.interaction.SnapOptions;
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
import ol.source.TileWms;
import ol.source.TileWmsOptions;
import ol.source.TileWmsParams;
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
  private static final String MERCATOR = "EPSG:3857";
  private static final String WGS84 = "EPSG:4326";
  private static final String[] SCENES = {
    "scene-raster",
    "scene-style",
    "scene-renderer",
    "scene-vector",
    "scene-projection",
    "scene-edit"
  };
  private static final String[] TITLES = {
    "Raster map",
    "MapLibre style",
    "MapLibre renderer",
    "Vector & GeoJSON",
    "Projection switcher",
    "Draw & edit"
  };
  private static final String[] DESCRIPTIONS = {
    "ol.Map, ol.View and an OpenStreetMap tile layer from Java.",
    "olms.apply() turns a Mapbox/MapLibre style document into OpenLayers layers.",
    "@geoblocks/ol-maplibre-layer renders a MapLibre style inside an OpenLayers layer.",
    "A GeoJSON source, feature style and click popup built from Java.",
    "The same features in Web Mercator or WGS84, with rotation and advanced controls.",
    "Select, modify, draw and delete features in a GeoJSON source."
  };

  private static final int RASTER = 0;
  private static final int STYLE = 1;
  private static final int RENDERER = 2;
  private static final int VECTOR = 3;
  private static final int PROJECTION = 4;
  private static final int EDIT = 5;

  private static Map map;
  private static int scene;
  private static boolean mapboxStyleReady;
  private static boolean mapboxStyleLoading;
  private static boolean mapLibreLayerReady;
  private static boolean mapLibreLayerLoading;
  private static Overlay popup;
  private static DivElement popupElement;
  private static String projectionCode = MERCATOR;
  private static double rotation;
  private static ol.source.Vector editSource;
  private static Select editSelect;
  private static Modify editModify;
  private static Draw editDraw;
  private static Snap editSnap;
  private static String editMode = "select";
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
    DomGlobal.document
        .getElementById("proj-3857")
        .addEventListener(CLICK_EVENT, event -> setProjection(MERCATOR));
    DomGlobal.document
        .getElementById("proj-4326")
        .addEventListener(CLICK_EVENT, event -> setProjection(WGS84));
    DomGlobal.document
        .getElementById("rotate")
        .addEventListener(CLICK_EVENT, event -> toggleRotation());
    DomGlobal.document
        .getElementById("edit-select")
        .addEventListener(CLICK_EVENT, event -> setEditMode("select"));
    DomGlobal.document
        .getElementById("edit-modify")
        .addEventListener(CLICK_EVENT, event -> setEditMode("modify"));
    DomGlobal.document
        .getElementById("draw-point")
        .addEventListener(CLICK_EVENT, event -> setEditMode("Point"));
    DomGlobal.document
        .getElementById("draw-line")
        .addEventListener(CLICK_EVENT, event -> setEditMode("LineString"));
    DomGlobal.document
        .getElementById("draw-polygon")
        .addEventListener(CLICK_EVENT, event -> setEditMode("Polygon"));
    DomGlobal.document
        .getElementById("edit-delete")
        .addEventListener(CLICK_EVENT, event -> deleteSelected());
    DomGlobal.document
        .getElementById("edit-clear")
        .addEventListener(CLICK_EVENT, event -> clearFeatures());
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
    String viewCode = scene == PROJECTION ? projectionCode : MERCATOR;
    Projection projection = Projection.get(viewCode);
    ViewOptions viewOptions = OLFactory.createOptions();
    viewOptions.setProjection(projection);
    viewOptions.setCenter(centerFor(projection));
    viewOptions.setZoom(12);

    MapOptions mapOptions = OLFactory.createOptions();
    mapOptions.setTarget("map");
    View view = new View(viewOptions);
    if (scene == PROJECTION) view.setRotation(rotation);
    mapOptions.setView(view);

    Map current = new Map(mapOptions);
    map = current;
    if (scene == RASTER) {
      addRaster(current);
    } else if (scene == STYLE) {
      addMapboxStyle(current);
    } else if (scene == RENDERER) {
      addMapLibreRenderer(current);
    } else if (scene == VECTOR) {
      addVectorGeoJson(current);
    } else if (scene == PROJECTION) {
      addProjectionScene(current, projection);
    } else {
      addEditScene(current);
    }
    bindMapEvents(current);
    addScaleLine(current);
    sceneButtons();
    zoomLabel();
    sceneHeadings();
    toolVisibility();
    projectionButtons();
    editButtons();
    status(sceneStatus());
  }

  private static Coordinate centerFor(Projection projection) {
    if (WGS84.equals(projection.getCode())) {
      return OLFactory.createCoordinate(-0.1276, 51.5072);
    }
    return Projection.fromLonLat(OLFactory.createCoordinate(-0.1276, 51.5072));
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

  private static void addProjectionScene(Map current, Projection projection) {
    TileWmsParams params = new TileWmsParams();
    params.setLayers("OSM-WMS");
    params.setVersion("1.3.0");
    Js.<JsPropertyMap<String>>cast(params).set("FORMAT", "image/png");
    TileWmsOptions wmsOptions = OLFactory.createOptions();
    wmsOptions.setUrl("https://ows.terrestris.de/osm/service");
    wmsOptions.setParams(params);
    wmsOptions.setProjection(projection);
    current.addLayer(new Tile(OLFactory.createLayerOptionsWithSource(new TileWms(wmsOptions))));

    GeoJsonOptions geoJsonOptions = OLFactory.createOptions();
    geoJsonOptions.setFeatureProjection(projection);
    VectorOptions sourceOptions = OLFactory.createOptions();
    sourceOptions.setUrl(VECTOR_URL);
    sourceOptions.setFormat(new GeoJson(geoJsonOptions));
    ol.source.Vector source = new ol.source.Vector(sourceOptions);

    VectorLayerOptions layerOptions = OLFactory.createOptions();
    layerOptions.setSource(source);
    layerOptions.setStyle(vectorStyle());
    ol.layer.Vector layer = new ol.layer.Vector(layerOptions);
    current.addLayer(layer);

    source.once(
        "featuresloadend",
        (EventListener<ol.events.Event>)
            event -> {
              if (map != current) return;
              DomGlobal.document.body.setAttribute(
                  "data-projection-features", String.valueOf(source.getFeatures().length));
              status(
                  "Ready · "
                      + projection.getCode()
                      + " ("
                      + source.getFeatures().length
                      + " features)");
            });
    source.once(
        "featuresloaderror",
        (EventListener<ol.events.Event>)
            event -> {
              if (map == current) loadFailed("Could not load " + VECTOR_URL);
            });

    current.addControl(new ZoomSlider());
    ol.Collection<ol.layer.Layer> overviewLayers = OLFactory.createCollection();
    overviewLayers.push(layer);
    OverviewMapOptions overviewOptions = OLFactory.createOptions();
    overviewOptions.setCollapsed(true);
    overviewOptions.setLayers(overviewLayers);
    current.addControl(new OverviewMap(overviewOptions));

    DomGlobal.document.body.setAttribute("data-projection", projection.getCode());
    DomGlobal.document.body.setAttribute("data-rotation", String.valueOf(rotation));
  }

  private static void addEditScene(Map current) {
    current.addLayer(new Tile(OLFactory.createLayerOptionsWithSource(new Osm())));

    GeoJsonOptions geoJsonOptions = OLFactory.createOptions();
    geoJsonOptions.setFeatureProjection(Projection.get(MERCATOR));
    VectorOptions sourceOptions = OLFactory.createOptions();
    sourceOptions.setUrl(VECTOR_URL);
    sourceOptions.setFormat(new GeoJson(geoJsonOptions));
    editSource = new ol.source.Vector(sourceOptions);

    VectorLayerOptions layerOptions = OLFactory.createOptions();
    layerOptions.setSource(editSource);
    layerOptions.setStyle(vectorStyle());
    current.addLayer(new ol.layer.Vector(layerOptions));

    SelectOptions selectOptions = OLFactory.createOptions();
    selectOptions.setMulti(true);
    editSelect = new Select(selectOptions);
    current.addInteraction(editSelect);
    editSelect.addSelectChangedListener(
        event -> {
          if (editSelect == null) return;
          int selected = editSelect.getFeatures().getLength();
          DomGlobal.document.body.setAttribute("data-edit-selected", String.valueOf(selected));
          status("Selected " + selected + " feature(s)");
        });

    SnapOptions snapOptions = OLFactory.createOptions();
    snapOptions.setSource(editSource);
    editSnap = new Snap(snapOptions);
    current.addInteraction(editSnap);

    editSource.once(
        "featuresloadend",
        (EventListener<ol.events.Event>)
            event -> {
              if (map != current) return;
              updateEditCount();
              status("Ready · edit (" + editSource.getFeatures().length + " features)");
            });
    editSource.once(
        "featuresloaderror",
        (EventListener<ol.events.Event>)
            event -> {
              if (map == current) loadFailed("Could not load " + VECTOR_URL);
            });

    setEditMode("select");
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
              if (scene == EDIT) {
                DomGlobal.setTimeout(ignored -> updateEditSelection(), 0);
              }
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

  private static void setProjection(String code) {
    projectionCode = code;
    rotation = 0;
    scene = PROJECTION;
    showScene();
  }

  private static void toggleRotation() {
    if (map == null || scene != PROJECTION) return;
    rotation = Math.abs(rotation) < 1e-9 ? Math.toRadians(30) : 0;
    map.getView().setRotation(rotation);
    DomGlobal.document.body.setAttribute("data-rotation", String.valueOf(rotation));
    projectionButtons();
    status("Rotation " + Math.round(Math.toDegrees(rotation)) + "°");
  }

  private static void setEditMode(String mode) {
    if (map == null || editSource == null) return;
    if (editDraw != null) {
      map.removeInteraction(editDraw);
      editDraw = null;
    }
    if (editModify != null) {
      map.removeInteraction(editModify);
      editModify = null;
    }
    editMode = mode;
    if ("modify".equals(mode)) {
      ModifyOptions options = OLFactory.createOptions();
      options.setSource(editSource);
      editModify = new Modify(options);
      map.addInteraction(editModify);
      status("Modify · drag a vertex");
    } else if ("select".equals(mode)) {
      status("Select · click a feature");
    } else {
      DrawOptions options = OLFactory.createOptions();
      options.setType(mode);
      editDraw = new Draw(options);
      editDraw.on(
          "drawend",
          (EventListener<Draw.Event>)
              event -> {
                editSource.addFeature(event.getFeature());
                updateEditCount();
                status("Added a " + mode + " feature");
              });
      map.addInteraction(editDraw);
      status("Draw " + mode + " · click the map");
    }
    DomGlobal.document.body.setAttribute("data-edit-mode", mode);
    editButtons();
  }

  private static void deleteSelected() {
    if (editSource == null || editSelect == null) return;
    Feature[] selected = editSelect.getFeatures().getArray();
    for (Feature feature : selected) editSource.removeFeature(feature);
    editSelect.getFeatures().clear();
    updateEditCount();
    DomGlobal.document.body.setAttribute("data-edit-selected", "0");
    status("Deleted " + selected.length + " feature(s)");
  }

  private static void clearFeatures() {
    if (editSource == null) return;
    editSource.clear(false);
    if (editSelect != null) editSelect.getFeatures().clear();
    updateEditCount();
    status("Cleared all features");
  }

  private static void updateEditSelection() {
    if (editSelect == null) return;
    int selected = editSelect.getFeatures().getLength();
    DomGlobal.document.body.setAttribute("data-edit-selected", String.valueOf(selected));
    if (selected > 0) status("Selected " + selected + " feature(s)");
  }

  private static void updateEditCount() {
    int count = editSource == null ? 0 : editSource.getFeatures().length;
    DomGlobal.document.body.setAttribute("data-edit-count", String.valueOf(count));
    var element = DomGlobal.document.getElementById("edit-status");
    if (element != null) element.textContent = count + (count == 1 ? " feature" : " features");
  }

  private static void editButtons() {
    setPressed("edit-select", "select".equals(editMode));
    setPressed("edit-modify", "modify".equals(editMode));
    setPressed("draw-point", "Point".equals(editMode));
    setPressed("draw-line", "LineString".equals(editMode));
    setPressed("draw-polygon", "Polygon".equals(editMode));
  }

  private static void projectionButtons() {
    setPressed("proj-3857", MERCATOR.equals(projectionCode));
    setPressed("proj-4326", WGS84.equals(projectionCode));
    setPressed("rotate", Math.abs(rotation) > 1e-9);
    var element = DomGlobal.document.getElementById("projection-status");
    if (element != null) {
      element.textContent = projectionCode + " · " + Math.round(Math.toDegrees(rotation)) + "°";
    }
  }

  private static void setPressed(String id, boolean pressed) {
    var element = DomGlobal.document.getElementById(id);
    if (element != null) element.setAttribute(ARIA_PRESSED, String.valueOf(pressed));
  }

  private static void toolVisibility() {
    setHidden("projection-tools", scene != PROJECTION);
    setHidden("edit-tools", scene != EDIT);
  }

  private static void setHidden(String id, boolean hidden) {
    var element = DomGlobal.document.getElementById(id);
    if (element == null) return;
    if (hidden) element.setAttribute("hidden", "");
    else element.removeAttribute("hidden");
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
    editSource = null;
    editSelect = null;
    editModify = null;
    editDraw = null;
    editSnap = null;
    editMode = "select";
    elemental2.dom.Element container = DomGlobal.document.getElementById("map");
    container.innerHTML = "";
    DomGlobal.document.body.removeAttribute("data-maplibre-layer");
    DomGlobal.document.body.removeAttribute("data-maplibre-style-loaded");
    DomGlobal.document.body.removeAttribute("data-maplibre-zoom");
    DomGlobal.document.body.removeAttribute("data-maplibre-center");
    DomGlobal.document.body.removeAttribute("data-vector-features");
    DomGlobal.document.body.removeAttribute("data-projection");
    DomGlobal.document.body.removeAttribute("data-projection-features");
    DomGlobal.document.body.removeAttribute("data-rotation");
    DomGlobal.document.body.removeAttribute("data-edit-count");
    DomGlobal.document.body.removeAttribute("data-edit-selected");
    DomGlobal.document.body.removeAttribute("data-edit-mode");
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
    View view = map.getView();
    view.setCenter(centerFor(view.getProjection()));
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
    if (scene == PROJECTION) return "Loading projection…";
    if (scene == EDIT) return "Loading editable GeoJSON…";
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
