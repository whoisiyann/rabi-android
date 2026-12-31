package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.VaccineNote
import com.rabicheck.app.data.model.VaccineStatus
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CenterRepositoryTest {
    private val monday = Instant.parse("2026-12-28T00:00:00Z") // Monday 08:00 Manila
    private val row = """{
        "id":"one","name":"Clinic A","type":"ABTC","townId":"t1","town":"Town A",
        "verifiedAt":"2026-12-26T10:00:00+08:00","address":"Block A","eligible":false,
        "hours":{"mon":[["08:00","12:00"],["13:00","24:00"]],"tue":[],"wed":"UNKNOWN"},
        "vaccine":{"status":"AVAILABLE","reportedAt":"2026-12-27T01:00:00Z",
          "expiresAt":"2026-12-28T01:00:00Z","isStale":false}
    }"""

    private fun page(rows: String, next: Int? = null) =
        Json.parseToJsonElement("""{"items":[$rows],"nextCursor":$next}""").jsonObject

    private suspend fun clinic(record: String) = CenterRepository { page(record) }.load().single()

    @Test fun listedClinicCanNeverOfferIntakeOrVaccine() = runTest {
        val listed = row.replace("\"eligible\":false", """
            "listingStatus":"LISTED","sourceName":"PhilHealth","sourceUrl":"https://example.org/list",
            "checkedOn":"2026-12-30","eligible":true
        """).replace("\"Block A\"", "null")
        val item = clinic(listed)
        assertNull(item.verifiedAt)
        assertEquals(false, item.eligible)
        assertNull(item.vaccine)
        assertNull(item.statusAt(monday).open)
        assertEquals("", item.address)
        assertEquals("PhilHealth", item.listing?.sourceName)
    }

    @Test fun listedClinicNeedsSourceAndDate() = runTest {
        val incomplete = row.replace("one", "two")
            .replaceFirst("{", """{"listingStatus":"LISTED",""")
        val rows = CenterRepository { page("$incomplete,$row") }.load()
        assertEquals(1, rows.size)
        assertNull(rows.single().listing)
    }

    @Test fun readsPublishedContactAndRestrictsReferralToEligibleAbtc() = runTest {
        val published = row.replace("\"eligible\":false", """"eligible":true,"phone":"(075) 000-0000"""")
        assertEquals("(075) 000-0000", clinic(published).phone)
        assertEquals(true, clinic(published).eligible)
        assertEquals(false, clinic(published.replace("ABTC", "RHU")).eligible)
        assertNull(clinic(row).phone)
        assertEquals(false, clinic(row).eligible)
    }

    @Test fun rejectsDialCodesAndMaskedNumbersWithoutLosingTheClinic() = runTest {
        for (value in listOf("123", "*123#", "+1+5555555", "111,2222", "(075) ••• 0184", "1234567;9")) {
            assertNull(clinic(row.replaceFirst("{", """{"phone":"$value",""")).phone)
        }
        assertNull(clinic(row.replaceFirst("{", """{"phone":1234567,""")).phone)
    }

    @Test fun onlyPublicNumericPairsInTheRegionProducePins() = runTest {
        suspend fun at(lat: String, lon: String) =
            clinic(row.replaceFirst("{", """{"latitude":$lat,"longitude":$lon,"""))

        assertEquals(ClinicPoint(16.04, 120.34), at("16.040000", "120.340000").point)
        assertEquals(ClinicPoint(16.398, 119.943), at("16.398", "119.943").point)
        assertNull(clinic(row).point)
        for ((lat, lon) in listOf(
            "16.40" to "120.59", "16.30" to "120.35", "15.55" to "120.96",
            "null" to "120", "16" to "null", "[]" to "120", "16" to "{}",
            "16" to "\"120.34\"", "120" to "16", "0" to "0", "16" to "181",
        )) {
            val center = at(lat, lon)
            assertEquals("Block A", center.address)
            assertNull(center.point)
        }
    }

    @Test fun acceptsPostgresOffsetsForVerificationAndVaccineDates() = runTest {
        val center = clinic(row.replace("01:00:00Z", "01:00:00+00:00"))
        assertEquals(Instant.parse("2026-12-26T02:00:00Z"), center.verifiedAt)
        assertEquals(Instant.parse("2026-12-28T01:00:00Z"), center.statusAt(monday).report?.expiresAt)
    }

    @Test(expected = IOException::class)
    fun undecodableDirectoryMustNotClaimThereAreNoClinics() = runTest {
        CenterRepository { page(row.replace("2026-12-26T10:00:00+08:00", "invalid")) }.load()
    }

    @Test fun keepsVerifiedClinicsOnceRegardlessOfReferralEligibility() = runTest {
        val other = row.replace("one", "two").replace("ABTC", "RHU")
        val bad = row.replace("one", "bad").replace("2026-12-26T10:00:00+08:00", "")
        val sample = row.replace("one", "demo").replace("\"eligible\"", "\"isSample\":true,\"eligible\"")
        val centers = CenterRepository { page("$row,$row,$bad,{},$other,$sample") }.load()
        assertEquals(listOf("one", "two"), centers.map { it.id })
        assertEquals("Town A", centers.last().town.name)
    }

    @Test fun readsEveryPageThroughAnEmptyFinalPage() = runTest {
        val offsets = mutableListOf<Int>()
        val centers = CenterRepository { offset ->
            offsets += offset
            when (offset) {
                0, 50 -> page((1..50).joinToString { row.replace("one", (offset + it).toString()) }, offset + 50)
                else -> page("")
            }
        }.load()
        assertEquals(listOf(0, 50, 100), offsets)
        assertEquals("100", centers.last().id)
    }

    @Test(expected = IOException::class)
    fun rejectsAnOffsetLoopInsteadOfPublishingPartialResults() = runTest {
        CenterRepository { page(row, 0) }.load()
    }

    @Test fun hoursUseManilaTimeAndExclusiveClosingBoundaries() = runTest {
        val center = clinic(row)
        assertEquals(true, center.statusAt(monday).open)
        assertEquals(false, center.statusAt(monday.plusSeconds(14400)).open)
        assertEquals(true, center.statusAt(monday.plusSeconds(57599)).open)
        assertEquals(false, center.statusAt(monday.plusSeconds(57600)).open)
        assertNull(center.statusAt(monday.plusSeconds(144000)).open)
        assertNull(clinic(row.replace("24:00", "25:00")).statusAt(monday).open)
        assertNull(clinic(row.replace("13:00", "11:00")).statusAt(monday).open)
    }

    @Test fun reportsWithInvalidOrExtendedLifetimesCannotClaimSupply() = runTest {
        val tooLong = row.replace("2026-12-28T01", "2026-12-29T01")
        assertNull(clinic(tooLong).statusAt(monday).report)
        val reversed = row.replace("2026-12-28T01", "2026-12-26T01")
        assertNull(clinic(reversed).vaccine)
    }

    @Test fun permitsOnlyPublicStaffNotesAndKeepsTheLastReportTime() = runTest {
        val published = row.replace("\"isStale\":false", """"isStale":false,"note":"SUPPLY_CONFIRMED"""")
        val clinic = clinic(published)
        assertEquals(VaccineNote.SUPPLY_CONFIRMED, clinic.statusAt(monday).report?.note)
        val expired = clinic.statusAt(monday.plusSeconds(3600))
        assertNull(expired.report)
        assertEquals(Instant.parse("2026-12-27T01:00:00Z"), expired.lastReportAt)
        assertNull(clinic.statusAt(monday.minusSeconds(86400)).lastReportAt)
        val unpublished = clinic(published.replace("SUPPLY_CONFIRMED", "unapproved"))
        assertEquals(VaccineStatus.AVAILABLE, unpublished.statusAt(monday).report?.status)
        assertNull(unpublished.statusAt(monday).report?.note)
        assertNull(clinic(published.replace("SUPPLY_CONFIRMED", "CALL_FIRST")).statusAt(monday).report?.note)
        val stale = clinic(published.replace("isStale\":false", "isStale\":true"))
        assertNull(stale.statusAt(monday).report)
        assertEquals(expired.lastReportAt, stale.statusAt(monday).lastReportAt)
    }

    @Test fun staleFutureAndExpiredSupplyNeverAppearCurrent() = runTest {
        val center = clinic(row)
        assertEquals(VaccineStatus.AVAILABLE, center.statusAt(monday).report?.status)
        assertNull(center.statusAt(monday.plusSeconds(3600)).report)
        assertNull(center.statusAt(monday.minusSeconds(86400)).report)
        assertNull(clinic(row.replace("isStale\":false", "isStale\":true")).statusAt(monday).report)
    }
}
