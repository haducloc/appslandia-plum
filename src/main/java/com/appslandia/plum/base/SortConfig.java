// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.util.Collections;
import java.util.Map;
import java.util.regex.Pattern;

import com.appslandia.common.base.CaseInsensitiveMap;
import com.appslandia.common.base.InitializingObject;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.ConfigUtils;
import com.appslandia.common.utils.StringUtils;

/**
 *
 * @author Loc Ha
 *
 */
public class SortConfig extends InitializingObject {

  private static final Pattern FIELD_NAME_PATTERN = Pattern.compile("(?=.{0,254}[a-z])[a-z_][a-z0-9_]{0,254}",
      Pattern.CASE_INSENSITIVE);

  private Map<String, Boolean> fields = new CaseInsensitiveMap<>();

  @Override
  protected void init() throws Exception {
    fields = Collections.unmodifiableMap(fields);
  }

  public SortConfig asc(String... fieldNames) {
    assertNotInitialized();

    for (String fieldName : fieldNames) {
      fieldName = StringUtils.trimToNull(fieldName);
      if (fieldName != null) {

        validateField(fieldName);
        fields.put(fieldName, true);
      }
    }
    return this;
  }

  public SortConfig desc(String... fieldNames) {
    assertNotInitialized();

    for (String fieldName : fieldNames) {
      fieldName = StringUtils.trimToNull(fieldName);
      if (fieldName != null) {

        validateField(fieldName);
        fields.put(fieldName, false);
      }
    }
    return this;
  }

  private static void validateField(String fieldName) {
    if (!FIELD_NAME_PATTERN.matcher(fieldName).matches()) {
      throw new IllegalArgumentException("Invalid sort field name: " + fieldName);
    }
  }

  public boolean hasField(String fieldName) {
    initialize();
    Arguments.notNull(fieldName);

    return fields.containsKey(fieldName);
  }

  public Boolean getSortAsc(String fieldName) {
    initialize();
    Arguments.notNull(fieldName);

    return fields.get(fieldName);
  }

  public static SortConfig parse(String multilineValues) {
    var config = new SortConfig();

    for (var entry : ConfigUtils.toMultilineValues(multilineValues, ',')) {
      var index = entry.indexOf(' ');

      var fieldName = index < 0 ? entry : entry.substring(0, index);
      validateField(fieldName);

      var direction = index < 0 ? "asc" : entry.substring(index + 1).strip();

      if ("asc".equalsIgnoreCase(direction)) {
        config.fields.put(fieldName, true);

      } else if ("desc".equalsIgnoreCase(direction)) {
        config.fields.put(fieldName, false);

      } else {
        throw new IllegalArgumentException("Invalid sort config entry: " + entry);
      }
    }
    return config;
  }
}
