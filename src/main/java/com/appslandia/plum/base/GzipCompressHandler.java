// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.GZIPOutputStream;

import com.appslandia.common.base.MemoryStream;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
@ApplicationScoped
public class GzipCompressHandler extends CompressHandlerBase {

  @Inject
  protected AppConfig appConfig;

  protected DeflateOptions options;

  @PostConstruct
  protected void initialize() {
    options = new DeflateOptions(
        appConfig.getInt(AppConfig.CONFIG_COMPRESS_DEFLATE_LEVEL, DeflateOptions.DEFAULT.level()));
  }

  @Override
  public String getType() {
    return "gzip";
  }

  @Override
  public int priority() {
    return 200;
  }

  @Override
  public FinishableResponseWrapper toCompressWrapper(HttpServletResponse response, MemoryStream content) {
    var compressThreshold = appConfig.getInt(AppConfig.CONFIG_COMPRESS_THRESHOLD);
    return new GzipResponseWrapper(response, compressThreshold, content, options);
  }

  @Override
  protected void writeCompressedResponse(HttpServletRequest request, HttpServletResponse response, MemoryStream content)
      throws Exception {
    try (var out = new GzipOutputStreamImpl(response.getOutputStream(), options)) {
      content.writeTo(out);
    }
  }

  private static class GzipOutputStreamImpl extends GZIPOutputStream {

    public GzipOutputStreamImpl(OutputStream out, DeflateOptions options) throws IOException {
      super(out);
      def.setLevel(options.level());
    }
  }
}
