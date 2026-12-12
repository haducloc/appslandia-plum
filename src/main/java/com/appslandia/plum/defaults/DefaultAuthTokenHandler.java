// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.defaults;

import com.appslandia.common.crypto.Signer;
import com.appslandia.plum.base.AuthTokenHandler;

import jakarta.enterprise.context.ApplicationScoped;

/**
 *
 * @author Loc Ha
 *
 */
@ApplicationScoped
public class DefaultAuthTokenHandler extends AuthTokenHandler {

  @Override
  protected Signer getCodeVerifier(String module, String family) {
    throw new UnsupportedOperationException("DefaultAuthTokenHandler.getCodeVerifier(module, family).");
  }

  @Override
  protected Signer getIntegritySigner(String module, String family) {
    throw new UnsupportedOperationException("DefaultAuthTokenHandler.getIntegritySigner(module, family).");
  }
}
