// Copyright 2026 Goldman Sachs
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//      http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

package org.finos.legend.server.shared.localassets;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.bwaldvogel.mongo.MongoServer;
import de.bwaldvogel.mongo.backend.memory.MemoryBackend;
import io.dropwizard.testing.ConfigOverride;
import io.dropwizard.testing.ResourceHelpers;
import io.dropwizard.testing.junit5.DropwizardAppExtension;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.finos.legend.server.shared.staticserver.Server;
import org.finos.legend.server.shared.staticserver.StaticServerConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(DropwizardExtensionsSupport.class)
public class LocalAssetServletContentTypeTest
{
  private static final MongoServer MONGO = new MongoServer(new MemoryBackend());
  private static final InetSocketAddress MONGO_ADDRESS = MONGO.bind();
  private static final Path ASSET_ROOT = createAssetRoot();

  public static final DropwizardAppExtension<StaticServerConfiguration> APP = new DropwizardAppExtension<>(
      Server.class, ResourceHelpers.resourceFilePath("staticServerContentTypeConfig.json"),
      ConfigOverride.config("pac4j.mongoUri", "mongodb://127.0.0.1:" + MONGO_ADDRESS.getPort()),
      ConfigOverride.config("localAssetPaths./ui/static/local", ASSET_ROOT.toString()));

  @AfterAll
  public static void stopMongo()
  {
    MONGO.shutdown();
  }

  @Test
  public void wasmIsServedWithoutACharset() throws Exception
  {
    // WebAssembly.compileStreaming only accepts exactly "application/wasm"
    assertEquals("application/wasm", contentType("/ui/static/local/module.wasm"));
  }

  @Test
  public void otherNonTextAssetsAreServedWithoutACharset() throws Exception
  {
    assertEquals("image/png", contentType("/ui/static/local/logo.png"));
    assertEquals("application/json", contentType("/ui/static/local/data.json"));
  }

  @Test
  public void textAssetsKeepTheDefaultCharset() throws Exception
  {
    assertEquals("text/javascript;charset=utf-8", contentType("/ui/static/local/app.js"));
    assertEquals("text/css;charset=utf-8", contentType("/ui/static/local/app.css"));
    assertEquals("text/html;charset=utf-8", contentType("/ui/"));
  }

  private static String contentType(String path) throws Exception
  {
    HttpResponse<byte[]> response = HttpClient.newHttpClient().send(
        HttpRequest.newBuilder(URI.create("http://localhost:" + APP.getLocalPort() + path)).build(),
        HttpResponse.BodyHandlers.ofByteArray());
    assertEquals(200, response.statusCode(), path);
    return response.headers().firstValue("Content-Type").orElse(null);
  }

  private static Path createAssetRoot()
  {
    try
    {
      Path root = Files.createTempDirectory("local-asset-content-type");
      // the smallest valid module: magic number and version
      Files.write(root.resolve("module.wasm"), new byte[]{0x00, 0x61, 0x73, 0x6d, 0x01, 0x00, 0x00, 0x00});
      Files.write(root.resolve("logo.png"), new byte[]{(byte) 0x89, 'P', 'N', 'G'});
      Files.write(root.resolve("data.json"), "{}".getBytes(StandardCharsets.UTF_8));
      Files.write(root.resolve("app.js"), "console.log('ok');".getBytes(StandardCharsets.UTF_8));
      Files.write(root.resolve("app.css"), "body {}".getBytes(StandardCharsets.UTF_8));
      return root;
    }
    catch (IOException e)
    {
      throw new UncheckedIOException(e);
    }
  }
}
