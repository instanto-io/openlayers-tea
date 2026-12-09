package ol.mapboxstyle;

import elemental2.promise.Promise;
import jsinterop.annotations.JsMethod;
import ol.Map;

/**
 * Java facade for the {@code olms} global exposed by <a
 * href="https://github.com/openlayers/ol-mapbox-style">ol-mapbox-style</a>.
 *
 * <p>Load the {@code olms.js} bundle after OpenLayers; see {@code OpenLayersResources}.
 */
public final class OpenLayersMapboxStyle {
  private OpenLayersMapboxStyle() {}

  /**
   * Applies a Mapbox/MapLibre style URL to a map, replacing its layers.
   *
   * @return a promise that resolves with the map once the style has been applied
   */
  @JsMethod(namespace = "olms")
  public static native Promise<Map> apply(Map map, String style);

  /** Applies a Mapbox/MapLibre style URL to a map with ol-mapbox-style options. */
  @JsMethod(namespace = "olms")
  public static native Promise<Map> apply(Map map, String style, Object options);

  /** Applies a Mapbox/MapLibre style URL to a vector tile layer. */
  @JsMethod(namespace = "olms")
  public static native void applyStyle(Object layer, String style);

  /** Applies a Mapbox/MapLibre style background to a layer or map. */
  @JsMethod(namespace = "olms")
  public static native void applyBackground(Object target, String style);
}
