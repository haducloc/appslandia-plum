// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.facelet;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import com.appslandia.common.base.BoolFormatException;
import com.appslandia.common.base.Out;
import com.appslandia.common.base.StringOutput;
import com.appslandia.common.base.TextBuilder;
import com.appslandia.common.converters.Converter;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.Asserts;
import com.appslandia.common.utils.ObjectUtils;
import com.appslandia.common.utils.STR;
import com.appslandia.common.utils.StringUtils;
import com.appslandia.plum.base.ActionParser;
import com.appslandia.plum.base.AppConfig;
import com.appslandia.plum.base.BasicHtmlSanitizer;
import com.appslandia.plum.base.ElProcessorPool;
import com.appslandia.plum.base.HtmlSymbolProvider;
import com.appslandia.plum.base.ModelState;
import com.appslandia.plum.base.RequestContext;
import com.appslandia.plum.tags.AttrValueUtils;
import com.appslandia.plum.tags.FormContext;
import com.appslandia.plum.tags.TagUtils;
import com.appslandia.plum.utils.HtmlUtils;
import com.appslandia.plum.utils.ServletUtils;

import jakarta.el.ValueExpression;
import jakarta.faces.component.UIComponentBase;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.ResponseWriter;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public abstract class FlComponent extends UIComponentBase {

  public static final String COMPONENT_FAMILY = "appslandia";

  public FlComponent() {
    setTransient(true);
  }

  @Override
  public String getFamily() {
    return COMPONENT_FAMILY;
  }

  @Override
  public final boolean isTransient() {
    return true;
  }

  public String evalBody(FacesContext ctx) throws IOException {
    if (getChildCount() > 0) {
      var respOut = ctx.getResponseWriter();
      var tempOut = new StringOutput();
      ctx.setResponseWriter(respOut.cloneWithWriter(tempOut));

      super.encodeChildren(ctx);
      ctx.setResponseWriter(respOut);
      return tempOut.toString();
    }
    return StringUtils.EMPTY_STRING;
  }

  public boolean invokeBody(FacesContext ctx) throws IOException {
    if (getChildCount() > 0) {
      super.encodeChildren(ctx);
      return true;
    }
    return false;
  }

  public Object evalPath(FacesContext ctx, String modelVar, String path) {
    var request = getRequest(ctx);
    var model = request.getAttribute(modelVar);
    var elPool = ServletUtils.getAppScoped(request.getServletContext(), ElProcessorPool.class);

    return elPool.execute(el -> {
      el.defineBean(modelVar, model);
      return el.eval(modelVar + "." + path);
    });
  }

  @Override
  public void encodeBegin(FacesContext context) throws IOException {
    throw new UnsupportedOperationException();
  }

  @Override
  public void encodeEnd(FacesContext context) throws IOException {
    throw new UnsupportedOperationException();
  }

  @Override
  public void encodeChildren(FacesContext context) throws IOException {
    throw new UnsupportedOperationException();
  }

  public <T extends FlComponent> T findParent(Class<T> parentClass) {
    var cur = getParent();
    while (cur != null) {
      if (parentClass.isInstance(cur)) {
        return parentClass.cast(cur);
      } else if (cur instanceof FlComponent) {
        cur = cur.getParent();
      } else {
        break;
      }
    }
    return null;
  }

  public String formatValue(FacesContext ctx, Object value, String formatter) {
    if (value == null) {
      return null;
    }
    if (value instanceof String str) {
      return str;
    }

    var reqCtx = getRequestContext(ctx);
    Converter<Object> converter = null;

    if (formatter != null) {
      converter = reqCtx.getConverterProvider().getConverter(formatter);

    } else if (reqCtx.getConverterProvider().hasConverter(value.getClass())) {
      converter = reqCtx.getConverterProvider().getConverter(value.getClass());
    }
    return (converter != null) ? converter.format(value, reqCtx.getFormatProvider(), false) : value.toString();
  }

  public void newLine(ResponseWriter out) throws IOException {
    out.write(System.lineSeparator());
  }

  public String getModel(FacesContext ctx, FormContext formCtx) {
    var model = getString(ctx, "model");
    if (model != null) {
      return model;
    }
    return (formCtx != null && formCtx.getModel() != null) ? formCtx.getModel() : ServletUtils.REQUEST_ATTRIBUTE_MODEL;
  }

  public String getForm(FacesContext ctx, FormContext formCtx) {
    var form = getString(ctx, "form");
    if (form != null) {
      return form;
    }
    return (formCtx != null) ? formCtx.getForm() : null;
  }

  public FormContext getFormContext(FacesContext ctx) {
    return (FormContext) ctx.getAttributes().get(FormContext.ATTRIBUTE_FORM_CONTEXT);
  }

  public HttpServletRequest getRequest(FacesContext ctx) {
    return (HttpServletRequest) ctx.getExternalContext().getRequest();
  }

  public HttpServletResponse getResponse(FacesContext ctx) {
    return (HttpServletResponse) ctx.getExternalContext().getResponse();
  }

  public ServletContext getServletContext(FacesContext ctx) {
    return (ServletContext) ctx.getExternalContext().getContext();
  }

  public RequestContext getRequestContext(FacesContext ctx) {
    return ServletUtils.getRequestContext(getRequest(ctx));
  }

  public ModelState getModelState(FacesContext ctx) {
    return ServletUtils.getModelState(getRequest(ctx));
  }

  public AppConfig getAppConfig(FacesContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), AppConfig.class);
  }

  public ActionParser getActionParser(FacesContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), ActionParser.class);
  }

  public BasicHtmlSanitizer getBasicHtmlSanitizer(FacesContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), BasicHtmlSanitizer.class);
  }

  public HtmlSymbolProvider getHtmlSymbolProvider(FacesContext ctx) {
    return ServletUtils.getAppScoped(getServletContext(ctx), HtmlSymbolProvider.class);
  }

  public Map<String, Object> getDynamicParameters(FacesContext ctx) {
    var map = new Out<Map<String, Object>>();
    consumeAttributes(ctx, name -> TagUtils.isDynamicParameter(name), (name, value) -> {
      if (map.value == null) {
        map.value = new LinkedHashMap<>();
      }
      map.value.put(TagUtils.getDynParamName(name), value);
    });
    return map.value;
  }

  public void consumeAttributes(FacesContext ctx, Predicate<String> matcher, BiConsumer<String, Object> consumer) {
    for (Map.Entry<String, Object> entry : getAttributes().entrySet()) {
      var name = entry.getKey();
      if (matcher.test(name)) {

        var value = getValue(ctx, name);
        consumer.accept(name, value);
      }
    }
  }

  public void assertIdSet(FacesContext ctx) throws IOException {
    var id = getId();
    Arguments.isTrue(!isGeneratedId(id), "The id attribute must be set explicitly.");
  }

  public boolean isGeneratedId(String id) throws IOException {
    Arguments.notNull(id);
    return id.startsWith(UIViewRoot.UNIQUE_ID_PREFIX);
  }

  public void writeAttribute(FacesContext ctx, Writer out, String variableName, String attributeName)
      throws IOException {
    var value = getString(ctx, variableName);
    if (value != null) {
      HtmlUtils.escAttribute(out, attributeName, value);
    }
  }

  public void writeAttribute(FacesContext ctx, Writer out, String variableName) throws IOException {
    var value = getString(ctx, variableName);
    if (value != null) {
      HtmlUtils.escAttribute(out, variableName, value);
    }
  }

  public void formatAttribute(FacesContext ctx, Writer out, String variableName, String formatter) throws IOException {
    var value = getValue(ctx, variableName);
    if (value != null) {
      HtmlUtils.escAttribute(out, variableName, formatValue(ctx, value, formatter));
    }
  }

  public Iterable<?> getIterable(FacesContext ctx, String name) {
    var value = getValue(ctx, name);
    if (value == null) {
      return null;
    }
    return ObjectUtils.toIterable(value);
  }

  public Object getValue(FacesContext ctx, String name) {
    var value = getAttributes().get(name);

    if (value instanceof ValueExpression) {
      return ((ValueExpression) value).getValue(ctx.getELContext());
    }
    return value;
  }

  public Object getValueReq(FacesContext ctx, String name) throws IllegalStateException {
    var val = getValue(ctx, name);
    if (val == null) {
      throw failedGet("getValueReq", name);
    }
    return val;
  }

  // String

  public String getString(FacesContext ctx, String name) throws IllegalStateException {
    return doGetString(getValue(ctx, name), name, "getString");
  }

  public String getString(FacesContext ctx, String name, String ifNullOrInvalid) {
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

  public String getStringReq(FacesContext ctx, String name) throws IllegalStateException {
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

  public boolean getBool(FacesContext ctx, String name) throws IllegalStateException {
    var converted = doGetBool(getValue(ctx, name), name, "getBool");
    if (converted == null) {
      throw failedGet("getBool", name);
    }
    return converted;
  }

  public boolean getBool(FacesContext ctx, String name, boolean ifNullOrInvalid) {
    return getBoolOpt(ctx, name, Boolean.valueOf(ifNullOrInvalid));
  }

  public Boolean getBoolOpt(FacesContext ctx, String name) throws IllegalStateException {
    return doGetBool(getValue(ctx, name), name, "getBoolOpt");
  }

  public Boolean getBoolOpt(FacesContext ctx, String name, Boolean ifNullOrInvalid) {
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

  public int getInt(FacesContext ctx, String name) throws IllegalStateException {
    var converted = doGetInt(getValue(ctx, name), name, "getInt");
    if (converted == null) {
      throw failedGet("getInt", name);
    }
    return converted;
  }

  public int getInt(FacesContext ctx, String name, int ifNullOrInvalid) {
    return getIntOpt(ctx, name, Integer.valueOf(ifNullOrInvalid));
  }

  public Integer getIntOpt(FacesContext ctx, String name) throws IllegalStateException {
    return doGetInt(getValue(ctx, name), name, "getIntOpt");
  }

  public Integer getIntOpt(FacesContext ctx, String name, Integer ifNullOrInvalid) {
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

  public long getLong(FacesContext ctx, String name) throws IllegalStateException {
    var converted = doGetLong(getValue(ctx, name), name, "getLong");
    if (converted == null) {
      throw failedGet("getLong", name);
    }
    return converted;
  }

  public long getLong(FacesContext ctx, String name, long ifNullOrInvalid) {
    return getLongOpt(ctx, name, Long.valueOf(ifNullOrInvalid));
  }

  public Long getLongOpt(FacesContext ctx, String name) throws IllegalStateException {
    return doGetLong(getValue(ctx, name), name, "getLongOpt");
  }

  public Long getLongOpt(FacesContext ctx, String name, Long ifNullOrInvalid) {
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

  public double getDouble(FacesContext ctx, String name) throws IllegalStateException {
    var converted = doGetDouble(getValue(ctx, name), name, "getDouble");
    if (converted == null) {
      throw failedGet("getDouble", name);
    }
    return converted;
  }

  public double getDouble(FacesContext ctx, String name, double ifNullOrInvalid) {
    return getDoubleOpt(ctx, name, Double.valueOf(ifNullOrInvalid));
  }

  public Double getDoubleOpt(FacesContext ctx, String name) throws IllegalStateException {
    return doGetDouble(getValue(ctx, name), name, "getDoubleOpt");
  }

  public Double getDoubleOpt(FacesContext ctx, String name, Double ifNullOrInvalid) {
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

  public BigDecimal getDecimal(FacesContext ctx, String name) throws IllegalStateException {
    return doGetDecimal(getValue(ctx, name), name, "getDecimal");
  }

  public BigDecimal getDecimal(FacesContext ctx, String name, BigDecimal ifNullOrInvalid) {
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

  public BigDecimal getDecimalReq(FacesContext ctx, String name) throws IllegalStateException {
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

  public Duration getDuration(FacesContext ctx, String name) throws IllegalStateException {
    return doGetDuration(getValue(ctx, name), name, "getDuration");
  }

  public Duration getDuration(FacesContext ctx, String name, Duration ifNullOrInvalid) {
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

  public Duration getDurationReq(FacesContext ctx, String name) throws IllegalStateException {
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

  public <E extends Enum<E>> E getEnum(FacesContext ctx, String name, Class<E> type) throws IllegalStateException {
    Arguments.notNull(type);
    return doGetEnum(getValue(ctx, name), name, "getEnum", type);
  }

  public <E extends Enum<E>> E getEnum(FacesContext ctx, String name, Class<E> type, E ifNullOrInvalid) {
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

  public <E extends Enum<E>> E getEnumReq(FacesContext ctx, String name, Class<E> type) throws IllegalStateException {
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

  public static String toTaglibAttributes(Class<?> tagClass) {
    var tag = tagClass.getDeclaredAnnotation(Tag.class);
    Asserts.notNull(tag, "@com.appslandia.plum.facelet.Tag is required.");

    var sb = new TextBuilder();
    sb.appendln("  // @formatter:off");
    sb.appendln("  private static final Set<String> TAGLIB_ATTRS = CollectionUtils.unmodifiableSet(");

    var attributes = tag.attributes();

    for (var i = 0; i < attributes.length; i++) {
      var attribute = attributes[i];

      if (i < attributes.length - 1) {
        sb.appendln("    \"" + attribute.name() + "\",");
      } else {
        sb.appendln("    \"" + attribute.name() + "\"");
      }
    }

    sb.appendln("  );");
    sb.appendln("  // @formatter:on");
    sb.appendln();
    sb.appendln("  @Override");
    sb.appendln("  public Set<String> getTaglibAttributes() {");
    sb.appendln("    return TAGLIB_ATTRS;");
    sb.appendln("  }");
    sb.appendln();

    return sb.toString();
  }
}
