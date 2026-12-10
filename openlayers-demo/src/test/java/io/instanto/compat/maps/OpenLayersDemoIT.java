package io.instanto.compat.maps;

import static org.junit.Assert.*;

import com.microsoft.playwright.*;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.Test;

public class OpenLayersDemoIT {
  @Test
  public void rendersOpenLayersAndMapboxStyles() throws Exception {
    Path site = Path.of("target/site").toAbsolutePath().normalize();
    assertEquals(
        Files.readString(Path.of("../LICENSE")),
        Files.readString(site.resolve("legal/project/LICENSE")));
    assertEquals(
        Files.readString(Path.of("../NOTICE")),
        Files.readString(site.resolve("legal/project/NOTICE")));
    assertTrue(Files.isRegularFile(site.resolve("legal/openlayers-compat/upstream.json")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/ol-maplibre-layer/2.0.0/manifest.json")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/ol/10.8.0/LICENSE.md")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/ol-mapbox-style/13.4.2/LICENSE")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/maplibre-gl/5.16.0/LICENSE.txt")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/ol-maplibre-layer/2.0.0/LICENSE")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/ol-maplibre-layer/2.0.0/package.json")));
    assertTrue(Files.isRegularFile(site.resolve("webjars/ol-maplibre-layer/2.0.0/lib/index.js")));
    assertTrue(
        Files.isRegularFile(
            site.resolve("webjars/ol-maplibre-layer/2.0.0/dist/ol-maplibre-layer.js")));
    assertTrue(Files.isRegularFile(site.resolve("data/london.geojson")));

    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    ExecutorService executor =
        Executors.newCachedThreadPool(
            task -> {
              Thread thread = new Thread(task, "demo-site");
              thread.setDaemon(true);
              return thread;
            });
    server.setExecutor(executor);
    server.createContext(
        "/",
        exchange -> {
          String request = exchange.getRequestURI().getPath();
          Path file =
              site.resolve(request.equals("/") ? "index.html" : request.substring(1)).normalize();
          if (Files.isDirectory(file)) file = file.resolve("index.html");
          if (!file.startsWith(site) || !Files.isRegularFile(file)) {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
            return;
          }
          byte[] bytes = Files.readAllBytes(file);
          exchange.getResponseHeaders().set("Content-Type", contentType(file));
          exchange.sendResponseHeaders(200, bytes.length);
          try (var output = exchange.getResponseBody()) {
            output.write(bytes);
          }
        });
    server.start();
    try (var playwright = Playwright.create();
        var browser = playwright.chromium().launch()) {
      var page = browser.newPage(new Browser.NewPageOptions().setViewportSize(1100, 850));
      List<String> errors = new ArrayList<>();
      java.util.concurrent.atomic.AtomicInteger tiles =
          new java.util.concurrent.atomic.AtomicInteger();
      java.util.concurrent.atomic.AtomicInteger wms =
          new java.util.concurrent.atomic.AtomicInteger();
      java.util.concurrent.atomic.AtomicInteger vectorTiles =
          new java.util.concurrent.atomic.AtomicInteger();
      page.onPageError(
          error -> {
            errors.add(error);
            System.out.println("Browser error: " + error);
          });
      page.onConsoleMessage(message -> System.out.println("Browser: " + message.text()));
      byte[] tile = testTile();
      byte[] vectorTile;
      try (var input = OpenLayersDemoIT.class.getResourceAsStream("/vector-demo.pbf")) {
        assertNotNull("Missing vector tile fixture", input);
        vectorTile = input.readAllBytes();
      }
      page.route(
          "https://tile.openstreetmap.org/**",
          route -> {
            tiles.incrementAndGet();
            route.fulfill(
                new Route.FulfillOptions()
                    .setContentType("image/png")
                    .setHeaders(
                        Map.of("Access-Control-Allow-Origin", "*", "Cache-Control", "no-store"))
                    .setBodyBytes(tile));
          });
      page.route(
          "https://ows.terrestris.de/**",
          route -> {
            wms.incrementAndGet();
            route.fulfill(
                new Route.FulfillOptions().setContentType("image/png").setBodyBytes(tile));
          });
      page.route(
          "https://tiles.openfreemap.org/**",
          route -> {
            String url = route.request().url();
            if (url.endsWith("/planet") || url.endsWith("/planet/")) {
              route.fulfill(
                  new Route.FulfillOptions()
                      .setContentType("application/json")
                      .setHeaders(Map.of("Access-Control-Allow-Origin", "*"))
                      .setBody(
                          "{\"tilejson\":\"3.0.0\",\"tiles\":[\"https://tiles.openfreemap.org/planet/test/{z}/{x}/{y}.pbf\"],\"minzoom\":0,\"maxzoom\":6}"));
            } else {
              vectorTiles.incrementAndGet();
              route.fulfill(
                  new Route.FulfillOptions()
                      .setContentType("application/x-protobuf")
                      .setHeaders(Map.of("Access-Control-Allow-Origin", "*"))
                      .setBodyBytes(vectorTile));
            }
          });
      page.addInitScript("window.addEventListener('error', e => window.__testError=e.message)");
      page.navigate("http://127.0.0.1:" + server.getAddress().getPort() + "/?verify-api");
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready') || window.__testError");
      assertTrue(errors.toString(), errors.isEmpty());
      page.waitForFunction("document.querySelector('#status').textContent.startsWith('Ready')");
      assertEquals("ready", page.locator("body").getAttribute("data-loader-concurrent"));
      assertEquals("ready", page.locator("body").getAttribute("data-loader-repeated"));
      assertEquals(1, page.locator("script[src$='/dist/ol.js']").count());
      assertEquals(1, page.locator("link[href$='/ol.css']").count());
      assertEquals(Boolean.TRUE, page.evaluate("typeof ol.Map === 'function'"));
      assertEquals(1, page.locator(".ol-viewport").count());
      assertEquals(1, page.locator(".ol-scale-line").count());
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      page.waitForTimeout(1000);
      assertTrue("Expected OpenLayers tile requests", tiles.get() > 0);
      assertTrue(page.locator("#zoom").textContent().contains("12"));
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-raster.png"))
              .setFullPage(true));

      page.locator("#map").click(new Locator.ClickOptions().setPosition(140, 160));
      page.waitForFunction("document.querySelector('#clicks').textContent === 'Map clicks: 1'");
      assertTrue(page.locator("#position").textContent().startsWith("Last click: "));

      page.locator("#zoom-in").click();
      page.waitForFunction("document.querySelector('#zoom').textContent.includes('13')");
      page.locator("#zoom-out").click();
      page.waitForFunction("document.querySelector('#zoom').textContent.includes('12')");
      page.locator("#center").click();
      assertEquals("Centered on London", page.locator("#status").textContent());

      page.locator("#scene-style").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · ol-mapbox-style')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("true", page.locator("#scene-style").getAttribute("aria-pressed"));
      assertEquals("false", page.locator("#scene-raster").getAttribute("aria-pressed"));
      assertTrue(page.locator(".ol-layer").count() > 0);
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      assertEquals(1, page.locator("script[src$='/dist/olms.js']").count());
      assertEquals(1, page.locator("script[src$='/dist/maplibre-gl.js']").count());
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-mapbox-style.png"))
              .setFullPage(true));

      page.locator("#scene-renderer").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · MapLibre renderer')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("true", page.locator("#scene-renderer").getAttribute("aria-pressed"));
      assertEquals("false", page.locator("#scene-style").getAttribute("aria-pressed"));
      assertEquals("true", page.locator("body").getAttribute("data-maplibre-layer"));
      assertEquals("true", page.locator("body").getAttribute("data-maplibre-style-loaded"));
      assertTrue(Double.parseDouble(page.locator("body").getAttribute("data-maplibre-zoom")) > 0);
      String[] center = page.locator("body").getAttribute("data-maplibre-center").split(",");
      assertTrue(Double.parseDouble(center[0]) < 0);
      assertTrue(Double.parseDouble(center[1]) > 50);
      assertEquals(
          1,
          page.locator("script[src$='/ol-maplibre-layer/2.0.0/dist/ol-maplibre-layer.js']")
              .count());
      assertEquals(1, page.locator("script[src$='/dist/maplibre-gl.js']").count());
      assertEquals(1, page.locator("script[src$='/dist/olms.js']").count());
      page.waitForFunction(
          "document.querySelector('.maplibregl-canvas') && "
              + "document.querySelector('.maplibregl-canvas').width > 0");
      page.waitForTimeout(1000);
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-maplibre-layer.png"))
              .setFullPage(true));

      page.locator("#scene-vector").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · vector GeoJSON')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("true", page.locator("#scene-vector").getAttribute("aria-pressed"));
      assertEquals("false", page.locator("#scene-renderer").getAttribute("aria-pressed"));
      assertEquals("4", page.locator("body").getAttribute("data-vector-features"));
      assertTrue(page.locator(".ol-layer").count() > 0);
      assertEquals(1, page.locator(".ol-scale-line").count());
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");

      page.locator("#map").click();
      page.waitForFunction(
          "document.querySelector('#popup') && "
              + "document.querySelector('#popup').style.display === 'block'");
      assertTrue(page.locator("#popup").textContent().contains("Charing Cross"));
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-vector.png"))
              .setFullPage(true));

      page.locator("#scene-projection").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · EPSG:3857')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("EPSG:3857", page.locator("body").getAttribute("data-projection"));
      assertEquals("true", page.locator("#proj-3857").getAttribute("aria-pressed"));
      assertTrue(page.locator("#projection-tools").isVisible());
      assertFalse(page.locator("#edit-tools").isVisible());
      assertTrue(page.locator(".ol-zoomslider").count() > 0);
      assertTrue(page.locator(".ol-overviewmap").count() > 0);
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      page.waitForTimeout(1000);
      assertTrue("Expected WMS requests", wms.get() > 0);
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-projection.png"))
              .setFullPage(true));

      page.locator("#proj-4326").click();
      page.waitForFunction("document.body.dataset.projection === 'EPSG:4326'");
      page.waitForFunction("document.querySelector('#status').textContent.includes('EPSG:4326')");
      assertEquals("true", page.locator("#proj-4326").getAttribute("aria-pressed"));
      assertEquals("false", page.locator("#proj-3857").getAttribute("aria-pressed"));
      page.locator("#rotate").click();
      page.waitForFunction("Number(document.body.dataset.rotation) > 0");
      assertEquals("true", page.locator("#rotate").getAttribute("aria-pressed"));

      page.locator("#scene-edit").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · edit')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("4", page.locator("body").getAttribute("data-edit-count"));
      assertTrue(page.locator("#edit-tools").isVisible());
      assertFalse(page.locator("#projection-tools").isVisible());

      page.locator("#draw-point").click();
      page.waitForFunction("document.body.dataset.editMode === 'Point'");
      page.locator("#map").click();
      page.waitForFunction("document.body.dataset.editCount === '5'");
      assertEquals("true", page.locator("#draw-point").getAttribute("aria-pressed"));

      page.locator("#edit-modify").click();
      page.waitForFunction("document.body.dataset.editMode === 'modify'");
      assertEquals("true", page.locator("#edit-modify").getAttribute("aria-pressed"));

      page.locator("#edit-select").click();
      page.waitForFunction("document.body.dataset.editMode === 'select'");
      page.waitForTimeout(400);
      page.locator("#map").click();
      page.waitForFunction("Number(document.body.dataset.editSelected) > 0");
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-edit.png"))
              .setFullPage(true));

      page.locator("#edit-delete").click();
      page.waitForFunction("Number(document.body.dataset.editCount) < 5");

      page.locator("#scene-kml").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · KML')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("4", page.locator("body").getAttribute("data-kml-features"));
      assertTrue(page.locator(".ol-layer").count() > 0);
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      page.waitForTimeout(1000);
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-kml.png"))
              .setFullPage(true));

      page.locator("#scene-annotations").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent === 'Ready · annotations'");
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      page.waitForTimeout(500);
      assertEquals("1", page.locator("body").getAttribute("data-annotation-count"));
      assertTrue(page.locator("#annotation-tools").isVisible());
      assertTrue(page.locator("#world-anchor").isVisible());
      assertTrue(page.locator(".screen-hud").isVisible());
      page.locator("#map").click();
      page.waitForFunction("document.body.dataset.annotationCount === '2'");
      assertTrue(page.locator(".screen-hud").textContent().contains("pixel"));
      page.locator("#move-anchor").click();
      page.waitForFunction("document.body.dataset.anchorStep === '1'");
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-annotations.png"))
              .setFullPage(true));

      page.locator("#scene-clustering").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · clustering')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertEquals("60", page.locator("body").getAttribute("data-cluster-points"));
      page.waitForFunction("Number(document.body.dataset.clusterCount) > 0");
      assertTrue(Integer.parseInt(page.locator("body").getAttribute("data-cluster-count")) < 60);
      assertTrue(page.locator("#cluster-tools").isVisible());
      page.waitForTimeout(500);
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-clustering.png"))
              .setFullPage(true));
      page.locator("#expand-cluster").click();
      page.waitForFunction("Number(document.body.dataset.clusterZoom) > 12");
      assertTrue(Integer.parseInt(page.locator("body").getAttribute("data-cluster-expanded")) > 0);

      page.locator("#scene-vector-tiles").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.startsWith('Ready · vector tiles')",
          null,
          new Page.WaitForFunctionOptions().setTimeout(30_000));
      assertTrue(page.locator("#zoom").textContent().contains("4"));
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      page.waitForTimeout(1000);
      assertTrue("Expected vector tile requests", vectorTiles.get() > 0);
      page.screenshot(
          new Page.ScreenshotOptions()
              .setPath(Path.of("target/openlayers-vector-tiles.png"))
              .setFullPage(true));

      page.locator("#scene-raster").click();
      page.waitForFunction(
          "document.querySelector('#status').textContent.includes('OpenLayers OSM')");
      page.waitForFunction("document.querySelectorAll('.ol-layer canvas').length > 0");
      assertTrue(errors.toString(), errors.isEmpty());

      page.locator("footer a[href='legal/']").click();
      assertEquals("Licenses & notices", page.locator("h1").textContent());
      for (int i = 0; i < page.locator("li a").count(); i++) {
        String href = page.locator("li a").nth(i).getAttribute("href");
        APIResponse response =
            page.request().get(java.net.URI.create(page.url()).resolve(href).toString());
        assertEquals("Missing packaged legal document: " + href, 200, response.status());
        response.dispose();
      }

      page.navigate("http://127.0.0.1:" + server.getAddress().getPort() + "/?verify-loader-error");
      page.waitForFunction("document.body.dataset.loaderError");
      assertTrue(
          page.locator("body").getAttribute("data-loader-error").contains("missing-openlayers/"));
      assertEquals(
          0,
          page.locator("script[src*='missing-openlayers'], link[href*='missing-openlayers']")
              .count());
    } finally {
      server.stop(0);
      executor.shutdownNow();
      executor.awaitTermination(5, TimeUnit.SECONDS);
    }
  }

  private static byte[] testTile() throws Exception {
    BufferedImage image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
    var graphics = image.createGraphics();
    try {
      graphics.setColor(new java.awt.Color(0xdf, 0xe9, 0xe6));
      graphics.fillRect(0, 0, 256, 256);
      graphics.setColor(java.awt.Color.WHITE);
      graphics.fillRect(0, 124, 256, 8);
      graphics.fillRect(124, 0, 8, 256);
      graphics.setColor(new java.awt.Color(0x52, 0x67, 0x77));
      graphics.drawString("test tile", 16, 30);
    } finally {
      graphics.dispose();
    }
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    ImageIO.write(image, "png", output);
    return output.toByteArray();
  }

  private static String contentType(Path file) {
    String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
    int dot = name.lastIndexOf('.');
    String extension = dot < 0 ? "" : name.substring(dot + 1);
    switch (extension) {
      case "html":
        return "text/html; charset=utf-8";
      case "css":
        return "text/css; charset=utf-8";
      case "js":
      case "mjs":
        return "text/javascript; charset=utf-8";
      case "json":
        return "application/json; charset=utf-8";
      case "kml":
        return "application/vnd.google-earth.kml+xml";
      case "svg":
        return "image/svg+xml";
      case "png":
        return "image/png";
      case "jpg":
      case "jpeg":
        return "image/jpeg";
      case "gif":
        return "image/gif";
      case "ico":
        return "image/x-icon";
      default:
        String probed = null;
        try {
          probed = Files.probeContentType(file);
        } catch (java.io.IOException ignored) {
          // Fall through to the generic type.
        }
        return probed == null ? "application/octet-stream" : probed;
    }
  }
}
