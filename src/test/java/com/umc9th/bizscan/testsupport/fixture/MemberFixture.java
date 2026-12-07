package com.umc9th.bizscan.testsupport.fixture;

import com.umc9th.bizscan.domain.member.entity.Member;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** 회원 픽스처. 저장하지 않은 엔티티를 돌려준다(저장은 테스트가 리포지토리로 한다). */
public final class MemberFixture {

  /** 픽스처 회원의 평문 비밀번호 (회원가입 규칙: 영문·숫자 6~15자) */
  public static final String PASSWORD = "test1234";

  // 회원마다 해시하면 느리므로 한 번만 만든다. 운영과 같은 BCrypt라 로그인 API로 검증할 수 있다
  private static final String PASSWORD_HASH = new BCryptPasswordEncoder().encode(PASSWORD);

  private MemberFixture() {}

  /** 이메일·닉네임이 다른 테스트와 겹치지 않는 회원. 비밀번호는 {@link #PASSWORD} */
  public static Member member() {
    String key = "fixture-" + UUID.randomUUID().toString().substring(0, 8);
    return Member.builder()
        .email(key + "@bizscan.test")
        .nickname(key)
        .password(PASSWORD_HASH)
        .build();
  }
}
