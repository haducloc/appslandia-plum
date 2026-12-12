// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import com.appslandia.common.base.Out;
import com.appslandia.common.utils.Asserts;
import com.appslandia.plum.models.LoginModelSupport;
import com.appslandia.plum.results.RedirectResult;
import com.appslandia.plum.results.ViewResult;
import com.appslandia.plum.utils.ServletUtils;

import jakarta.inject.Inject;
import jakarta.security.enterprise.credential.UsernamePasswordCredential;
import jakarta.security.enterprise.identitystore.CredentialValidationResult.Status;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Provides common login, reauthentication, and logout functionality for authentication modules sharing a single
 * authentication context.
 *
 * @param <M> the login model type
 *
 * @author Loc Ha
 *
 */
public abstract class LoginControllerBase<M extends LoginModelSupport> extends ControllerBase {

  @Inject
  protected AppLogger logger;

  @Inject
  protected AppConfig appConfig;

  @Inject
  protected ModelBinder modelBinder;

  @Inject
  protected AuthContext authContext;

  protected abstract M createLoginModel();

  /**
   * Initializes the login model for an unauthenticated user.
   *
   * @param model the login model
   */
  protected void initializeLoginModel(M model) {
  }

  protected abstract ActionResult redirectAfterLogin();

  protected abstract ActionResult redirectAfterLogout();

  protected ActionResult redirectToModuleHome(String module) {
    var uri = appConfig.getHomeUri(module);
    Asserts.notNull(uri, "Home URI is not configured for module: {}", module);
    return RedirectResult.fromRelativeUri(uri, null);
  }

  protected ActionResult handleLoggedIn(HttpActionRequest request, RequestContext context,
      AuthPrincipal currentPrincipal) {

    if (!context.getModule().equals(currentPrincipal.getModule())) {
      return redirectToModuleHome(currentPrincipal.getModule());
    }

    if (!request.isParamTrue(ServletUtils.PARAM_REAUTHENTICATION)) {
      return redirectToModuleHome(context.getModule());
    }
    return handleReauthentication(request, context, currentPrincipal);
  }

  protected ActionResult handleReauthentication(HttpActionRequest request, RequestContext context,
      AuthPrincipal currentPrincipal) {
    return null;
  }

  @HttpGetPost
  @EnableCsrf
  public ActionResult login(HttpActionRequest request, HttpServletResponse response, RequestContext requestContext)
      throws Exception {

    final var currentPrincipal = request.getUserPrincipal();
    if (currentPrincipal != null) {

      var result = handleLoggedIn(request, requestContext, currentPrincipal);
      if (result != null) {
        return result;
      }
    }

    final var reauthentication = (currentPrincipal != null) && request.isParamTrue(ServletUtils.PARAM_REAUTHENTICATION);
    var model = createLoginModel();

    // GET or HEAD
    if (request.isGetOrHead()) {

      if (reauthentication) {

        // Preserve the existing identity and remember-me preference.
        model.setLoginId(currentPrincipal.getName());
        model.setRememberMe(currentPrincipal.isRememberMe());

      } else {

        // Initialize the login model for an unauthenticated user.
        initializeLoginModel(model);
      }

      request.setModel(model);
      return ViewResult.DEFAULT;
    }

    // POST
    modelBinder.bindModel(request, model);

    // Reject invalid form submissions.
    if (!request.getModelState().isValid()) {
      request.setModel(model);
      return ViewResult.DEFAULT;
    }

    // Reauthentication must verify the existing authenticated identity.
    // Reject attempts to authenticate a different identity.
    if (reauthentication) {
      request.assertTrue(currentPrincipal.getName().equalsIgnoreCase(model.getLoginId()),
          "The login ID cannot be changed during reauthentication.");
    }

    try {

      // Use the existing principal as the authoritative source of the
      // login ID and remember-me preference during reauthentication.
      var loginId = reauthentication ? currentPrincipal.getName() : model.getLoginId();
      var rememberMe = reauthentication ? currentPrincipal.isRememberMe() : model.isRememberMe();

      var appCredential = new UsernamePasswordCredential(loginId, model.getPassword());

      // Validate credentials before removing the existing authentication
      // context so invalid credentials do not terminate the current login.
      if (reauthentication) {

        var authResult = this.authContext.validate(appCredential, requestContext.getModule());
        Asserts.isTrue(authResult.getStatus() != Status.NOT_VALIDATED);

        // Preserve the existing authentication context if validation fails.
        if (authResult.getStatus() != Status.VALID) {
          request.addError(request.resolveError(authResult));

          request.setModel(model);
          return ViewResult.DEFAULT;
        }

        // Clear the existing container authentication only after
        // successful credential validation.
        request.logout();
      }

      var invalidCode = new Out<String>();

      var authParams = new AuthParameters().module(requestContext.getModule()).credential(appCredential)
          .rememberMe(rememberMe).reauthentication(reauthentication);

      // Establish a new authentication context through the container.
      var authSuccess = this.authContext.authenticate(request, response, authParams, invalidCode);

      // Authentication failed?
      if (!authSuccess) {
        request.addError(request.resolveError(invalidCode.get()));

        request.setModel(model);
        return ViewResult.DEFAULT;
      }

      // Redirect to the requested internal URL after successful authentication.
      var returnUrl = request.getReturnUrl();
      if (returnUrl != null && request.isInternalUrl(returnUrl)) {

        response.sendRedirect(response.encodeRedirectURL(returnUrl));
        return ActionResult.EMPTY;
      }

      // Redirect to the default destination after successful authentication.
      return redirectAfterLogin();

    } catch (Exception ex) {
      logger.error(ex);
      request.addError(request.resolveError(ex));

      request.setModel(model);
      return ViewResult.DEFAULT;
    }
  }

  @HttpGetPost
  @EnableCsrf
  public ActionResult logout(HttpActionRequest request, HttpServletResponse response, RequestContext requestContext)
      throws Exception {
    var currentPrincipal = request.getUserPrincipal();

    // Prevent logout through a different authentication module.
    if (currentPrincipal != null && !requestContext.getModule().equals(currentPrincipal.getModule())) {
      return redirectToModuleHome(currentPrincipal.getModule());
    }

    // Terminate the current authentication session.
    request.signOut();

    // Redirect to the default destination after logout.
    return redirectAfterLogout();
  }
}
