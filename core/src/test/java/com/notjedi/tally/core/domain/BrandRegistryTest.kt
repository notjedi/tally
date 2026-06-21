package com.notjedi.tally.core.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BrandRegistryTest {

    @Test fun resolvesExactBrand() {
        assertThat(BrandRegistry.brandColorArgb("Zomato")).isEqualTo(0xFFE23744.toInt())
    }

    @Test fun matchesBrandInsideNoisyMerchantString() {
        // Real SMS-style merchant strings carry prefixes, locations, ref numbers.
        assertThat(BrandRegistry.brandColorArgb("UPI/SWIGGYAPP BANGALORE"))
            .isEqualTo(0xFFFC8019.toInt())
        assertThat(BrandRegistry.brandColorArgb("POS HDFC Bank Pvt Ltd *1234"))
            .isEqualTo(0xFF004C8F.toInt())
    }

    @Test fun resolvesBankFromAccountName() {
        assertThat(BrandRegistry.brandColorArgb("HDFC Savings")).isEqualTo(0xFF004C8F.toInt())
        assertThat(BrandRegistry.brandColorArgb("State Bank of India")).isEqualTo(0xFF22409A.toInt())
    }

    @Test fun credGuardDoesNotMatchCreditText() {
        // "credit"/"credited" must not false-match the CRED app.
        assertThat(BrandRegistry.brandColorArgb("Salary credited")).isNull()
        assertThat(BrandRegistry.brandColorArgb("Credit card payment")).isNull()
        // But the actual app still resolves.
        assertThat(BrandRegistry.brandColorArgb("CRED")).isEqualTo(0xFF1F1F1F.toInt())
    }

    @Test fun returnsNullForUnknownOrBlank() {
        assertThat(BrandRegistry.brandColorArgb("Some Local Kirana Store")).isNull()
        assertThat(BrandRegistry.brandColorArgb("")).isNull()
        assertThat(BrandRegistry.brandColorArgb(null)).isNull()
        assertThat(BrandRegistry.brandColorArgb("   ")).isNull()
    }
}
