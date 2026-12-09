package com.siletry.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneTest {

    @Test
    void validatesIndianMobilesTypedAtTheDesk() {
        assertThat(Phone.isValidIndianMobile("98450 12345")).isTrue();
        assertThat(Phone.isValidIndianMobile("+91 98450-12345")).isTrue();
        assertThat(Phone.isValidIndianMobile("09845012345")).isTrue();
        assertThat(Phone.isValidIndianMobile("984501234")).isFalse();
        assertThat(Phone.isValidIndianMobile("1234567890")).isFalse();
    }

    @Test
    void spotsNamesThatAreReallyPhoneNumbers() {
        assertThat(Phone.looksLikePhone("+91 98450 12345")).isTrue();
        assertThat(Phone.looksLikePhone("Ramesh Kumar")).isFalse();
        assertThat(Phone.pretty(Phone.NONE)).isNull();
    }
}
