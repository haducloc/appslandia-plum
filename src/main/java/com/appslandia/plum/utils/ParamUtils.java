// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.utils;

import com.appslandia.common.utils.ParseUtils;
import com.appslandia.common.utils.StringUtils;

import jakarta.servlet.http.HttpServletRequest;

/**
 *
 * @author Loc Ha
 *
 */
public class ParamUtils {

  public static String getString(HttpServletRequest request, String name, String defaultValue) {
    var value = getString(request, name);
    return value != null ? value : defaultValue;
  }

  public static boolean getBool(HttpServletRequest request, String name, boolean defaultValue) {
    var value = getString(request, name);
    return ParseUtils.parseBool(value, defaultValue);
  }

  public static Boolean getBoolOpt(HttpServletRequest request, String name, Boolean defaultValue) {
    var value = getString(request, name);
    return ParseUtils.parseBoolOpt(value, defaultValue);
  }

  public static int getInt(HttpServletRequest request, String name, int defaultValue) {
    var value = getString(request, name);
    return ParseUtils.parseInt(value, defaultValue);
  }

  public static Integer getIntOpt(HttpServletRequest request, String name, Integer defaultValue) {
    var value = getString(request, name);
    return ParseUtils.parseIntOpt(value, defaultValue);
  }

  public static long getLong(HttpServletRequest request, String name, long defaultValue) {
    var value = getString(request, name);
    return ParseUtils.parseLong(value, defaultValue);
  }

  public static Long getLongOpt(HttpServletRequest request, String name, Long defaultValue) {
    var value = getString(request, name);
    return ParseUtils.parseLongOpt(value, defaultValue);
  }

  private static String getString(HttpServletRequest request, String name) {
    return StringUtils.trimToNull(request.getParameter(name));
  }
}
