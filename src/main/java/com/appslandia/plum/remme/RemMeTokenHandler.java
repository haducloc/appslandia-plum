// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.remme;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.appslandia.common.base.BinaryEncoder;
import com.appslandia.common.base.Out;
import com.appslandia.common.crypto.Digester;
import com.appslandia.common.crypto.Signer;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.Asserts;
import com.appslandia.common.utils.DateUtils;
import com.appslandia.common.utils.StringUtils;
import com.appslandia.plum.base.AuthResult;
import com.appslandia.plum.base.SeriesToken;

import jakarta.inject.Inject;

/**
 *
 * @author Loc Ha
 *
 */
public abstract class RemMeTokenHandler {

  public static final String PURPOSE_REMEMBER_ME = "remember_me";

  @Inject
  protected RemMeConfig remMeConfig;

  @Inject
  protected RemMeTokenManager remMeTokenManager;

  protected UUID generateSeries() {
    return UUID.randomUUID();
  }

  protected abstract Digester getTokenVerifier(String module, String purpose);

  protected abstract Signer getIntegritySigner(String module, String purpose);

  public SeriesToken saveToken(String module, String identity, String clientBoundData, int expiresInSec) {
    Arguments.notNull(module);
    Arguments.notNull(identity);
    Arguments.isTrue(expiresInSec > 0);

    identity = identity.toLowerCase(Locale.ROOT);

    // RemMeToken
    var remMeToken = new RemMeToken();
    var series = generateSeries();
    remMeToken.setSeries(series);

    var clearToken = remMeConfig.getTokenGenerator(module).generate();
    var tokenHash = getTokenVerifier(module, PURPOSE_REMEMBER_ME).digestUtf8(clearToken);
    remMeToken.setTokenHash(tokenHash);

    remMeToken.setModule(module);
    remMeToken.setIdentity(identity);

    var issuedAtUtc = Instant.now();
    var expiresAtUtc = issuedAtUtc.plusSeconds(expiresInSec);
    var integrityData = getIntegrityData(module, identity, series, clientBoundData, issuedAtUtc, expiresAtUtc);

    var integrityHash = getIntegritySigner(module, PURPOSE_REMEMBER_ME).sign(integrityData);
    remMeToken.setIntegrityHash(integrityHash);

    remMeToken.setIssuedAtUtc(issuedAtUtc);
    remMeToken.setExpiresAtUtc(expiresAtUtc);

    // Save Token
    remMeTokenManager.insert(remMeToken);

    return new SeriesToken().setSeries(remMeToken.getSeries()).setToken(clearToken);
  }

  public RemMeToken verifyToken(String module, UUID series, String token, String clientBoundData,
      Out<String> invalidCode) {

    Arguments.notNull(module);
    Arguments.notNull(series);
    Arguments.notNull(token);
    Arguments.notNull(invalidCode);

    // RemMeToken
    var remMeToken = remMeTokenManager.load(series);

    if (remMeToken == null) {
      invalidCode.value = AuthResult.TOKEN_INVALID;
      return null;
    }
    Asserts.isTrue(remMeToken.getModule().equals(module), "module is mismatched.");

    // Token
    if (!getTokenVerifier(module, PURPOSE_REMEMBER_ME).verifyUtf8(token, remMeToken.getTokenHash())) {
      invalidCode.value = AuthResult.TOKEN_COMPROMISED;
      return remMeToken;
    }

    // ExpiresAtUtc
    if (DateUtils.between(remMeToken.getExpiresAtUtc(), Instant.now()).toMillis() >= remMeConfig
        .getRemMeExpiryLeewayMs(module)) {
      invalidCode.value = AuthResult.TOKEN_EXPIRED;
      return remMeToken;
    }

    // Integrity
    var integrityData = getIntegrityData(module, remMeToken.getIdentity(), remMeToken.getSeries(), clientBoundData,
        remMeToken.getIssuedAtUtc(), remMeToken.getExpiresAtUtc());

    if (!getIntegritySigner(module, PURPOSE_REMEMBER_ME).verify(integrityData, remMeToken.getIntegrityHash())) {
      invalidCode.value = AuthResult.TOKEN_INVALID;
      return remMeToken;
    }

    return remMeToken;
  }

  public String reissueToken(String module, String identity, UUID series, String clientBoundData, Instant issuedAtUtc,
      int expiresInSec) {

    Arguments.notNull(module);
    Arguments.notNull(identity);
    Arguments.notNull(series);
    Arguments.notNull(issuedAtUtc);
    Arguments.isTrue(expiresInSec >= 0);

    identity = identity.toLowerCase(Locale.ROOT);

    // Token
    var clearToken = remMeConfig.getTokenGenerator(module).generate();
    var tokenHash = getTokenVerifier(module, PURPOSE_REMEMBER_ME).digestUtf8(clearToken);

    // Integrity
    var expiresAtUtc = issuedAtUtc.plusSeconds(expiresInSec);

    var integrityData = getIntegrityData(module, identity, series, clientBoundData, issuedAtUtc, expiresAtUtc);
    var integrityHash = getIntegritySigner(module, PURPOSE_REMEMBER_ME).sign(integrityData);

    remMeTokenManager.update(series, tokenHash, integrityHash, issuedAtUtc, expiresAtUtc);
    return clearToken;
  }

  protected byte[] getIntegrityData(String module, String identity, UUID series, String clientBoundData,
      Instant issuedAtUtc, Instant expiresAtUtc) {

    var capacity = StringUtils.computeLength(module, identity, clientBoundData) + 128;

    return new BinaryEncoder(capacity).writeString(module).writeString(identity).writeUuid(series)
        .writeString(clientBoundData).writeInstant(issuedAtUtc).writeInstant(expiresAtUtc).toByteArray();
  }

  public void remove(UUID series) {
    remMeTokenManager.remove(series);
  }

  public void removeAll(String identity) {
    remMeTokenManager.removeAll(identity);
  }
}
