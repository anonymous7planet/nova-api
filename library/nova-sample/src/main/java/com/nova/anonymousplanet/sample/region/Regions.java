package com.nova.anonymousplanet.sample.region;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 시·도별 구·군 목록 (#202).
 * 기준일 2026-07-01 (인천 행정체제 개편, 전남광주통합특별시 출범 반영). 출처: 행정안전부 지방자치단체 행정구역.
 * 시·도는 짧은 이름, 도 지역은 시·군까지만 받습니다(시 안의 구는 받지 않음). 세종은 "세종시" 하나입니다.
 */
public final class Regions {

    private static final Map<String, List<String>> ALL = build(
            entry("서울", "종로구 중구 용산구 성동구 광진구 동대문구 중랑구 성북구 강북구 도봉구 노원구 은평구 서대문구 마포구 양천구 강서구 구로구 금천구 영등포구 동작구 관악구 서초구 강남구 송파구 강동구"),
            entry("부산", "중구 서구 동구 영도구 부산진구 동래구 남구 북구 해운대구 사하구 금정구 강서구 연제구 수영구 사상구 기장군"),
            entry("대구", "중구 동구 서구 남구 북구 수성구 달서구 달성군 군위군"),
            entry("인천", "제물포구 영종구 미추홀구 연수구 남동구 부평구 계양구 서해구 검단구 강화군 옹진군"),
            entry("대전", "동구 중구 서구 유성구 대덕구"),
            entry("울산", "중구 남구 동구 북구 울주군"),
            entry("세종", "세종시"),
            entry("경기", "수원시 성남시 의정부시 안양시 부천시 광명시 평택시 동두천시 안산시 고양시 과천시 구리시 남양주시 오산시 시흥시 군포시 의왕시 하남시 용인시 파주시 이천시 안성시 김포시 화성시 광주시 양주시 포천시 여주시 연천군 가평군 양평군"),
            entry("강원", "춘천시 원주시 강릉시 동해시 태백시 속초시 삼척시 홍천군 횡성군 영월군 평창군 정선군 철원군 화천군 양구군 인제군 고성군 양양군"),
            entry("충북", "청주시 충주시 제천시 보은군 옥천군 영동군 증평군 진천군 괴산군 음성군 단양군"),
            entry("충남", "천안시 공주시 보령시 아산시 서산시 논산시 계룡시 당진시 금산군 부여군 서천군 청양군 홍성군 예산군 태안군"),
            entry("전북", "전주시 군산시 익산시 정읍시 남원시 김제시 완주군 진안군 무주군 장수군 임실군 순창군 고창군 부안군"),
            entry("전남광주", "동구 서구 남구 북구 광산구 목포시 여수시 순천시 나주시 광양시 담양군 곡성군 구례군 고흥군 보성군 화순군 장흥군 강진군 해남군 영암군 무안군 함평군 영광군 장성군 완도군 진도군 신안군"),
            entry("경북", "포항시 경주시 김천시 안동시 구미시 영주시 영천시 상주시 문경시 경산시 의성군 청송군 영양군 영덕군 청도군 고령군 성주군 칠곡군 예천군 봉화군 울진군 울릉군"),
            entry("경남", "창원시 진주시 통영시 사천시 김해시 밀양시 거제시 양산시 의령군 함안군 창녕군 고성군 남해군 하동군 산청군 함양군 거창군 합천군"),
            entry("제주", "제주시 서귀포시"));

    /** 예전에 쓰던 시·도 이름 */
    private static final Map<String, String> CITY_ALIASES = Map.ofEntries(
            Map.entry("서울특별시", "서울"), Map.entry("서울시", "서울"), Map.entry("부산광역시", "부산"), Map.entry("부산시", "부산"),
            Map.entry("대구광역시", "대구"), Map.entry("대구시", "대구"), Map.entry("인천광역시", "인천"), Map.entry("인천시", "인천"),
            Map.entry("대전광역시", "대전"), Map.entry("대전시", "대전"), Map.entry("울산광역시", "울산"), Map.entry("울산시", "울산"),
            Map.entry("세종특별자치시", "세종"), Map.entry("세종시", "세종"), Map.entry("경기도", "경기"),
            Map.entry("강원도", "강원"), Map.entry("강원특별자치도", "강원"), Map.entry("충청북도", "충북"), Map.entry("충청남도", "충남"),
            Map.entry("전라북도", "전북"), Map.entry("전북특별자치도", "전북"),
            Map.entry("광주", "전남광주"), Map.entry("광주광역시", "전남광주"), Map.entry("전남", "전남광주"), Map.entry("전라남도", "전남광주"),
            Map.entry("전남광주통합특별시", "전남광주"),
            Map.entry("경상북도", "경북"), Map.entry("경상남도", "경남"), Map.entry("제주도", "제주"), Map.entry("제주특별자치도", "제주"));

    private Regions() {
    }

    /** 시·도 → 구·군 (보여 주는 순서) */
    public static Map<String, List<String>> all() {
        return ALL;
    }

    public static boolean contains(String city, String district) {
        List<String> districts = city == null ? null : ALL.get(city);
        return districts != null && district != null && districts.contains(district);
    }

    /** 긴 이름·예전 이름("서울특별시", "광주광역시")을 목록의 시·도 이름으로 바꾼다. 모르는 값은 그대로 */
    public static String city(String city) {
        if (city == null) {
            return null;
        }
        String name = city.strip();
        return CITY_ALIASES.getOrDefault(name, name);
    }

    /**
     * 직접 입력해 둔 값을 목록 값으로 바꾼다. "서울특별시"·"마포" → "서울"·"마포구".
     * 하나로 정할 수 없으면(예: 나뉜 인천 서구) 빈 값이고, 회원이 다시 골라야 한다
     */
    public static Optional<Region> normalize(String city, String district) {
        if (city == null || district == null) {
            return Optional.empty();
        }
        String normalizedCity = city(city);
        List<String> districts = ALL.get(normalizedCity);
        if (districts == null) {
            return Optional.empty();
        }
        String value = district.replace(" ", "");
        if (districts.contains(value)) {
            return Optional.of(new Region(normalizedCity, value));
        }
        List<String> matches = Arrays.stream(new String[]{"구", "군", "시"}).map(value::concat).filter(districts::contains).toList();
        return matches.size() == 1 ? Optional.of(new Region(normalizedCity, matches.getFirst())) : Optional.empty();
    }

    public record Region(String city, String district) {
    }

    private static Map.Entry<String, List<String>> entry(String city, String districts) {
        return Map.entry(city, List.of(districts.split(" ")));
    }

    @SafeVarargs
    private static Map<String, List<String>> build(Map.Entry<String, List<String>>... entries) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : entries) {
            map.put(e.getKey(), e.getValue());
        }
        return Collections.unmodifiableMap(map);
    }
}
