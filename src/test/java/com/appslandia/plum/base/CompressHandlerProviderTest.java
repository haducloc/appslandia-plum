// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.util.Enumeration;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.appslandia.plum.mocks.MockHttpServletRequest;
import com.appslandia.plum.mocks.MockServletContext;
import com.appslandia.plum.mocks.MockSessionCookieConfig;

/**
 *
 * @author Loc Ha
 *
 */
public class CompressHandlerProviderTest {

  private static final List<String> SUPPORTED_ENCODINGS = List.of("br", "gzip", "deflate");

  MockServletContext servletContext;

  @BeforeEach
  public void initServletContext() {
    servletContext = new MockServletContext(new MockSessionCookieConfig());
  }

  @Test
  public void test_missingHeader() {
    var request = newRequest();
    Assertions.assertNull(CompressHandlerProvider.resolveContentEncoding(request, SUPPORTED_ENCODINGS));
  }

  @Test
  public void test_nullHeaders() {
    var request = new MockHttpServletRequest(servletContext) {
      @Override
      public Enumeration<String> getHeaders(String name) {
        return null;
      }
    };
    request.setMethod("POST");
    Assertions.assertNull(CompressHandlerProvider.resolveContentEncoding(request, SUPPORTED_ENCODINGS));
  }

  @Test
  public void test_emptyAndUnsupportedEncodings() {
    assertEncoding(null, "");
    assertEncoding(null, "   ");
    assertEncoding(null, ", ,");
    assertEncoding(null, "zstd, compress");
    assertEncoding("gzip", "zstd, gzip");
  }

  @Test
  public void test_serverPriority() {
    assertEncoding("br", "gzip, deflate, br");
    assertEncoding("gzip", "deflate, gzip");
    assertEncoding("br", "gzip;q=0.5, br;q=0.5");
  }

  @Test
  public void test_qualityValues() {
    assertEncoding("gzip", "br;q=0.5, gzip;q=1");
    assertEncoding("deflate", "br;q=0, gzip;q=0.1, deflate;q=0.9");
    assertEncoding("br", "br;q=0.001");
    assertEncoding("gzip", "br;q=0.000, gzip;q=1.000");
    assertEncoding(null, "br;q=0, gzip;q=0, deflate;q=0");
  }

  @Test
  public void test_caseInsensitiveMatching() {
    assertEncoding("br", "GZIP, BR");
    assertEncoding("gzip", "BR;Q=0.5, GZIP;Q=1");
    var request = newRequest().setHeader("accept-encoding", "GZIP");
    Assertions.assertEquals("gzip", CompressHandlerProvider.resolveContentEncoding(request, SUPPORTED_ENCODINGS));
  }

  @Test
  public void test_wildcard() {
    assertEncoding("br", "*");
    assertEncoding(null, "*;q=0");
    assertEncoding("gzip", "br;q=0, *;q=1");
    assertEncoding("gzip", "br;q=0.1, *;q=1");
    assertEncoding("deflate", "br;q=0, gzip;q=0, *");
    assertEncoding(null, "br;q=0, gzip;q=0, deflate;q=0, *");
    assertEncoding("gzip", "BR;q=0, *");
    assertEncoding("gzip", "gzip;q=0.7, *;q=0.5");
    assertEncoding("gzip", "gzip;q=1, *;q=0");
  }

  @Test
  public void test_explicitMatchPreferredOnEqualQuality() {
    assertEncoding("gzip", "gzip, *");
    assertEncoding("deflate", "deflate;q=0.5, *;q=0.5");
    assertEncoding("gzip", "deflate;q=0.5, gzip;q=0.5, *;q=0.5");
  }

  @Test
  public void test_multipleHeaderValues() {
    assertEncoding("gzip", "br;q=0", "*;q=1");
    assertEncoding("br", "gzip;q=0.5", "br;q=1");
    assertEncoding("gzip", "br;q=0.2, deflate;q=0.1", "gzip;q=0.9");
  }

  @Test
  public void test_duplicateEncodingsUseHighestQuality() {
    assertEncoding("br", "br;q=0.2, BR;q=0.8, gzip;q=0.5");
    assertEncoding("br", "br;q=0.8", "BR;q=0.2, gzip;q=0.5");
    assertEncoding("gzip", "br;q=0, BR;q=0, *");
    assertEncoding("br", "*;q=0.1", "*;q=0.9, gzip;q=0.5");
  }

  @Test
  public void test_malformedEntries() {
    assertEncoding(null, ";");
    assertEncoding(null, ";;;");
    assertEncoding("gzip", ";, gzip");
    assertEncoding("gzip", ";q=1, gzip");
    assertEncoding("br", " , br , , gzip , ");
  }

  @Test
  public void test_invalidQualityValues() {
    for (var qValue : List.of("", "abc", "NaN", "Infinity", "-Infinity", "-0.1", "1.1", "1e309")) {
      assertEncoding(null, "br;q=" + qValue);
      assertEncoding("gzip", "br;q=" + qValue + ", gzip;q=0.5");
      assertEncoding("gzip", "br;q=" + qValue + ", *;q=1");
      assertEncoding(null, "*;q=" + qValue);
    }
    assertEncoding("gzip", "br;q=abc;q=1, gzip;q=0.5");
  }

  @Test
  public void test_numericFormatTolerance() {
    // Preserve the existing lenient parsing of finite numeric values within range.
    assertEncoding("gzip", "br;q=.5, gzip;q=0.6");
    assertEncoding("br", "br;q=0.1234, gzip;q=0.123");
  }

  @Test
  public void test_identityFallbackPolicy() {
    assertEncoding(null, "identity");
    assertEncoding(null, "identity;q=0");
    assertEncoding("gzip", "identity;q=0, gzip");
    assertEncoding("gzip", "identity;q=1, gzip;q=0.1");
    assertEncoding(null, "identity;q=0, *;q=0");
  }

  @Test
  public void test_emptySupportedEncodings() {
    var request = newRequest().setHeader("Accept-Encoding", "*");
    Assertions.assertNull(CompressHandlerProvider.resolveContentEncoding(request, List.of()));
    Assertions.assertNull(CompressHandlerProvider.resolveContentEncoding(request, List.of("identity")));
  }

  private MockHttpServletRequest newRequest() {
    var request = new MockHttpServletRequest(servletContext);
    request.setMethod("POST");
    return request;
  }

  private void assertEncoding(String expected, String... headerValues) {
    var request = newRequest().setHeaderValues("Accept-Encoding", headerValues);
    Assertions.assertEquals(expected, CompressHandlerProvider.resolveContentEncoding(request, SUPPORTED_ENCODINGS),
        String.join(" | ", headerValues));
  }
}
