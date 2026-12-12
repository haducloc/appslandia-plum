// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.facelet;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import com.appslandia.common.base.BoolFormatException;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.ObjectUtils;
import com.appslandia.common.utils.STR;
import com.appslandia.plum.base.ActionParser;
import com.appslandia.plum.base.AppConfig;
import com.appslandia.plum.base.BasicHtmlSanitizer;
import com.appslandia.plum.base.HtmlSymbolProvider;
import com.appslandia.plum.base.ModelState;
import com.appslandia.plum.base.RequestContext;
import com.appslandia.plum.tags.AttrValueUtils;
import com.appslandia.plum.tags.TagUtils;
import com.appslandia.plum.utils.ServletUtils;

import jakarta.faces.component.html.HtmlOutputText;
import jakarta.faces.view.facelets.FaceletContext;
import jakarta.faces.view.facelets.TagAttribute;
import jakarta.faces.view.facelets.TagConfig;
import jakarta.faces.view.facelets.TagHandler;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public abstract class FlTagHandler extends TagHandler {

  public FlTagHandler(TagConfig config) {
    super(config);
  }

  public HttpServletRequest getRequest(FaceletContext ctx) {
    return (HttpServletRequest) ctx.getFacesContext().getExternalContext().getRequest();
  }

  public HttpServletResponse getResponse(FaceletContext ctx) {
    return (HttpServletResponse) ctx.getFacesContext().getExternalContext().getResponse();
  }

  public ServletContext getServletContext(FaceletContext ctx) {
    return (ServletContext) ctx.getFacesContext().getExternalContext().getContext();
  }

  public RequestContext getRequestContext(FaceletContext ctx) {
    return ServletUtils.getRequestContext(getRequest(ctx));
  }

  public ModelState getModelState(FaceletContext ctx) {
    return ServletUtils.getModelState(getRequest(ctx));
  }

  public AppConfig getAppConfig(FaceletContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), AppConfig.class);
  }

  public ActionParser getActionParser(FaceletContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), ActionParser.class);
  }

  public BasicHtmlSanitizer getBasicHtmlSanitizer(FaceletContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), BasicHtmlSanitizer.class);
  }

  public HtmlSymbolProvider getHtmlSymbolProvider(FaceletContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), HtmlSymbolProvider.class);
  }

  public HtmlOutputText toHtmlOutputText(String safeHtml) {
    var text = new HtmlOutputText();
    text.setValue(safeHtml);
    text.setEscape(false);
    text.setTransient(true);
    return text;
  }

  public Map<String, Object> getDynamicParameters(FaceletContext ctx) {
    Map<String, Object> map = new LinkedHashMap<>();
    consumeAttributes(ctx, name -> TagUtils.isDynamicParameter(name),
        (name, value) -> map.put(TagUtils.getDynParamName(name), value));
    return map;
  }

  public void consumeAttributes(FaceletContext ctx, Predicate<String> matcher, BiConsumer<String, Object> consumer) {
    for (TagAttribute attr : tag.getAttributes().getAll()) {
      var name = attr.getLocalName();
      if (matcher.test(name)) {

        var value = attr.getObject(ctx);
        consumer.accept(name, value);
      }
    }
  }

  public boolean isRendered(FaceletContext ctx) {
    return getBool(ctx, "rendered", true);
  }

  public Iterable<?> getIterable(FaceletContext ctx, String name) {
    var value = getValue(ctx, name);
    if (value == null) {
      return null;
    }
    return ObjectUtils.toIterable(value);
  }

  public Object getValue(FaceletContext ctx, String name) {
    var attr = getAttribute(name);
    if (attr != null) {
      return attr.getObject(ctx);
    }
    return null;
  }

  public Object getValueReq(FaceletContext ctx, String name) throws IllegalStateException {
    var val = getValue(ctx, name);
    if (val == null) {
      throw failedGet("getValueReq", name);
    }
    return val;
  }

  // String

  public String getString(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetString(getValue(ctx, name), name, "getString");
  }

  public String getString(FaceletContext ctx, String name, String ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public String getStringReq(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetString(getValue(ctx, name), name, "getStringReq");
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

  public boolean getBool(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetBool(getValue(ctx, name), name, "getBool");
    if (converted == null) {
      throw failedGet("getBool", name);
    }
    return converted;
  }

  public boolean getBool(FaceletContext ctx, String name, boolean ifNullOrInvalid) {
    return getBoolOpt(ctx, name, Boolean.valueOf(ifNullOrInvalid));
  }

  public Boolean getBoolOpt(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetBool(getValue(ctx, name), name, "getBoolOpt");
  }

  public Boolean getBoolOpt(FaceletContext ctx, String name, Boolean ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public int getInt(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetInt(getValue(ctx, name), name, "getInt");
    if (converted == null) {
      throw failedGet("getInt", name);
    }
    return converted;
  }

  public int getInt(FaceletContext ctx, String name, int ifNullOrInvalid) {
    return getIntOpt(ctx, name, Integer.valueOf(ifNullOrInvalid));
  }

  public Integer getIntOpt(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetInt(getValue(ctx, name), name, "getIntOpt");
  }

  public Integer getIntOpt(FaceletContext ctx, String name, Integer ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public long getLong(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetLong(getValue(ctx, name), name, "getLong");
    if (converted == null) {
      throw failedGet("getLong", name);
    }
    return converted;
  }

  public long getLong(FaceletContext ctx, String name, long ifNullOrInvalid) {
    return getLongOpt(ctx, name, Long.valueOf(ifNullOrInvalid));
  }

  public Long getLongOpt(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetLong(getValue(ctx, name), name, "getLongOpt");
  }

  public Long getLongOpt(FaceletContext ctx, String name, Long ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public double getDouble(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetDouble(getValue(ctx, name), name, "getDouble");
    if (converted == null) {
      throw failedGet("getDouble", name);
    }
    return converted;
  }

  public double getDouble(FaceletContext ctx, String name, double ifNullOrInvalid) {
    return getDoubleOpt(ctx, name, Double.valueOf(ifNullOrInvalid));
  }

  public Double getDoubleOpt(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetDouble(getValue(ctx, name), name, "getDoubleOpt");
  }

  public Double getDoubleOpt(FaceletContext ctx, String name, Double ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public BigDecimal getDecimal(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetDecimal(getValue(ctx, name), name, "getDecimal");
  }

  public BigDecimal getDecimal(FaceletContext ctx, String name, BigDecimal ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public BigDecimal getDecimalReq(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetDecimal(getValue(ctx, name), name, "getDecimalReq");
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

  public Duration getDuration(FaceletContext ctx, String name) throws IllegalStateException {
    return doGetDuration(getValue(ctx, name), name, "getDuration");
  }

  public Duration getDuration(FaceletContext ctx, String name, Duration ifNullOrInvalid) {
    var value = getValue(ctx, name);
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

  public Duration getDurationReq(FaceletContext ctx, String name) throws IllegalStateException {
    var converted = doGetDuration(getValue(ctx, name), name, "getDurationReq");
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

  public <E extends Enum<E>> E getEnum(FaceletContext ctx, String name, Class<E> type) throws IllegalStateException {
    Arguments.notNull(type);
    return doGetEnum(getValue(ctx, name), name, "getEnum", type);
  }

  public <E extends Enum<E>> E getEnum(FaceletContext ctx, String name, Class<E> type, E ifNullOrInvalid) {
    Arguments.notNull(type);
    var value = getValue(ctx, name);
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

  public <E extends Enum<E>> E getEnumReq(FaceletContext ctx, String name, Class<E> type) throws IllegalStateException {
    Arguments.notNull(type);
    var converted = doGetEnum(getValue(ctx, name), name, "getEnumReq", type);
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
    return new IllegalStateException(STR.fmt("Failed to {}(ctx, '{}')", method, name));
  }

  private static IllegalStateException failedGet(String method, String name, Exception cause) {
    return new IllegalStateException(STR.fmt("Failed to {}(ctx, '{}')", method, name), cause);
  }
}
