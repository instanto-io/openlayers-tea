package ol.utils;

import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLLinkElement;
import elemental2.dom.HTMLScriptElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;
import jsinterop.base.Js;

/**
 * Loads the bundled OpenLayers runtime, and optionally the ol-mapbox-style, MapLibre GL and
 * ol-maplibre-layer runtimes, once per asset URL.
 *
 * <p>The default paths match the layout produced when the npm WebJars, and the vendored
 * ol-maplibre-layer bundle, are unpacked under a host page's {@code webjars/} directory.
 */
public final class OpenLayersResources {
  /** Relative to the host page; servlet WebJar hosting and static copies use the same layout. */
  public static final String DEFAULT_BASE_URL = "webjars/ol/10.8.0/";

  public static final String DEFAULT_MAPBOX_STYLE_BASE_URL = "webjars/ol-mapbox-style/13.4.2/dist/";

  public static final String DEFAULT_MAPLIBRE_BASE_URL = "webjars/maplibre-gl/5.16.0/dist/";

  public static final String DEFAULT_MAPLIBRE_LAYER_BASE_URL =
      "webjars/ol-maplibre-layer/2.0.0/dist/";

  private static final java.util.Map<String, Load> LOADS = new HashMap<>();

  private OpenLayersResources() {}

  /** Calls {@code ready} once OpenLayers JavaScript and CSS are loaded, or {@code error}. */
  public static void whenReady(Runnable ready, Consumer<String> error) {
    whenReady(DEFAULT_BASE_URL, ready, error);
  }

  /** Uses an OpenLayers package directory containing ol.css and dist/ol.js. */
  public static void whenReady(String baseUrl, Runnable ready, Consumer<String> error) {
    String base = directory(baseUrl);
    loadStyle(base + "ol.css", () -> loadScript(base + "dist/ol.js", "ol", ready, error), error);
  }

  /**
   * Calls {@code ready} once OpenLayers, MapLibre GL and ol-mapbox-style are loaded, or {@code
   * error}. Loading ol-mapbox-style requires OpenLayers because its bundle reads the {@code ol}
   * global when it starts.
   */
  public static void whenMapboxStyleReady(Runnable ready, Consumer<String> error) {
    whenMapboxStyleReady(
        DEFAULT_BASE_URL, DEFAULT_MAPLIBRE_BASE_URL, DEFAULT_MAPBOX_STYLE_BASE_URL, ready, error);
  }

  /** Uses asset directories containing OpenLayers, MapLibre GL and ol-mapbox-style bundles. */
  public static void whenMapboxStyleReady(
      String openLayersBaseUrl,
      String mapLibreBaseUrl,
      String mapboxStyleBaseUrl,
      Runnable ready,
      Consumer<String> error) {
    String mapLibre = directory(mapLibreBaseUrl);
    String mapboxStyle = directory(mapboxStyleBaseUrl);
    whenReady(
        openLayersBaseUrl,
        () ->
            loadStyle(
                mapLibre + "maplibre-gl.css",
                () ->
                    loadScript(
                        mapLibre + "maplibre-gl.js",
                        "maplibregl",
                        () -> loadScript(mapboxStyle + "olms.js", "olms", ready, error),
                        error),
                error),
        error);
  }

  /**
   * Calls {@code ready} once OpenLayers, MapLibre GL and ol-maplibre-layer are loaded, or {@code
   * error}. Use this instead of {@link #whenMapboxStyleReady} when rendering a MapLibre style
   * through {@link ol.maplibre.MapLibreLayer}; ol-mapbox-style is not required.
   */
  public static void whenMapLibreLayerReady(Runnable ready, Consumer<String> error) {
    whenMapLibreLayerReady(
        DEFAULT_BASE_URL, DEFAULT_MAPLIBRE_BASE_URL, DEFAULT_MAPLIBRE_LAYER_BASE_URL, ready, error);
  }

