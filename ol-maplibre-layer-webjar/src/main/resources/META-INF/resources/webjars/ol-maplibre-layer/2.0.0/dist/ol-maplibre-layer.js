(function (global, factory) {
    typeof exports === 'object' && typeof module !== 'undefined' ? factory(exports, require('maplibre-gl'), require('ol/layer/Layer.js'), require('ol/events/Event.js'), require('ol/Observable.js'), require('ol/source.js'), require('ol/math.js'), require('ol/proj.js'), require('ol/renderer/Layer.js'), require('ol/format/GeoJSON.js'), require('ol/geom.js')) :
    typeof define === 'function' && define.amd ? define(['exports', 'maplibre-gl', 'ol/layer/Layer.js', 'ol/events/Event.js', 'ol/Observable.js', 'ol/source.js', 'ol/math.js', 'ol/proj.js', 'ol/renderer/Layer.js', 'ol/format/GeoJSON.js', 'ol/geom.js'], factory) :
    (global = typeof globalThis !== 'undefined' ? globalThis : global || self, factory(global.olml = {}, global.maplibregl, global.ol.layer.Layer, global.ol.events.Event, global.ol.Observable, global.ol.source, global.ol.math, global.ol.proj, global.ol.renderer.Layer, global.ol.format.GeoJSON, global.ol.geom));
})(this, (function (exports, maplibreGl, Layer, BaseEvent, Observable_js, source_js, math_js, proj_js, LayerRenderer, GeoJSON, geom_js) { 'use strict';

    const VECTOR_TILE_FEATURE_PROPERTY = 'vectorTileFeature';
    const formats = {
        'EPSG:3857': new GeoJSON({
            featureProjection: 'EPSG:3857',
        }),
    };
    /**
     * This class is a renderer for MapLibre Layer to be able to use the native ol
     * functionalities like map.getFeaturesAtPixel or map.hasFeatureAtPixel.
     */
    class MapLibreLayerRenderer extends LayerRenderer {
        translateZoom;
        constructor(layer, translateZoom) {
            super(layer);
            this.translateZoom = translateZoom;
        }
        getFeaturesAtCoordinate(coordinate, hitTolerance = 5) {
            const pixels = this.getMapLibrePixels(coordinate, hitTolerance);
            if (!pixels) {
                return [];
            }
            const queryRenderedFeaturesOptions = this.getLayer().get('queryRenderedFeaturesOptions') || {};
            // At this point we get GeoJSON MapLibre feature, we transform it to an OpenLayers
            // feature to be consistent with other layers.
            const features = this.getLayer()
                .mapLibreMap?.queryRenderedFeatures(pixels, queryRenderedFeaturesOptions)
                .map((feature) => {
                return this.toOlFeature(feature);
            });
            return features || [];
        }
        prepareFrame() {
            return true;
        }
        renderFrame(frameState) {
            const layer = this.getLayer();
            const { mapLibreMap } = layer;
            const map = layer.getMapInternal();
            if (!layer || !map || !mapLibreMap) {
                return null;
            }
            const mapLibreCanvas = mapLibreMap.getCanvas();
            const { viewState } = frameState;
            // adjust view parameters in MapLibre
            mapLibreMap.jumpTo({
                center: proj_js.toLonLat(viewState.center, viewState.projection),
                zoom: (this.translateZoom ? this.translateZoom(viewState.zoom) : viewState.zoom) - 1,
                bearing: math_js.toDegrees(-viewState.rotation),
            });
            const opacity = layer.getOpacity().toString();
            if (mapLibreCanvas && opacity !== mapLibreCanvas.style.opacity) {
                mapLibreCanvas.style.opacity = opacity;
            }
            if (!mapLibreCanvas.isConnected) {
                // The canvas is not connected to the DOM, request a map rendering at the next animation frame
                // to set the canvas size.
                map.render();
            }
            else if (!sameSize(mapLibreCanvas, frameState)) {
                mapLibreMap.resize();
            }
            mapLibreMap.redraw();
            return mapLibreMap.getContainer();
        }
        getFeatures(pixel) {
            const coordinate = this.getLayer()
                .getMapInternal()
                ?.getCoordinateFromPixel(pixel);
            return Promise.resolve(this.getFeaturesAtCoordinate(coordinate));
        }
        forEachFeatureAtCoordinate(coordinate, _frameState, hitTolerance, callback) {
            const features = this.getFeaturesAtCoordinate(coordinate, hitTolerance);
            let result;
            for (const feature of features) {
                const geometry = feature.getGeometry();
                if (geometry instanceof geom_js.SimpleGeometry) {
                    result = callback(feature, this.getLayer(), geometry);
                    if (result) {
                        return result;
                    }
                }
            }
            return result;
        }
        getMapLibrePixels(coordinate, hitTolerance) {
            if (!coordinate) {
                return undefined;
            }
            const pixel = this.getLayer().mapLibreMap?.project(proj_js.toLonLat(coordinate));
            if (pixel?.x === undefined || pixel?.y === undefined) {
                return undefined;
            }
            let pixels = [
                pixel.x,
                pixel.y,
            ];
            if (hitTolerance) {
                const [x, y] = pixels;
                pixels = [
                    [x - hitTolerance, y - hitTolerance],
                    [x + hitTolerance, y + hitTolerance],
                ];
            }
            return pixels;
        }
        toOlFeature(feature) {
            const layer = this.getLayer();
            const map = layer.getMapInternal();
            const projection = map?.getView()?.getProjection()?.getCode() || 'EPSG:3857';
            if (!formats[projection]) {
                formats[projection] = new GeoJSON({
                    featureProjection: projection,
                });
            }
            const olFeature = formats[projection].readFeature(feature);
            if (olFeature) {
                // We save the original MapLibre feature to avoid losing information
                // potentially needed for others functionalities like highlighting
                // (id, layer id, source, sourceLayer ...)
                olFeature.set(VECTOR_TILE_FEATURE_PROPERTY, feature, true);
            }
            return olFeature;
        }
    }
    function sameSize(canvas, frameState) {
        return (canvas.width === Math.floor(frameState.size[0] * frameState.pixelRatio) &&
            canvas.height === Math.floor(frameState.size[1] * frameState.pixelRatio));
    }

    /**
     * Return the copyright a MapLibre map.
     * @param map A MapLibre map
     */
    const getMapLibreAttributions = (map) => {
        if (!map) {
            return [];
        }
        const { style } = map;
        if (!style) {
            return [];
        }
        const { tileManagers } = style;
        let copyrights = [];
        Object.values(tileManagers).forEach((value) => {
            if (value.used) {
                const { attribution } = value.getSource();
                if (attribution) {
                    copyrights = copyrights.concat(attribution.replace(/&copy;/g, '©').split(/(<a.*?<\/a>)/));
                }
            }
        });
        return removeDuplicate(copyrights);
    };
    /**
     * This function remove duplicates lower case string value of an array.
     * It removes also null, undefined- or non-string values.
     *
     * @param {array} array Array of values.
     */
    const removeDuplicate = (array) => {
        const arrWithoutEmptyValues = array.filter((val) => val !== undefined && val !== null && val.trim && val.trim());
        const lowerCasesValues = arrWithoutEmptyValues.map((str) => str.toLowerCase());
        // Use of Set removes duplicates
        const uniqueLowerCaseValues = [...new Set(lowerCasesValues)];
        return uniqueLowerCaseValues.map((uniqueStr) => arrWithoutEmptyValues.find((str) => str.toLowerCase() === uniqueStr));
    };

    class MapLibreLayer extends Layer {
        mapLibreMap;
        loaded = false;
        olListenersKeys = [];
        constructor(options) {
            super({
                source: new source_js.Source({
                    attributions: () => {
                        return getMapLibreAttributions(this.mapLibreMap);
                    },
                }),
                ...options,
            });
        }
        disposeInternal() {
            Observable_js.unByKey(this.olListenersKeys);
            this.loaded = false;
            if (this.mapLibreMap) {
                // Some asynchronous repaints are triggered even if the MapLibreMap has been removed,
                // to avoid display of errors we set an empty function.
                this.mapLibreMap.triggerRepaint = () => { };
                this.mapLibreMap.remove();
            }
            super.disposeInternal();
        }
        setMapInternal(map) {
            super.setMapInternal(map);
            if (map) {
                this.loadMapLibreMap();
            }
            else {
                this.dispose();
            }
        }
        loadMapLibreMap() {
            this.loaded = false;
            const map = this.getMapInternal();
            if (map) {
                this.olListenersKeys.push(map.on('change:target', this.loadMapLibreMap.bind(this)));
            }
            if (!map?.getTargetElement()) {
                return;
            }
            if (!this.getVisible()) {
                // On next change of visibility we load the map
                this.olListenersKeys.push(this.once('change:visible', this.loadMapLibreMap.bind(this)));
                return;
            }
            const container = document.createElement('div');
            container.style.position = 'absolute';
            container.style.width = '100%';
            container.style.height = '100%';
            const mapLibreOptions = this.get('mapLibreOptions');
            this.mapLibreMap = new maplibreGl.Map(Object.assign({}, mapLibreOptions, {
                container: container,
                attributionControl: false,
                interactive: false,
                trackResize: false,
            }));
            this.mapLibreMap.on('sourcedata', () => {
                this.getSource()?.refresh(); // Refresh attribution
            });
            this.mapLibreMap.once('load', () => {
                this.loaded = true;
                this.dispatchEvent(new BaseEvent('load'));
            });
        }
        createRenderer() {
            const translateZoom = this.get('translateZoom');
            return new MapLibreLayerRenderer(this, translateZoom);
        }
    }

    exports.MapLibreLayer = MapLibreLayer;
    exports.MapLibreLayerRenderer = MapLibreLayerRenderer;
    exports.getMapLibreAttributions = getMapLibreAttributions;

}));
