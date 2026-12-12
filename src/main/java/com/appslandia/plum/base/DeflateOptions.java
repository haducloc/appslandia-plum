// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.util.zip.Deflater;

/**
 *
 * @author Loc Ha
 *
 */
public record DeflateOptions(int level) {

  public static final DeflateOptions DEFAULT = new DeflateOptions(Deflater.DEFAULT_COMPRESSION);

  public DeflateOptions {
    if (level < Deflater.DEFAULT_COMPRESSION || level > Deflater.BEST_COMPRESSION) {
      throw new IllegalArgumentException("Invalid DEFLATE compression level: " + level);
    }
  }
}
