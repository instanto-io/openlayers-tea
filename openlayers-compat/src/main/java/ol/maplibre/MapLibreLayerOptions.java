package ol.maplibre;

import ol.layer.LayerOptions;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;

/**
 * Options for {@link MapLibreLayer}.
 *
 * <p>{@code mapLibreOptions} is passed to the {@code maplibregl.Map} constructor. The layer adds
 * its own container, disables MapLibre interaction and attribution, and drives the view from
 * OpenLayers.
 */
@JSClass(name = "globalThis.Object")
public class MapLibreLayerOptions extends LayerOptions implements JSObject {

  @JSProperty
  public native void setMapLibreOptions(MapLibreMapOptions options);
}
