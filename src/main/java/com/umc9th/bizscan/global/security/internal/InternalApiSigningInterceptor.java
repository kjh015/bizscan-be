package com.umc9th.bizscan.global.security.internal;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

/** AI 서버로 보내는 요청에 서명 헤더를 추가한다. 요청마다 새 nonce를 만들고, 실제로 보내는 경로·query·본문 바이트로 서명한다. */
@Component
public class InternalApiSigningInterceptor implements ClientHttpRequestInterceptor {

  private final InternalApiSigner signer;
  private final Clock clock;
  private final Supplier<String> nonceSupplier;

  @Autowired
  public InternalApiSigningInterceptor(InternalApiSigner signer) {
    this(signer, Clock.systemUTC(), InternalApiSigner::newNonce);
  }

  InternalApiSigningInterceptor(
      InternalApiSigner signer, Clock clock, Supplier<String> nonceSupplier) {
    this.signer = signer;
    this.clock = clock;
    this.nonceSupplier = nonceSupplier;
  }

  @Override
  public ClientHttpResponse intercept(
      HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
    long timestamp = clock.instant().getEpochSecond();
    String nonce = nonceSupplier.get();
    URI uri = request.getURI();
    String signature =
        signer.sign(
            timestamp,
            nonce,
            request.getMethod().name(),
            uri.getRawPath(),
            uri.getRawQuery(),
            body);
    request.getHeaders().set(InternalApiSigner.TIMESTAMP_HEADER, Long.toString(timestamp));
    request.getHeaders().set(InternalApiSigner.NONCE_HEADER, nonce);
    request.getHeaders().set(InternalApiSigner.SIGNATURE_HEADER, signature);
    return execution.execute(request, body);
  }
}
