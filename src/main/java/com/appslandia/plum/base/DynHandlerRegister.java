// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import com.appslandia.common.base.Language;
import com.appslandia.common.base.Out;
import com.appslandia.common.utils.Asserts;
import com.appslandia.common.utils.STR;
import com.appslandia.common.utils.SplitUtils;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;

/**
 *
 * @author Loc Ha
 *
 */
public abstract class DynHandlerRegister {

  protected abstract ModuleConfigProvider getModuleConfigProvider();

  /**
   * Returns the supported view patterns, for example: "*.jsp, *.xhtml".
   *
   */
  protected abstract String getSupportedViews();

  protected DynMultipartConfig getMultipartConfig() {
    return new DynMultipartConfig();
  }

  protected Class<? extends AppGlobalFilter> getAppGlobalFilter() {
    return AppGlobalFilter.class;
  }

  protected String getAppGlobalFilterName() {
    return "__AppGlobalFilter";
  }

  protected Class<? extends InitializerFilter> getInitializerFilter() {
    return InitializerFilter.class;
  }

  protected String getInitializerFilterName() {
    return "__InitializerFilter";
  }

  protected Class<? extends ContentHandlerFilter> getContentHandlerFilter() {
    return ContentHandlerFilter.class;
  }

  protected String getContentHandlerFilterName() {
    return "__ContentHandlerFilter";
  }

  protected Class<? extends ExecutorServlet> getExecutorServlet() {
    return ExecutorServlet.class;
  }

  protected String getExecutorServletName() {
    return "__ExecutorServlet";
  }

  protected void registerAppGlobalFilter(ServletContext ctx, boolean asyncSupported) {
    ctx.log(STR.fmt(
        "Registering filter '{}', filterName='{}', urlPatterns='/*', dispatcherTypes=DispatcherType.REQUEST, asyncSupported={}, isMatchAfter=false.",
        getAppGlobalFilter().getName(), getAppGlobalFilterName(), asyncSupported));

    new DynFilterRegistration().filterName(getAppGlobalFilterName()).filterClass(getAppGlobalFilter()).urlPatterns("/*")
        .dispatcherTypes(DispatcherType.REQUEST).asyncSupported(asyncSupported).isMatchAfter(false).registerTo(ctx);
  }

  protected void registerInitializerFilter(ServletContext ctx, boolean asyncSupported) {
    ctx.log(STR.fmt(
        "Registering filter '{}', filterName='{}', servletName='{}', dispatcherTypes=DispatcherType.REQUEST, asyncSupported={}, isMatchAfter=true.",
        getInitializerFilter().getName(), getInitializerFilterName(), getExecutorServletName(), asyncSupported));

    new DynFilterRegistration().filterName(getInitializerFilterName()).filterClass(getInitializerFilter())
        .servletNames(getExecutorServletName()).dispatcherTypes(DispatcherType.REQUEST).asyncSupported(asyncSupported)
        .isMatchAfter(true).registerTo(ctx);
  }

  protected void registerContentHandlerFilter(ServletContext ctx, boolean asyncSupported) {
    var views = SplitUtils.splitByComma(getSupportedViews());
    Asserts.hasElements(views, "No views configured.");

    ctx.log(STR.fmt(
        "Registering filter '{}', filterName='{}', servletName='{}', urlPatterns='{}*', dispatcherTypes=[REQUEST, ASYNC*], asyncSupported={}, isMatchAfter=true.",
        getContentHandlerFilter().getName(), getContentHandlerFilterName(), getExecutorServletName(),
        String.join(", ", views), asyncSupported));

    if (asyncSupported) {
      // REQUEST to ExecutorServlet + ASYNC to views
      new DynFilterRegistration().filterName(getContentHandlerFilterName()).filterClass(getContentHandlerFilter())
          .servletNames(getExecutorServletName()).servletDispatcherTypes(DispatcherType.REQUEST).urlPatterns(views)
          .urlDispatcherTypes(DispatcherType.ASYNC).asyncSupported(true).isMatchAfter(true).registerTo(ctx);

    } else {
      // REQUEST to ExecutorServlet only
      new DynFilterRegistration().filterName(getContentHandlerFilterName()).filterClass(getContentHandlerFilter())
          .servletNames(getExecutorServletName()).servletDispatcherTypes(DispatcherType.REQUEST).asyncSupported(false)
          .isMatchAfter(true).registerTo(ctx);
    }
  }

