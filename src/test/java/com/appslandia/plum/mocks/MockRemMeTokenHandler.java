// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.mocks;

import com.appslandia.common.crypto.Digester;
import com.appslandia.common.crypto.DigesterImpl;
import com.appslandia.common.crypto.MacSigner;
import com.appslandia.common.crypto.Signer;
import com.appslandia.plum.remme.RemMeTokenHandler;

/**
 *
 * @author Loc Ha
 *
 */
public class MockRemMeTokenHandler extends RemMeTokenHandler {

  final Digester tokenVerifier = new DigesterImpl("SHA256");

  final Signer integritySigner = new MacSigner().setAlgorithm("HmacSHA256").setSecret(() -> "secret".getBytes());

  @Override
  protected Digester getTokenVerifier(String module, String purpose) {
    return tokenVerifier;
  }

  @Override
  protected Signer getIntegritySigner(String module, String purpose) {
    return integritySigner;
  }
}
