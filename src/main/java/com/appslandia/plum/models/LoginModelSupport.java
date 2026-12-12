// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.models;

/**
 *
 * @author Loc Ha
 *
 */
public interface LoginModelSupport {

  String getLoginId();

  void setLoginId(String loginId);

  String getPassword();

  boolean isRememberMe();

  void setRememberMe(boolean rememberMe);
}
