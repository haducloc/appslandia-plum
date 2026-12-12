// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import com.appslandia.common.base.MemoryStream;
import com.github.luben.zstd.ZstdOutputStreamNoFinalizer;
import com.github.luben.zstd.util.Native;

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
public class ZstdCompressHandler extends CompressHandlerBase {

  static {
    Native.load();
  }

  @Inject
  protected AppConfig appConfig;

  protected ZstdOptions options;

  @PostConstruct
  protected void initialize() {
    options = new ZstdOptions(appConfig.getInt(AppConfig.CONFIG_COMPRESS_ZSTD_LEVEL, ZstdOptions.DEFAULT.level()),
        appConfig.getInt(AppConfig.CONFIG_COMPRESS_ZSTD_WINDOW_LOG, ZstdOptions.DEFAULT.windowLog()));
  }

  @Override
  public String getType() {
    return "zstd";
  }

  @Override
  public int priority() {
    return 110;
  }

  @Override
  public FinishableResponseWrapper toCompressWrapper(HttpServletResponse response, MemoryStream content) {
    var compressThreshold = appConfig.getInt(AppConfig.CONFIG_COMPRESS_THRESHOLD);
    return new ZstdResponseWrapper(response, compressThreshold, content, options);
  }

  @Override
  protected void writeCompressedResponse(HttpServletRequest request, HttpServletResponse response, MemoryStream content)
      throws Exception {

    try (var out = new ZstdOutputStreamNoFinalizer(response.getOutputStream(), options.level())) {
      out.setWindowLog(options.windowLog());
      content.writeTo(out);
    }
  }
}
