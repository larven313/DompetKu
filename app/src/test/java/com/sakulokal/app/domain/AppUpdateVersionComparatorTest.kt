package com.sakulokal.app.domain

import com.google.common.truth.Truth.assertThat
import com.sakulokal.app.domain.update.AppUpdateVersionComparator
import org.junit.Test

class AppUpdateVersionComparatorTest {

    @Test
    fun comparesNumericSegmentsProperlyAcrossMultiDigitMinorVersions() {
        assertThat(AppUpdateVersionComparator.isNewerVersion("v1.0.10", "1.0.2")).isTrue()
        assertThat(AppUpdateVersionComparator.isNewerVersion("1.1.0", "1.0.99")).isTrue()
        assertThat(AppUpdateVersionComparator.isNewerVersion("v1.0.5", "1.0.5")).isFalse()
        assertThat(AppUpdateVersionComparator.isNewerVersion("v1.0.3", "1.0.5")).isFalse()
        assertThat(AppUpdateVersionComparator.isNewerVersion("v1.0.6-debug", "1.0.5")).isTrue()
    }

    @Test
    fun validatesOwnerRepoSlugFormat() {
        assertThat(AppUpdateVersionComparator.isValidOwnerRepo("larven313/SakuLokal")).isTrue()
        assertThat(AppUpdateVersionComparator.isValidOwnerRepo("https://github.com/larven313/SakuLokal")).isFalse()
        assertThat(AppUpdateVersionComparator.isValidOwnerRepo("invalid")).isFalse()
    }
}
