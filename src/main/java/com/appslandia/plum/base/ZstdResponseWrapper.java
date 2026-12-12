// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;

import com.appslandia.common.base.MemoryStream;
import com.github.luben.zstd.ZstdOutputStreamNoFinalizer;
import com.github.luben.zstd.util.Native;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;

/**
 *
 * @author Loc Ha
 *
 */
public class ZstdResponseWrapper extends FinishableResponseWrapper {

  static {
    Native.load();
  }

  final HttpServletResponse originalResponse;
  final int threshold;
  final MemoryStream buffer;
  final ZstdOptions options;

  private ThresholdZstdServletOutputStream outStream;
  private ResettablePrintWriter outWriter;
  private Boolean usedWriter;
  private boolean finished;

  public ZstdResponseWrapper(HttpServletResponse response, int threshold, MemoryStream buffer) {
    this(response, threshold, buffer, ZstdOptions.DEFAULT);
  }

  public ZstdResponseWrapper(HttpServletResponse response, int threshold, MemoryStream buffer, ZstdOptions options) {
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
      outStream = new ThresholdZstdServletOutputStream();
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
        outStream = new ThresholdZstdServletOutputStream();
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

  private class ThresholdZstdServletOutputStream extends ServletOutputStream {

    private static final int STATE_BUFFERING = 0;
    private static final int STATE_ZSTD = 1;
    private static final int STATE_PLAIN = 2;

    final ServletOutputStream originalOut;
    private int state = STATE_BUFFERING;

    private ZstdOutputStreamNoFinalizer zstdOut;
    private DiscardableOutputStream zstdDest;
    private boolean finished;

    public ThresholdZstdServletOutputStream() throws IOException {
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
          switchToZstd();
          writeToActiveStream(b, off, len);
        } else {
          buffer.write(b, off, len);
        }
        return;
      }

      writeToActiveStream(b, off, len);
    }

    private void writeToActiveStream(byte[] b, int off, int len) throws IOException {
      if (state == STATE_ZSTD) {
        if (zstdOut == null) {
          switchToZstd();
        }
        zstdOut.write(b, off, len);
      } else {
        originalOut.write(b, off, len);
      }
    }

    private void switchToZstd() throws IOException {
      state = STATE_ZSTD;
      originalResponse.setHeader("Content-Encoding", "zstd");

      zstdDest = new DiscardableOutputStream(originalOut);
      zstdOut = new ZstdOutputStreamNoFinalizer(zstdDest, options.level());

      try {
        zstdOut.setWindowLog(options.windowLog());
        buffer.writeTo(zstdOut);
      } catch (IOException | RuntimeException | Error ex) {
        try {
          releaseResources();
        } catch (IOException | RuntimeException | Error cleanupEx) {
          if (ex != cleanupEx) {
            ex.addSuppressed(cleanupEx);
          }
        }
        throw ex;
      }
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

      } else if (state == STATE_ZSTD) {
        if (zstdOut == null) {
          switchToZstd();
        }
        try {
          zstdOut.close();
        } finally {
          zstdOut = null;
          zstdDest = null;
        }

      } else {
        originalOut.flush();
      }
    }

    @Override
    public void flush() throws IOException {
      if (state == STATE_ZSTD && !finished) {
        if (zstdOut != null) {
          zstdOut.flush();
          originalOut.flush();
        }
      } else if (state == STATE_ZSTD || state == STATE_PLAIN) {
        originalOut.flush();
      }
    }

    public void resetBuffer() throws IOException {
      try {
        releaseResources();
      } finally {
        zstdOut = null;
        zstdDest = null;
        if (state == STATE_PLAIN) {
          state = STATE_BUFFERING;
        }
        finished = false;
      }
    }

    public void releaseResources() throws IOException {
      finished = true;

      if (zstdOut != null) {
        zstdDest.discard();
        try {
          zstdOut.close();
        } finally {
          zstdOut = null;
          zstdDest = null;
        }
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
