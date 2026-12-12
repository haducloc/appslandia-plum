// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.pebble;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.appslandia.common.base.BoolFormatException;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.ObjectUtils;
import com.appslandia.common.utils.STR;
import com.appslandia.plum.base.RequestContext;
import com.appslandia.plum.tags.AttrValueUtils;
import com.appslandia.plum.tags.TagUtils;

import io.pebbletemplates.pebble.template.EvaluationContext;
import io.pebbletemplates.pebble.template.PebbleTemplate;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public class TemplateEvaluationContext {

  final Map<String, Object> arguments;
  final PebbleTemplate template;
  final EvaluationContext evaluationContext;

  public TemplateEvaluationContext(Map<String, Object> arguments, PebbleTemplate template,
      EvaluationContext evaluationContext) {
    this.arguments = arguments;
    this.template = template;
    this.evaluationContext = evaluationContext;
  }

  public Map<String, Object> getDynParams() {
    Map<String, Object> dynParams = new LinkedHashMap<>();
    for (Map.Entry<String, Object> param : arguments.entrySet()) {
      if (TagUtils.isDynamicParameter(param.getKey())) {

        dynParams.put(TagUtils.getDynParamName(param.getKey()), param.getValue());
      }
    }
    return dynParams;
  }

  public HttpServletRequest getRequest() {
    return (HttpServletRequest) getVarReq(PebbleUtils.VARIABLE_REQUEST);
  }

  public HttpServletResponse getResponse() {
    return (HttpServletResponse) getVarReq(PebbleUtils.VARIABLE_RESPONSE);
  }

  public ServletContext getServletContext() {
    return getRequest().getServletContext();
  }

  public RequestContext getRequestContext() {
    return (RequestContext) getVarReq(PebbleUtils.VARIABLE_REQUEST_CONTEXT);
  }

  public Map<String, Object> getArguments() {
    return arguments;
  }

  public PebbleTemplate getTemplate() {
    return template;
  }

  public EvaluationContext getEvaluationContext() {
    return evaluationContext;
  }

  public Object getVar(String name) {
    return evaluationContext.getVariable(name);
  }

  public Object getVarReq(String name) throws IllegalStateException {
    var value = evaluationContext.getVariable(name);
    if (value == null) {
      throw failedGet("getVarReq", name);
    }
    return value;
  }

  public Object getArg(String name) {
    return arguments.get(name);
  }

  public Object getArgReq(String name) throws IllegalStateException {
    var value = arguments.get(name);
    if (value == null) {
      throw failedGet("getArgReq", name);
    }
    return value;
  }

  public Map<String, Object> getMap(String name) throws IllegalStateException {
    var value = getArg(name);
    if (value == null) {
      return null;
    }
    if (value instanceof Map map) {
      return ObjectUtils.cast(map);
    }
    throw failedGet("getMap", name);
  }

  public Map<String, Object> getMapReq(String name) throws IllegalStateException {
    var value = getArg(name);
    if (value instanceof Map<?, ?> map) {
      return ObjectUtils.cast(map);
    }
    throw failedGet("getMapReq", name);
  }

  // String

  public String getString(String name) throws IllegalStateException {
    return doGetString(getArg(name), name, "getString");
  }

  public String getString(String name, String ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toString(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (RuntimeException ex) {
      return ifNullOrInvalid;
    }
  }

  public String getStringReq(String name) throws IllegalStateException {
    var converted = doGetString(getArg(name), name, "getStringReq");
    if (converted == null) {
      throw failedGet("getStringReq", name);
    }
    return converted;
  }

  private String doGetString(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    String converted;
    try {
      converted = AttrValueUtils.toString(value);
    } catch (RuntimeException ex) {
      throw failedGet(method, name, ex);
    }
    if (converted == null) {
      throw failedGet(method, name);
    }
    return converted;
  }

  // Boolean

  public boolean getBool(String name) throws IllegalStateException {
    var converted = doGetBool(getArg(name), name, "getBool");
    if (converted == null) {
      throw failedGet("getBool", name);
    }
    return converted;
  }

  public boolean getBool(String name, boolean ifNullOrInvalid) {
    return getBoolOpt(name, Boolean.valueOf(ifNullOrInvalid));
  }

  public Boolean getBoolOpt(String name) throws IllegalStateException {
    return doGetBool(getArg(name), name, "getBoolOpt");
  }

  public Boolean getBoolOpt(String name, Boolean ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toBoolOpt(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (BoolFormatException ex) {
      return ifNullOrInvalid;
    }
  }

  private Boolean doGetBool(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toBoolOpt(value);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (BoolFormatException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // Integer

  public int getInt(String name) throws IllegalStateException {
    var converted = doGetInt(getArg(name), name, "getInt");
    if (converted == null) {
      throw failedGet("getInt", name);
    }
    return converted;
  }

  public int getInt(String name, int ifNullOrInvalid) {
    return getIntOpt(name, Integer.valueOf(ifNullOrInvalid));
  }

  public Integer getIntOpt(String name) throws IllegalStateException {
    return doGetInt(getArg(name), name, "getIntOpt");
  }

  public Integer getIntOpt(String name, Integer ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toIntOpt(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (NumberFormatException ex) {
      return ifNullOrInvalid;
    }
  }

  private Integer doGetInt(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toIntOpt(value);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (NumberFormatException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // Long

  public long getLong(String name) throws IllegalStateException {
    var converted = doGetLong(getArg(name), name, "getLong");
    if (converted == null) {
      throw failedGet("getLong", name);
    }
    return converted;
  }

  public long getLong(String name, long ifNullOrInvalid) {
    return getLongOpt(name, Long.valueOf(ifNullOrInvalid));
  }

  public Long getLongOpt(String name) throws IllegalStateException {
    return doGetLong(getArg(name), name, "getLongOpt");
  }

  public Long getLongOpt(String name, Long ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toLongOpt(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (NumberFormatException ex) {
      return ifNullOrInvalid;
    }
  }

  private Long doGetLong(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toLongOpt(value);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (NumberFormatException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // Double

  public double getDouble(String name) throws IllegalStateException {
    var converted = doGetDouble(getArg(name), name, "getDouble");
    if (converted == null) {
      throw failedGet("getDouble", name);
    }
    return converted;
  }

  public double getDouble(String name, double ifNullOrInvalid) {
    return getDoubleOpt(name, Double.valueOf(ifNullOrInvalid));
  }

  public Double getDoubleOpt(String name) throws IllegalStateException {
    return doGetDouble(getArg(name), name, "getDoubleOpt");
  }

  public Double getDoubleOpt(String name, Double ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toDoubleOpt(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (NumberFormatException ex) {
      return ifNullOrInvalid;
    }
  }

  private Double doGetDouble(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toDoubleOpt(value);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (NumberFormatException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // BigDecimal

  public BigDecimal getDecimal(String name) throws IllegalStateException {
    return doGetDecimal(getArg(name), name, "getDecimal");
  }

  public BigDecimal getDecimal(String name, BigDecimal ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toDecimal(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (NumberFormatException ex) {
      return ifNullOrInvalid;
    }
  }

  public BigDecimal getDecimalReq(String name) throws IllegalStateException {
    var converted = doGetDecimal(getArg(name), name, "getDecimalReq");
    if (converted == null) {
      throw failedGet("getDecimalReq", name);
    }
    return converted;
  }

  private BigDecimal doGetDecimal(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toDecimal(value);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (NumberFormatException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // Duration

  public Duration getDuration(String name) throws IllegalStateException {
    return doGetDuration(getArg(name), name, "getDuration");
  }

  public Duration getDuration(String name, Duration ifNullOrInvalid) {
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toDuration(value);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (DateTimeParseException ex) {
      return ifNullOrInvalid;
    }
  }

  public Duration getDurationReq(String name) throws IllegalStateException {
    var converted = doGetDuration(getArg(name), name, "getDurationReq");
    if (converted == null) {
      throw failedGet("getDurationReq", name);
    }
    return converted;
  }

  private Duration doGetDuration(Object value, String name, String method) throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toDuration(value);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (DateTimeParseException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // Enum

  public <E extends Enum<E>> E getEnum(String name, Class<E> type) throws IllegalStateException {
    Arguments.notNull(type);
    return doGetEnum(getArg(name), name, "getEnum", type);
  }

  public <E extends Enum<E>> E getEnum(String name, Class<E> type, E ifNullOrInvalid) {
    Arguments.notNull(type);
    var value = getArg(name);
    if (value == null) {
      return ifNullOrInvalid;
    }
    try {
      var converted = AttrValueUtils.toEnum(value, type);
      return (converted != null) ? converted : ifNullOrInvalid;
    } catch (IllegalArgumentException ex) {
      return ifNullOrInvalid;
    }
  }

  public <E extends Enum<E>> E getEnumReq(String name, Class<E> type) throws IllegalStateException {
    Arguments.notNull(type);
    var converted = doGetEnum(getArg(name), name, "getEnumReq", type);
    if (converted == null) {
      throw failedGet("getEnumReq", name);
    }
    return converted;
  }

  private <E extends Enum<E>> E doGetEnum(Object value, String name, String method, Class<E> type)
      throws IllegalStateException {
    if (value == null) {
      return null;
    }
    try {
      var converted = AttrValueUtils.toEnum(value, type);
      if (converted == null) {
        throw failedGet(method, name);
      }
      return converted;
    } catch (IllegalArgumentException ex) {
      throw failedGet(method, name, ex);
    }
  }

  // Shared exception helpers

  private static IllegalStateException failedGet(String method, String name) {
    return new IllegalStateException(STR.fmt("Failed to {}('{}')", method, name));
  }

  private static IllegalStateException failedGet(String method, String name, Exception cause) {
    return new IllegalStateException(STR.fmt("Failed to {}('{}')", method, name), cause);
  }
}
