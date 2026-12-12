// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.models;

import com.appslandia.common.converters.Converter;
import com.appslandia.common.validators.Email;
import com.appslandia.plum.base.BindField;

import jakarta.validation.constraints.NotNull;

/**
 *
 * @author Loc Ha
 *
 */
public class EmailLoginModel implements LoginModelSupport {

  @BindField(converter = Converter.STRING_LOWER)
  @NotNull
  @Email
  private String email;

  @NotNull
  private String password;

  private boolean rememberMe;

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  @Override
  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  @Override
  public boolean isRememberMe() {
    return rememberMe;
  }

  @Override
  public void setRememberMe(boolean rememberMe) {
    this.rememberMe = rememberMe;
  }

  @Override
  public String getLoginId() {
    return getEmail();
  }

  @Override
  public void setLoginId(String loginId) {
    setEmail(loginId);
  }
}
