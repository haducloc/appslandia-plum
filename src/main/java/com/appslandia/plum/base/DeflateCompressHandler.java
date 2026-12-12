// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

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
public class DeflateCompressHandler extends CompressHandlerBase {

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
    return "deflate";
  }

  @Override
  public int priority() {
    return 300;
  }

  @Override
  public FinishableResponseWrapper toCompressWrapper(HttpServletResponse response, MemoryStream content) {
    var compressThreshold = appConfig.getInt(AppConfig.CONFIG_COMPRESS_THRESHOLD);
    return new DeflateResponseWrapper(response, compressThreshold, content, options);
  }

  @Override
  protected void writeCompressedResponse(HttpServletRequest request, HttpServletResponse response, MemoryStream content)
      throws Exception {

    var deflater = new Deflater(options.level(), false);
    try (var out = new DeflaterOutputStream(response.getOutputStream(), deflater)) {
      content.writeTo(out);

    } finally {
      deflater.end();
    }
  }
}
