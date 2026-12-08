package com.breens.whatsappstatussaver.watcher

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryBrandTest {

    @Test
    fun `manufacturers map to their brand family, ignoring case`() {
        assertEquals(BatteryBrand.Samsung, BatteryBrand.of("samsung"))
        assertEquals(BatteryBrand.Xiaomi, BatteryBrand.of("Xiaomi"))
        assertEquals(BatteryBrand.Xiaomi, BatteryBrand.of("POCO"))
        assertEquals(BatteryBrand.Transsion, BatteryBrand.of("INFINIX MOBILITY LIMITED"))
        assertEquals(BatteryBrand.Transsion, BatteryBrand.of("TECNO"))
        assertEquals(BatteryBrand.Oppo, BatteryBrand.of("OnePlus"))
        assertEquals(BatteryBrand.Other, BatteryBrand.of("Google"))
    }
}
