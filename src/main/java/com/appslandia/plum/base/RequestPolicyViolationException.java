// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.util.List;
import java.util.Map;

/**
 *
 * @author Loc Ha
 *
 */
public class RequestPolicyViolationException extends BadRequestException {
  private static final long serialVersionUID = 1L;

  public RequestPolicyViolationException(String devMessage) {
    super(devMessage);
  }

  public RequestPolicyViolationException(String devMessage, String titleKey, ResKey detailKey) {
    super(devMessage, titleKey, detailKey);
  }

  public RequestPolicyViolationException(String devMessage, Throwable cause, String titleKey, ResKey detailKey) {
    super(devMessage, cause, titleKey, detailKey);
  }

  public RequestPolicyViolationException(String devMessage, String titleKey, ResKey detailKey, String type,
      Map<String, List<String>> errors, Map<String, Object> exts) {
    super(devMessage, titleKey, detailKey, type, errors, exts);
  }

  public RequestPolicyViolationException(String devMessage, Throwable cause, String titleKey, ResKey detailKey,
      String type, Map<String, List<String>> errors, Map<String, Object> exts) {
    super(devMessage, cause, titleKey, detailKey, type, errors, exts);
  }
}
