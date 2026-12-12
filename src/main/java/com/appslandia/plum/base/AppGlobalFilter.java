// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.io.IOException;

import com.appslandia.common.base.UncheckedException;
import com.appslandia.common.utils.Asserts;
import com.appslandia.plum.base.AppLogger.LogLevel;
import com.appslandia.plum.utils.ServletUtils;

import jakarta.inject.Inject;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public class AppGlobalFilter extends HttpFilter {
  private static final long serialVersionUID = 1L;

  @Inject
  protected AppConfig appConfig;

  @Inject
  protected AppLogger appLogger;

  @Inject
  @AccessLog
  protected AppLogger accessLogger;

  @Inject
  protected ExceptionHandler exceptionHandler;

  @Inject
  protected HeaderPolicyProvider headerPolicyProvider;

  @Inject
  protected ModuleConfigProvider moduleConfigProvider;

  @Inject
  protected RequestContextParser requestContextParser;

  @Inject
  protected InitialRequestGuard initialRequestGuard;

  @Inject
  protected HttpSessionIdDigester httpSessionIdDigester;

  @Override
  protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Asserts.isTrue(request.getDispatcherType() == DispatcherType.REQUEST);

    if (appConfig.isEnableDebug()) {
      appLogger.trace(">>>>> Executing AppGlobalFilter (id={}, uri={})", request.getRequestId(),
          request.getRequestURI());
    }

    final var start = System.nanoTime();
    final var requestContext = requestContextParser.initRequestContext(request, response);
    final var actionDesc = requestContext.getActionDesc();

    try {
      // Header Policies
      headerPolicyProvider.getHeaderPolicies().forEach(p -> {
        if (p.matches(requestContext.getHandlingPath())) {
          p.writePolicy(request, response, requestContext);
        }
      });

      // Vary
      if (actionDesc != null) {
        var moduleConfig = moduleConfigProvider.getModuleConfig(requestContext.getModule());
        if (moduleConfig.isMultiLanguages()) {
          response.addHeader("Vary", "Accept-Language");
        }
        if (actionDesc.getEnableCompress() != null) {
          response.addHeader("Vary", "Accept-Encoding");
        }
        if (actionDesc.getEnableCors() != null) {
          response.addHeader("Vary", "Origin");
        }
      }

      // DEBUG
      if (appConfig.isEnableDebug()) {
        ServletUtils.testErrorStatus(request, "__test_error_status");
      }

      // Request validation
      validateRequest(request);

      // Initial Request Guard
      if (!initialRequestGuard.allowRequest(request, requestContext)) {
        throw new ForbiddenException(requestContext.res(Resources.ERROR_FORBIDDEN));
      }

      // Next filter
      chain.doFilter(request, response);

    } catch (Exception ex) {
      var handleEx = (ex instanceof UncheckedException uncheckedEx) ? uncheckedEx.getCause() : ex;
      exceptionHandler.handleException(request, response, handleEx);

    } finally {
      if (accessLogger.isLoggable(LogLevel.INFO)) {
        if (request.isAsyncStarted()) {
          registerAsyncAccessLog(request, response, requestContext, start);
        } else {
          logAccess(request, response, requestContext, start, false);
        }
      }
    }
  }

  protected void registerAsyncAccessLog(HttpServletRequest request, HttpServletResponse response,
      RequestContext requestContext, long start) {

    request.getAsyncContext().addListener(new AsyncListener() {

      @Override
      public void onComplete(AsyncEvent event) throws IOException {
        logAccess(request, response, requestContext, start, true);
      }

      @Override
      public void onTimeout(AsyncEvent event) throws IOException {
      }

      @Override
      public void onError(AsyncEvent event) throws IOException {
      }

      @Override
      public void onStartAsync(AsyncEvent event) throws IOException {
      }
    });
  }

  protected void logAccess(HttpServletRequest request, HttpServletResponse response, RequestContext requestContext,
      long start, boolean async) {

    var durationMs = (System.nanoTime() - start) / 1_000_000;
    var actionDesc = requestContext.getActionDesc();
    var controller = (actionDesc != null) ? actionDesc.getController() : null;
    var action = (actionDesc != null) ? actionDesc.getAction() : null;

    var problem = (Problem) request.getAttribute(Problem.class.getName());
    var status = (problem != null) ? problem.getStatus() : response.getStatus();
    var userAgent = ServletUtils.getNormUserAgent(request);
    var sessionIdDigest = httpSessionIdDigester.getSessionIdDigest(request);

    // @formatter:off
    accessLogger.info(String.format(
        "HTTP %s %s | status=%d | duration=%d ms | module=%s | language=%s | controller=%s | action=%s | async=%b | client-ip=%s | sessionId=%s | traceId=%s | remote-user=%s | client-ua=%s",
        request.getMethod(),
        requestContext.getHandlingPath(),
        status,
        durationMs,
        requestContext.getModule(),
        requestContext.getLanguageId(),
        controller,
        action,
        async,
        requestContext.getClientIp(),
        sessionIdDigest,
        requestContext.getTraceId(),
        request.getRemoteUser(),
        userAgent
        ));
    // @formatter:on
  }

  protected void validateRequest(HttpServletRequest request) throws RequestPolicyViolationException {
    validateContentLength(request);
    validateQueryString(request);
    validateHeaders(request);
    validateCookies(request);
    validateParameters(request);
  }

  protected void validateContentLength(HttpServletRequest request) throws RequestPolicyViolationException {
    var maxContentLength = appConfig.getLong(AppConfig.CONFIG_MAX_CONTENT_LENGTH);
    var contentLength = request.getContentLengthLong();

    if (exceedsLimit(contentLength, maxContentLength)) {
      throw new RequestPolicyViolationException("Request content length exceeds the maximum allowed length.");
    }
  }

  protected void validateQueryString(HttpServletRequest request) throws RequestPolicyViolationException {
    var queryString = request.getQueryString();
    var maxQueryStringLength = appConfig.getInt(AppConfig.CONFIG_MAX_QUERY_STRING_LENGTH);

    if (queryString != null && exceedsLimit(queryString.length(), maxQueryStringLength)) {
      throw new RequestPolicyViolationException("Query string exceeds the maximum allowed length.");
    }
  }

  protected void validateParameters(HttpServletRequest request) throws RequestPolicyViolationException {
    var maxParameterNameLength = appConfig.getInt(AppConfig.CONFIG_MAX_PARAMETER_NAME_LENGTH);
    var maxParameterValueLength = appConfig.getInt(AppConfig.CONFIG_MAX_PARAMETER_VALUE_LENGTH);
    var maxParameterValues = appConfig.getInt(AppConfig.CONFIG_MAX_PARAMETER_VALUES);
    var maxParameterCount = appConfig.getInt(AppConfig.CONFIG_MAX_PARAMETER_COUNT);

    var parameterCount = 0L;

    for (var entry : request.getParameterMap().entrySet()) {
      var name = entry.getKey();
      var values = entry.getValue();

      // Parameter name length
      if (exceedsLimit(name.length(), maxParameterNameLength)) {
        throw new RequestPolicyViolationException("Request parameter name exceeds the maximum allowed length.");
      }

      // Parameter array size
      if (exceedsLimit(values.length, maxParameterValues)) {
        throw new RequestPolicyViolationException("Request parameter contains too many values.");
      }

      // Total parameter count
      parameterCount += values.length;

      if (exceedsLimit(parameterCount, maxParameterCount)) {
        throw new RequestPolicyViolationException("Request contains too many parameters.");
      }

      // Individual parameter value length
      for (var value : values) {
        if (exceedsLimit(value.length(), maxParameterValueLength)) {
          throw new RequestPolicyViolationException("Request parameter value exceeds the maximum allowed length.");
        }
      }
    }
  }

  protected void validateHeaders(HttpServletRequest request) throws RequestPolicyViolationException {
    var maxHeaderNameLength = appConfig.getInt(AppConfig.CONFIG_MAX_HEADER_NAME_LENGTH);
    var maxHeaderValueLength = appConfig.getInt(AppConfig.CONFIG_MAX_HEADER_VALUE_LENGTH);
    var maxHeaderValues = appConfig.getInt(AppConfig.CONFIG_MAX_HEADER_VALUES);
    var maxHeaderCount = appConfig.getInt(AppConfig.CONFIG_MAX_HEADER_COUNT);

    var headerCount = 0L;

    var names = request.getHeaderNames();
    if (names == null) {
      return;
    }

    while (names.hasMoreElements()) {
      var name = names.nextElement();

      // Header name length
      if (exceedsLimit(name.length(), maxHeaderNameLength)) {
        throw new RequestPolicyViolationException("Request header name exceeds the maximum allowed length.");
      }

      var values = request.getHeaders(name);
      var valueCount = 0L;

      while (values.hasMoreElements()) {
        var value = values.nextElement();

        // Header value count
        valueCount++;
        if (exceedsLimit(valueCount, maxHeaderValues)) {
          throw new RequestPolicyViolationException("Request header contains too many values.");
        }

        // Total header count
        headerCount++;
        if (exceedsLimit(headerCount, maxHeaderCount)) {
          throw new RequestPolicyViolationException("Request contains too many headers.");
        }

        // Individual header value length
        if (exceedsLimit(value.length(), maxHeaderValueLength)) {
          throw new RequestPolicyViolationException("Request header value exceeds the maximum allowed length.");
        }
      }
    }
  }

  protected void validateCookies(HttpServletRequest request) throws RequestPolicyViolationException {
    var maxCookieNameLength = appConfig.getInt(AppConfig.CONFIG_MAX_COOKIE_NAME_LENGTH);
    var maxCookieValueLength = appConfig.getInt(AppConfig.CONFIG_MAX_COOKIE_VALUE_LENGTH);
    var maxCookieCount = appConfig.getInt(AppConfig.CONFIG_MAX_COOKIE_COUNT);

    var cookies = request.getCookies();
    if (cookies == null) {
      return;
    }

    // Total cookie count
    if (exceedsLimit(cookies.length, maxCookieCount)) {
      throw new RequestPolicyViolationException("Request contains too many cookies.");
    }

    for (var cookie : cookies) {
      var name = cookie.getName();
      var value = cookie.getValue();

      // Cookie name length
      if (exceedsLimit(name.length(), maxCookieNameLength)) {
        throw new RequestPolicyViolationException("Request cookie name exceeds the maximum allowed length.");
      }

      // Cookie value length
      if (value != null && exceedsLimit(value.length(), maxCookieValueLength)) {
        throw new RequestPolicyViolationException("Request cookie value exceeds the maximum allowed length.");
      }
    }
  }

  private static boolean exceedsLimit(long length, long limit) {
    return (limit > 0) && (length > limit);
  }
}
