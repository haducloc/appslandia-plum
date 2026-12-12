// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.Charset;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

/**
 *
 * @author Loc Ha
 *
 */
public abstract class FinishableResponseWrapper extends HttpServletResponseWrapper {

  public FinishableResponseWrapper(HttpServletResponse response) {
    super(response);
  }

  public abstract void finishResponse() throws IOException;

  /**
   * Releases resources without writing additional response data.
   */
  public abstract void releaseResources() throws IOException;

  // Reset the writer's internal buffer without flushing pending data.

  protected static class ResettablePrintWriter extends PrintWriter {

    private final OutputStream dest;
    private final Charset charset;
    private final boolean buffered;

    public ResettablePrintWriter(OutputStream dest, String encoding, boolean buffered) {
      this(dest, Charset.forName(encoding), buffered);
    }

    private ResettablePrintWriter(OutputStream dest, Charset charset, boolean buffered) {
      super(newWriter(dest, charset, buffered), true);

      this.dest = dest;
      this.charset = charset;
      this.buffered = buffered;
    }

    private static Writer newWriter(OutputStream dest, Charset charset, boolean buffered) {
      var writer = new OutputStreamWriter(dest, charset);
      return buffered ? new BufferedWriter(writer) : writer;
    }

    public void resetBuffer() {
      synchronized (lock) {
        out = newWriter(dest, charset, buffered);
        clearError();
      }
    }
  }
}
