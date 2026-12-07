package com.umc9th.bizscan.testsupport.fixture;

import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.store.entity.PainPoint;
import com.umc9th.bizscan.domain.store.entity.PriceRange;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.entity.StoreCategory;
import com.umc9th.bizscan.domain.store.entity.StoreCategoryDetail;
import com.umc9th.bizscan.domain.store.entity.Target;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * 매장 픽스처. 저장하지 않은 엔티티를 돌려준다.
 *
 * <p>매장 생성 API({@code StoreServiceImpl#createStore})는 Kakao 지오코딩을 호출하므로 테스트는 이 픽스처를 리포지토리로 직접 저장한다.
 * 주소는 중복 검사 대상이라 매장마다 다르게 만든다. 태그는 없다.
 */
public final class StoreFixture {

  private StoreFixture() {}

  public static Store store(Member member) {
    String key = UUID.randomUUID().toString().substring(0, 8);
    return Store.builder()
        .member(member)
        .name("test store " + key)
        .address("Seoul Seongdong-gu Seongsu-dong test-ro " + key)
        .lat(new BigDecimal("37.5445000"))
        .lon(new BigDecimal("127.0560000"))
        .category(StoreCategory.CAFE_BAKERY)
        .categoryDetail(StoreCategoryDetail.GENERAL_CAFE)
        .signature("americano")
        .price(PriceRange.UNDER_10000)
        .target(Target.TWENTIES)
        .painPoint(PainPoint.CUSTOMER_ACQUISITION)
        .build();
  }
}
