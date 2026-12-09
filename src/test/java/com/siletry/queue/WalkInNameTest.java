package com.siletry.queue;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WalkInNameTest {

    @Test
    void sharedFamilyPhoneKeepsTheVisitorsName() {
        assertThat(QueueController.sameName("Ramesh Kumar", "ramesh kumar")).isTrue();
        assertThat(QueueController.sameName("Ramesh Kumar", "Ramesh")).isTrue();
        assertThat(QueueController.sameName("Ramesh Kumar", "Suresh Kumar")).isFalse();
    }

    @Test
    void phoneNumberNeverShowsOnTheTv() {
        assertThat(DisplayService.displayName("+91 98450 12345", "FULL")).isNull();
        assertThat(DisplayService.displayName("Ramesh Kumar", "SHORT")).isEqualTo("Ramesh K.");
    }
}
