// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.zip.GZIPOutputStream;

import com.appslandia.common.base.MemoryStream;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public class GzipResponseWrapper extends FinishableResponseWrapper {

  final HttpServletResponse originalResponse;
  final int threshold;
  final MemoryStream buffer;
  final DeflateOptions options;

  private ThresholdGzipServletOutputStream outStream;
  private ResettablePrintWriter outWriter;
  private Boolean usedWriter;
  private boolean finished;

  public GzipResponseWrapper(HttpServletResponse response, int threshold) {
    this(response, threshold, new MemoryStream());
  }

  public GzipResponseWrapper(HttpServletResponse response, int threshold, MemoryStream buffer) {
    this(response, threshold, buffer, DeflateOptions.DEFAULT);
  }

  public GzipResponseWrapper(HttpServletResponse response, int threshold, MemoryStream buffer, DeflateOptions options) {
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
      outStream = new ThresholdGzipServletOutputStream();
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
        outStream = new ThresholdGzipServletOutputStream();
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

    if (outStream != null) {
      outStream.resetBuffer();
    }
    if (outWriter != null) {
      outWriter.resetBuffer();
    }
    buffer.reset();
    finished = false;
  }

  @Override
  public void reset() {
    originalResponse.reset();
    releaseResources();

    outWriter = null;
    outStream = null;
    usedWriter = null;

    buffer.reset();
    finished = false;
  }

  @Override
  public void releaseResources() {
    finished = true;

    if (outStream != null) {
      outStream.releaseResources();
    }
  }

  private class ThresholdGzipServletOutputStream extends ServletOutputStream {

    private static final int STATE_BUFFERING = 0;
    private static final int STATE_GZIPPING = 1;
    private static final int STATE_PLAIN = 2;

    final ServletOutputStream originalOut;
    private int state = STATE_BUFFERING;

    private GzipOutputStreamImpl gzipOut;
    private boolean finished;

    public ThresholdGzipServletOutputStream() throws IOException {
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
          switchToGzip();
          writeToActiveStream(b, off, len);
        } else {
          buffer.write(b, off, len);
        }
        return;
      }
      writeToActiveStream(b, off, len);
    }

    private void writeToActiveStream(byte[] b, int off, int len) throws IOException {
      if (state == STATE_GZIPPING) {
        if (gzipOut == null) {
          switchToGzip();
        }
        gzipOut.write(b, off, len);
      } else {
        // STATE_PLAIN
        originalOut.write(b, off, len);
      }
    }

    private void switchToGzip() throws IOException {
      state = STATE_GZIPPING;
      originalResponse.setHeader("Content-Encoding", "gzip");

      gzipOut = new GzipOutputStreamImpl(originalOut, options);
      buffer.writeTo(gzipOut);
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

      } else if (state == STATE_GZIPPING) {
        if (gzipOut == null) {
          switchToGzip();
        }
        gzipOut.finish();
        originalOut.flush();

      } else {

        // STATE_PLAIN
        originalOut.flush();
      }
    }

    @Override
    public void flush() throws IOException {
      if (state == STATE_GZIPPING && !finished) {
        if (gzipOut != null) {
          gzipOut.flush();
        }

      } else if (state == STATE_GZIPPING || state == STATE_PLAIN) {
        originalOut.flush();
      }
    }

    public void resetBuffer() {
      releaseResources();
      gzipOut = null;
      if (state == STATE_PLAIN) {
        state = STATE_BUFFERING;
      }
      finished = false;
    }

    public void releaseResources() {
      finished = true;

      if (gzipOut != null) {
        gzipOut.releaseResources();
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

  private static class GzipOutputStreamImpl extends GZIPOutputStream {

    public GzipOutputStreamImpl(ServletOutputStream out, DeflateOptions options) throws IOException {
      super(out, true);
      def.setLevel(options.level());
    }

    @Override
    public void finish() throws IOException {
      try {
        super.finish();
      } finally {
        def.end();
      }
    }

    public void releaseResources() {
      def.end();
    }
  }
}
