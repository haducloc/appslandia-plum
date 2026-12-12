// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

/**
 *
 * @author Loc Ha
 *
 */
public record BrotliOptions(int quality, int window) {

  public static final BrotliOptions DEFAULT = new BrotliOptions(4, 22);

  public BrotliOptions {
    if (quality < 0 || quality > 11) {
      throw new IllegalArgumentException("Invalid Brotli quality: " + quality);
    }
    if (window < 10 || window > 24) {
      throw new IllegalArgumentException("Invalid Brotli window: " + window);
    }
  }
}
