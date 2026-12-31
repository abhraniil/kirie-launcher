package dev.kirie.launcher.search

import dev.kirie.launcher.search.ParcelQuery.Carrier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParcelQueryTest {
    @Test fun knownShapesAreTakenOnSight() {
        assertEquals(Carrier.UPS, ParcelQuery.parse("1Z999AA10123456784")?.carrier)
        assertEquals(Carrier.USPS, ParcelQuery.parse("9400 1000 0000 0000 0000 00")?.carrier)
        assertEquals(ParcelQuery.Parcel("RB123456785IN", Carrier.ANY), ParcelQuery.parse("rb123456785in"))
    }

    @Test fun otherNumbersOnlyWhenAsked() {
        assertNull(ParcelQuery.parse("123456789012"))
        assertEquals(ParcelQuery.Parcel("123456789012", Carrier.ANY), ParcelQuery.parse("track 123456789012"))
    }

    @Test fun wordsAndPhoneNumbersAreNot() {
        assertNull(ParcelQuery.parse("track my run"))
        assertNull(ParcelQuery.parse("+91 98765 43210"))
        assertNull(ParcelQuery.parse("maps"))
    }
}
