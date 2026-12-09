package ol.maplibre;

import org.teavm.jso.JSClass;
import org.teavm.jso.JSMethod;
import org.teavm.jso.JSObject;

/**
 * A small view of the {@code maplibregl.Map} that backs a {@link MapLibreLayer}.
 *
 * <p>This is not a complete MapLibre binding. It exposes the lifecycle and style calls needed to
 * verify or replace a renderer style. Obtain it from {@link MapLibreLayer#getMapLibreMap()}.
 */
@JSClass(name = "globalThis.maplibregl.Map")
public class MapLibreMap implements JSObject {

  /** Whether all currently requested tiles and style resources have finished loading. */
  @JSMethod
  public native boolean loaded();

  /** Whether the current style has finished loading. */
  @JSMethod
  public native boolean isStyleLoaded();

  /** Returns the parsed style document. */
  @JSMethod
  public native JSObject getStyle();

  /** Replaces the style with a style URL or inline style JSON string. */
  @JSMethod
  public native void setStyle(String style);

  @JSMethod
  public native double getZoom();

  @JSMethod
  public native MapLibreLngLat getCenter();

  /** Recomputes the canvas size after the container changes. */
  @JSMethod
  public native void resize();

  /** Releases WebGL and DOM resources held by the MapLibre map. */
  @JSMethod
  public native void remove();
}
