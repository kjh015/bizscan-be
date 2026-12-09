package com.umc9th.bizscan.global.security.internal;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 본문을 미리 읽어 저장하고 컨트롤러가 다시 읽을 수 있게 제공하는 요청 래퍼다.
 *
 * <p>서명을 확인하려면 컨트롤러보다 먼저 본문을 읽어야 한다. {@code ContentCachingRequestWrapper}는 다른 쪽이 읽은 뒤에야 내용을 남기므로
 * 여기서는 사용할 수 없다.
 *
 * <p>서명을 확인하기 전에 읽으므로 키가 없는 쪽이 보낸 본문도 메모리에 올라온다. 그래서 상한까지만 읽고, 넘으면 남은 본문을 읽지 않고 멈춘다. 길이를 알리지 않는
 * chunked 요청도 같은 방식으로 차단한다.
 */
class CachedBodyHttpServletRequest extends HttpServletRequestWrapper {

  private final byte[] body;

  /**
   * @throws BodyTooLargeException 본문이 {@code maxBodyBytes}를 넘으면
   */
  CachedBodyHttpServletRequest(HttpServletRequest request, int maxBodyBytes) throws IOException {
    super(request);
    // 상한보다 1바이트 더 읽고, 그만큼 읽히면 상한을 넘은 것으로 판단한다
    byte[] read = request.getInputStream().readNBytes(maxBodyBytes + 1);
    if (read.length > maxBodyBytes) {
      throw new BodyTooLargeException();
    }
    this.body = read;
  }

  byte[] getBody() {
    return body;
  }

  @Override
  public ServletInputStream getInputStream() {
    ByteArrayInputStream in = new ByteArrayInputStream(body);
    return new ServletInputStream() {
      @Override
      public boolean isFinished() {
        return in.available() == 0;
      }

      @Override
      public boolean isReady() {
        return true;
      }

      @Override
      public void setReadListener(ReadListener listener) {
        throw new UnsupportedOperationException();
      }

      @Override
      public int read() {
        return in.read();
      }

      @Override
      public int read(byte[] b, int off, int len) {
        return in.read(b, off, len);
      }
    };
  }

  @Override
  public BufferedReader getReader() {
    String encoding = getCharacterEncoding();
    Charset charset = encoding == null ? StandardCharsets.UTF_8 : Charset.forName(encoding);
    return new BufferedReader(new InputStreamReader(getInputStream(), charset));
  }

  /** 본문이 상한을 넘어 읽기를 멈췄을 때 던진다. */
  static final class BodyTooLargeException extends IOException {

    BodyTooLargeException() {
      super("요청 본문이 상한을 넘었다");
    }
  }
}
