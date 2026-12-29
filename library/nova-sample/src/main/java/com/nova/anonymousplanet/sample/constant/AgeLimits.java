package com.nova.anonymousplanet.sample.constant;

/** 나이 기준. 가입(auth)과 회원 기능이 같은 값을 써야 해서 여기에 둔다 */
public final class AgeLimits {

    /** 성인 나이(만). 성인과 미성년자가 서로 소개되지 않게 나누는 기능이 없으므로, 설정만으로는 가입 나이를 이보다 낮출 수 없다 */
    public static final int ADULT_AGE = 19;

    private AgeLimits() {
    }
}