  /** Uses asset directories containing OpenLayers, MapLibre GL and ol-maplibre-layer bundles. */
  public static void whenMapLibreLayerReady(
      String openLayersBaseUrl,
      String mapLibreBaseUrl,
      String mapLibreLayerBaseUrl,
      Runnable ready,
      Consumer<String> error) {
    String mapLibre = directory(mapLibreBaseUrl);
    String mapLibreLayer = directory(mapLibreLayerBaseUrl);
    whenReady(
        openLayersBaseUrl,
        () ->
            loadStyle(
                mapLibre + "maplibre-gl.css",
                () ->
                    loadScript(
                        mapLibre + "maplibre-gl.js",
                        "maplibregl",
                        () ->
                            loadScript(
                                mapLibreLayer + "ol-maplibre-layer.js", "olml", ready, error),
                        error),
                error),
        error);
  }

  private static String directory(String baseUrl) {
    if (baseUrl == null || baseUrl.isEmpty()) {
      throw new IllegalArgumentException("An asset directory is required");
    }
    return baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
  }

  private static void loadScript(
      String url, String global, Runnable ready, Consumer<String> error) {
    load(url, true, global, ready, error);
  }

  private static void loadStyle(String url, Runnable ready, Consumer<String> error) {
    load(url, false, null, ready, error);
  }

  private static void load(
      String url, boolean script, String global, Runnable ready, Consumer<String> error) {
    if (ready == null || error == null) {
      throw new IllegalArgumentException("Both callbacks are required");
    }
    Load load = LOADS.get(url);
    if (load == null) {
      load = new Load(url, script, global);
      LOADS.put(url, load);
      load.callbacks.add(new Callback(ready, error));
      load.start();
    } else if (load.ready) {
      ready.run();
    } else if (load.failed) {
      error.accept(load.error);
    } else {
      load.callbacks.add(new Callback(ready, error));
    }
  }

  private static final class Callback {
    final Runnable ready;
    final Consumer<String> error;

    Callback(Runnable ready, Consumer<String> error) {
      this.ready = ready;
      this.error = error;
    }
  }

  private static final class Load {
    final String url;
    final boolean script;
    final String global;
    final List<Callback> callbacks = new ArrayList<>();
    HTMLLinkElement style;
    HTMLScriptElement scriptElement;
    boolean ready;
    boolean failed;
    String error;
    double timeout;

    Load(String url, boolean script, String global) {
      this.url = url;
      this.script = script;
      this.global = global;
    }

    void start() {
      timeout =
          DomGlobal.setTimeout(ignored -> fail("Timed out loading OpenLayers asset " + url), 20000);
      if (script && global != null && Js.global().get(global) != null) {
        complete();
        return;
      }
      if (script) {
        scriptElement = (HTMLScriptElement) DomGlobal.document.createElement("script");
        scriptElement.src = url;
        scriptElement.addEventListener(
            "load",
            event -> {
              if (global != null && Js.global().get(global) == null)
                fail("Script did not define " + global + ": " + url);
              else complete();
            });
        scriptElement.addEventListener("error", event -> fail("Could not load " + url));
        DomGlobal.document.head.appendChild(scriptElement);
      } else {
        style = (HTMLLinkElement) DomGlobal.document.createElement("link");
        style.rel = "stylesheet";
        style.href = url;
        style.addEventListener("load", event -> complete());
        style.addEventListener("error", event -> fail("Could not load " + url));
        DomGlobal.document.head.appendChild(style);
      }
    }

    void complete() {
      if (failed || ready) return;
      ready = true;
      DomGlobal.clearTimeout(timeout);
      List<Callback> pending = new ArrayList<>(callbacks);
      callbacks.clear();
      for (Callback callback : pending) callback.ready.run();
    }

    void fail(String message) {
      if (failed || ready) return;
      failed = true;
      error = message;
      DomGlobal.clearTimeout(timeout);
      if (style != null) style.remove();
      if (scriptElement != null) scriptElement.remove();
      LOADS.remove(url);
      List<Callback> pending = new ArrayList<>(callbacks);
      callbacks.clear();
      for (Callback callback : pending) callback.error.accept(message);
    }
  }
}