  protected void registerExecutorServlet(ServletContext ctx, boolean asyncSupported, boolean partSupported,
      String[] urlMappings) {
    var multipartConfig = partSupported ? getMultipartConfig() : null;

    ctx.log(STR.fmt("Registering servlet '{}', servletName='{}', multipartConfig={}, asyncSupported={}.",
        getExecutorServlet().getName(), getExecutorServletName(), multipartConfig, asyncSupported));

    new DynServletRegistration().servletName(getExecutorServletName()).servletClass(getExecutorServlet())
        .urlPatterns(urlMappings).multipartConfig(multipartConfig).asyncSupported(asyncSupported).registerTo(ctx);
  }

  protected void registerDeclaredRoles(ServletContext ctx, Set<String> declaredRoles) {
    if (declaredRoles != null) {
      ctx.declareRoles(declaredRoles.toArray(String[]::new));
    }
  }

  public void initServletContext(ServletContext ctx, Set<Class<?>> controllers) throws ServletException {
    // MVC Mappings
    Set<String> urlMappings = new TreeSet<>();

    // Home
    urlMappings.add("");

    var moduleConfigProvider = getModuleConfigProvider();
    for (var entry : moduleConfigProvider.getModuleConfigs().entrySet()) {

      // Exclude ModuleConfig.MODULE_NONE (__none)
      if (ModuleConfig.MODULE_NONE.equals(entry.getKey())) {
        continue;
      }
      var moduleConfig = entry.getValue();

      // /{language}
      for (Language language : moduleConfig.getLanguages()) {

        urlMappings.add(STR.fmt("/{}", language.getId()));
        urlMappings.add(STR.fmt("/{}/", language.getId()));
      }

      for (Class<?> controllerClass : controllers) {
        if (controllerClass.getDeclaredAnnotation(Removed.class) != null) {
          continue;
        }
        var controller = ActionDescUtils.getController(controllerClass);

        // /{controller}/*
        urlMappings.add(STR.fmt("/{}/*", controller));

        // /{language}/{controller}/*
        for (Language language : moduleConfig.getLanguages()) {
          urlMappings.add(STR.fmt("/{}/{}/*", language.getId(), controller));
        }
      }
    }

    var asyncSupported = hasAction(m -> m.getDeclaredAnnotation(EnableAsync.class) != null, controllers);
    var partSupported = hasAction(m -> m.getDeclaredAnnotation(EnablePart.class) != null, controllers);

    registerAppGlobalFilter(ctx, asyncSupported);
    registerInitializerFilter(ctx, asyncSupported);
    registerContentHandlerFilter(ctx, asyncSupported);
    registerExecutorServlet(ctx, asyncSupported, partSupported, urlMappings.toArray(String[]::new));
  }

  protected static void scanActions(Predicate<Method> matcher, BiPredicate<Class<?>, Method> consumer,
      Set<Class<?>> controllers) {

    for (Class<?> controllerClass : controllers) {
      if (controllerClass.getDeclaredAnnotation(Removed.class) != null) {
        continue;
      }

      for (Method actionMethod : controllerClass.getMethods()) {
        if (!ActionDescUtils.isActionMethod(actionMethod) || actionMethod.getDeclaredAnnotation(Removed.class) != null
            || (matcher != null && !matcher.test(actionMethod))) {
          continue;
        }

        var stopped = consumer.test(controllerClass, actionMethod);
        if (stopped) {
          return;
        }
      }
    }
  }

  protected static boolean hasAction(Predicate<Method> matcher, Set<Class<?>> controllers) {
    final var out = new Out<Boolean>();
    scanActions(matcher, (controllerClass, actionMethod) -> {
      out.value = true;
      return true;
    }, controllers);
    return Boolean.TRUE.equals(out.value);
  }
}
