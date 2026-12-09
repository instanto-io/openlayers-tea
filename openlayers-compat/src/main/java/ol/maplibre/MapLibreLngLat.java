package ol.maplibre;

import org.teavm.jso.JSClass;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;

/** A MapLibre {@code LngLat} value returned by {@link MapLibreMap#getCenter()}. */
@JSClass(name = "globalThis.maplibregl.LngLat")
public class MapLibreLngLat implements JSObject {

  @JSProperty
  public native double getLng();

  @JSProperty
  public native double getLat();
}
