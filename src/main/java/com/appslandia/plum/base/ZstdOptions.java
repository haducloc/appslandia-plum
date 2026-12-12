// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

/**
 *
 * @author Loc Ha
 *
 */
public record ZstdOptions(int level, int windowLog) {

  public static final ZstdOptions DEFAULT = new ZstdOptions(3, 21);

  public ZstdOptions {
    if (level < 1 || level > 22) {
      throw new IllegalArgumentException("Invalid Zstd compression level: " + level);
    }
    if (windowLog < 10 || windowLog > 23) {
      throw new IllegalArgumentException("Invalid Zstd window log: " + windowLog);
    }
  }
}