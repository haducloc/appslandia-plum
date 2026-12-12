// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;

import com.aayushatharva.brotli4j.Brotli4jLoader;
import com.aayushatharva.brotli4j.encoder.BrotliOutputStream;
import com.aayushatharva.brotli4j.encoder.Encoder;
import com.appslandia.common.base.MemoryStream;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public class BrotliResponseWrapper extends FinishableResponseWrapper {

  static {
    Brotli4jLoader.ensureAvailability();
  }

  final HttpServletResponse originalResponse;
  final int threshold;
  final MemoryStream buffer;
  final BrotliOptions options;

  private ThresholdBrotliServletOutputStream outStream;
  private ResettablePrintWriter outWriter;
  private Boolean usedWriter;
  private boolean finished;

  public BrotliResponseWrapper(HttpServletResponse response, int threshold, MemoryStream buffer) {
    this(response, threshold, buffer, BrotliOptions.DEFAULT);
  }

  public BrotliResponseWrapper(HttpServletResponse response, int threshold, MemoryStream buffer,
      BrotliOptions options) {
    super(response);
    originalResponse = response;
    this.threshold = threshold;
    this.buffer = buffer;
    this.options = options;
  }

  @Override
  public ServletOutputStream getOutputStream() throws IOException {
    if (Boolean.TRUE.equals(usedWriter)) {
      throw new IllegalStateException("getWriter has been called on this response.");
    }
    if (outStream == null) {
      outStream = new ThresholdBrotliServletOutputStream();
      usedWriter = Boolean.FALSE;
    }
    return outStream;
  }

  @Override
  public PrintWriter getWriter() throws IOException {
    if (Boolean.FALSE.equals(usedWriter)) {
      throw new IllegalStateException("getOutputStream has been called on this response.");
    }
    if (outWriter == null) {
      if (outStream == null) {
        outStream = new ThresholdBrotliServletOutputStream();
      }
      outWriter = new ResettablePrintWriter(outStream, originalResponse.getCharacterEncoding(), false);
      usedWriter = Boolean.TRUE;
    }
    return outWriter;
  }

  @Override
  public void setContentLength(int len) {
  }

  @Override
  public void setContentLengthLong(long len) {
  }

  @Override
  public void finishResponse() throws IOException {
    if (finished) {
      return;
    }
    finished = true;

    if (outWriter != null) {
      outWriter.flush();
    }
    if (outStream != null) {
      outStream.finish();
    } else {
      originalResponse.flushBuffer();
    }
  }

  @Override
  public void resetBuffer() {
    originalResponse.resetBuffer();

    try {
      if (outStream != null) {
        outStream.resetBuffer();
      }
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    } finally {
      if (outWriter != null) {
        outWriter.resetBuffer();
      }
      buffer.reset();
      finished = false;
    }
  }

  @Override
  public void reset() {
    originalResponse.reset();

    try {
      releaseResources();
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    } finally {
      outWriter = null;
      outStream = null;
      usedWriter = null;

      buffer.reset();
      finished = false;
    }
  }

  @Override
  public void releaseResources() throws IOException {
    finished = true;

    if (outStream != null) {
      outStream.releaseResources();
    }
  }

  private class ThresholdBrotliServletOutputStream extends ServletOutputStream {

    private static final int STATE_BUFFERING = 0;
    private static final int STATE_BROTLI = 1;
    private static final int STATE_PLAIN = 2;

    final ServletOutputStream originalOut;
    private int state = STATE_BUFFERING;

    private BrotliOutputStream brotliOut;
    private DiscardableOutputStream brotliDest;
    private boolean finished;

    public ThresholdBrotliServletOutputStream() throws IOException {
      originalOut = originalResponse.getOutputStream();
    }

    @Override
    public void write(int b) throws IOException {
      byte[] one = { (byte) b };
      write(one, 0, 1);
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
      if (finished) {
        throw new IOException("Attempt to write after finish()");
      }
      if (len == 0) {
        return;
      }

      if (state == STATE_BUFFERING) {
        if (buffer.length() + len >= threshold) {
          switchToBrotli();
          writeToActiveStream(b, off, len);
        } else {
          buffer.write(b, off, len);
        }
        return;
      }

      writeToActiveStream(b, off, len);
    }

    private void writeToActiveStream(byte[] b, int off, int len) throws IOException {
      if (state == STATE_BROTLI) {
        if (brotliOut == null) {
          switchToBrotli();
        }
        brotliOut.write(b, off, len);
      } else {
        originalOut.write(b, off, len);
      }
    }

    private void switchToBrotli() throws IOException {
      state = STATE_BROTLI;
      originalResponse.setHeader("Content-Encoding", "br");

      var parameters = new Encoder.Parameters().setQuality(options.quality()).setWindow(options.window());

      brotliDest = new DiscardableOutputStream(originalOut);
      brotliOut = new BrotliOutputStream(brotliDest, parameters);

      buffer.writeTo(brotliOut);
    }

    public void finish() throws IOException {
      if (finished) {
        return;
      }
      finished = true;

      if (state == STATE_BUFFERING) {
        state = STATE_PLAIN;

        originalResponse.setContentLengthLong(buffer.length());
        buffer.writeTo(originalOut);
        originalOut.flush();

      } else if (state == STATE_BROTLI) {
        if (brotliOut == null) {
          switchToBrotli();
        }
        brotliOut.close();

      } else {
        originalOut.flush();
      }
    }

    @Override
    public void flush() throws IOException {
      if (state == STATE_BROTLI && !finished) {
        if (brotliOut != null) {
          brotliOut.flush();
          originalOut.flush();
        }
      } else if (state == STATE_BROTLI || state == STATE_PLAIN) {
        originalOut.flush();
      }
    }

    public void resetBuffer() throws IOException {
      try {
        releaseResources();
      } finally {
        brotliOut = null;
        brotliDest = null;
        if (state == STATE_PLAIN) {
          state = STATE_BUFFERING;
        }
        finished = false;
      }
    }

    public void releaseResources() throws IOException {
      finished = true;

      if (brotliOut != null) {
        brotliDest.discard();
        brotliOut.close();
      }
    }

    @Override
    public void close() throws IOException {
      finish();
    }

    @Override
    public boolean isReady() {
      return true;
    }

    @Override
    public void setWriteListener(WriteListener writeListener) {
      throw new UnsupportedOperationException("Async IO not supported.");
    }
  }

  private static class DiscardableOutputStream extends OutputStream {

    private OutputStream dest;

    public DiscardableOutputStream(OutputStream dest) {
      this.dest = dest;
    }

    public void discard() {
      dest = OutputStream.nullOutputStream();
    }

    @Override
    public void write(int b) throws IOException {
      dest.write(b);
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
      dest.write(b, off, len);
    }

    @Override
    public void flush() throws IOException {
      dest.flush();
    }

    @Override
    public void close() throws IOException {
      // Flush without closing the underlying servlet output stream.
      dest.flush();
    }
  }
}
