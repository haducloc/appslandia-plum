// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.defaults;

import com.appslandia.common.crypto.Digester;
import com.appslandia.common.crypto.Signer;
import com.appslandia.plum.remme.RemMeTokenHandler;

import jakarta.enterprise.context.ApplicationScoped;

/**
 *
 * @author Loc Ha
 *
 */
@ApplicationScoped
public class DefaultRemMeTokenHandler extends RemMeTokenHandler {

  @Override
  protected Digester getTokenVerifier(String module, String purpose) {
    throw new UnsupportedOperationException("DefaultRemMeTokenHandler.getTokenVerifier(module, purpose).");
  }

  @Override
  protected Signer getIntegritySigner(String module, String purpose) {
    throw new UnsupportedOperationException("DefaultRemMeTokenHandler.getIntegritySigner(module, purpose).");
  }
}
