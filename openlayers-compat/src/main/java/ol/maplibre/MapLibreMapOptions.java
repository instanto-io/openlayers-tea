package ol.maplibre;

import ol.Coordinate;
import ol.Options;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;

/**
 * The subset of MapLibre GL map options that the renderer layer commonly needs.
 *
 * <p>Values are plain JavaScript properties. In particular, {@code style} must be a Java {@code
 * String} so TeaVM emits a JavaScript string rather than a Java string wrapper.
 */
@JSClass(name = "globalThis.Object")
public class MapLibreMapOptions implements Options, JSObject {

  /** A style URL or inline style JSON string. */
  @JSProperty
  public native void setStyle(String style);

  /** Initial center as {@code [longitude, latitude]}; the OpenLayers view takes over afterwards. */
  @JSProperty
  public native void setCenter(Coordinate center);

  /** Initial zoom; the OpenLayers view takes over afterwards. */
  @JSProperty
  public native void setZoom(double zoom);

  @JSProperty
  public native void setMinZoom(double zoom);

  @JSProperty
  public native void setMaxZoom(double zoom);

  /**
   * MapLibre attribution is disabled by the renderer layer, which registers an OpenLayers
   * attribution source instead.
   */
  @JSProperty
  public native void setAttributionControl(boolean enabled);

  /** MapLibre interaction is disabled by the renderer layer. */
  @JSProperty
  public native void setInteractive(boolean interactive);
}
