// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.mocks;

import com.appslandia.common.crypto.MacSigner;
import com.appslandia.common.crypto.Signer;
import com.appslandia.plum.base.AuthTokenHandler;

/**
 *
 * @author Loc Ha
 *
 */
public class MockAuthTokenHandler extends AuthTokenHandler {

  final Signer codeVerifier = new MacSigner().setAlgorithm("HmacSHA256").setSecret(() -> "secret".getBytes());

  final Signer integritySigner = new MacSigner().setAlgorithm("HmacSHA256").setSecret(() -> "secret".getBytes());

  @Override
  protected Signer getCodeVerifier(String module, String purpose) {
    return codeVerifier;
  }

  @Override
  protected Signer getIntegritySigner(String module, String purpose) {
    return integritySigner;
  }
}
