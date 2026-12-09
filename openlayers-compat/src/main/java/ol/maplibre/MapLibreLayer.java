package ol.maplibre;

import ol.layer.Layer;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSMethod;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;

/**
 * An OpenLayers layer that renders a Mapbox/MapLibre style with MapLibre GL.
 *
 * <p>This binds {@code olml.MapLibreLayer} from <a
 * href="https://github.com/geoblocks/ol-maplibre-layer">@geoblocks/ol-maplibre-layer</a>. The layer
 * owns a MapLibre map whose center and zoom follow the OpenLayers view. MapLibre interaction and
 * attribution remain disabled; OpenLayers keeps interaction ownership and controls the view.
 *
 * <p>Load {@code ol-maplibre-layer.js} after OpenLayers and MapLibre GL; see {@link
 * ol.utils.OpenLayersResources#whenMapLibreLayerReady}.
 */
@JSClass(name = "globalThis.olml.MapLibreLayer")
public class MapLibreLayer extends Layer implements JSObject {

  public MapLibreLayer(MapLibreLayerOptions options) {}

  /** Whether the underlying MapLibre map has fired its {@code load} event. */
  @JSProperty
  public native boolean isLoaded();

  /**
   * Returns the underlying MapLibre map, or {@code null} before the layer is attached to a visible
   * map.
   */
  @JSProperty
  public native MapLibreMap getMapLibreMap();

  /** Releases MapLibre listeners and removes the underlying MapLibre map. */
  @JSMethod
  public native void disposeInternal();
}
