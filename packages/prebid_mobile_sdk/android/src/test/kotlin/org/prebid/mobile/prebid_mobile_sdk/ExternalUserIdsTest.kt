package org.prebid.mobile.prebid_mobile_sdk

import android.content.Context
import io.flutter.plugin.common.BinaryMessenger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.json.JSONObject
import org.mockito.Mockito.mock
import org.prebid.mobile.TargetingParams

/**
 * The external user IDs through the host API: Pigeon data to Prebid's
 * `ExternalUserId` and back, and the extended IDs a request carries. Prebid
 * keeps them (and the trust-GDPR flag) in static state, reset after each test.
 */
internal class ExternalUserIdsTest {
    private val api = PrebidMobileHostApiImpl(
        mock(Context::class.java),
        PrebidEventFlutterApi(mock(BinaryMessenger::class.java)),
        releaseAds = {},
    )

    private val targeting = TargetingHostApiImpl(mock(Context::class.java))

    @AfterTest
    fun clearIds() {
        TargetingParams.clearExternalUserIds()
        TargetingParams.setTrustGDPRApplies(false)
    }

    @Test
    fun extendedIds_listTheStaticIdsAsTheirRequestJson() {
        api.setExternalUserIds(
            listOf(
                ExternalUserIdData(
                    source = "uidapi.com",
                    uids = listOf(UserUniqueIdData(id = "uid2-abc", atype = 3)),
                ),
            ),
        )

        val ids = targeting.getExtendedIds().map(::JSONObject)

        assertEquals(1, ids.size)
        assertEquals("uidapi.com", ids[0].getString("source"))
        val uid = ids[0].getJSONArray("uids").getJSONObject(0)
        assertEquals("uid2-abc", uid.getString("id"))
        assertEquals(3, uid.getInt("atype"))
    }

    @Test
    fun extendedIds_areEmptyWithoutIds() {
        assertEquals(emptyList(), targeting.getExtendedIds())
    }

    @Test
    fun trustGDPRApplies_roundTrips() {
        assertFalse(targeting.getTrustGDPRApplies())
        targeting.setTrustGDPRApplies(true)
        assertTrue(targeting.getTrustGDPRApplies())
    }

    @Test
    fun externalUserIds_roundTripEveryField() {
        val uid2 = ExternalUserIdData(
            source = "uidapi.com",
            uids = listOf(
                UserUniqueIdData(id = "uid2-abc", atype = 3, ext = mapOf("rtiPartner" to "UID2")),
                UserUniqueIdData(id = "uid2-def", atype = 1),
            ),
            ext = mapOf("segment" to "a"),
            inserter = "inserter.com",
            matcher = "matcher.com",
            mm = 2,
        )
        val shared = ExternalUserIdData(
            source = "sharedid.org",
            uids = listOf(UserUniqueIdData(id = "shared-xyz", atype = 1)),
            ext = mapOf("third" to true),
        )

        api.setExternalUserIds(listOf(uid2, shared))

        assertEquals(listOf(shared, uid2), api.getExternalUserIds().sortedBy { it.source })
    }

    @Test
    fun setExternalUserIds_dropsNullKeysAndValuesFromTheExts() {
        api.setExternalUserIds(
            listOf(
                ExternalUserIdData(
                    source = "id5-sync.com",
                    uids = listOf(UserUniqueIdData(id = "id5", atype = 1, ext = mapOf("k" to "v", "gone" to null))),
                    ext = mapOf("k" to 1L, null to "gone"),
                ),
            ),
        )

        val id = api.getExternalUserIds().single()
        assertEquals(mapOf<String?, Any?>("k" to 1L), id.ext)
        assertEquals(mapOf<String?, Any?>("k" to "v"), id.uids.single()?.ext)
    }

    @Test
    fun setExternalUserIds_replacesThePreviousIds() {
        api.setExternalUserIds(
            listOf(ExternalUserIdData(source = "a.com", uids = listOf(UserUniqueIdData(id = "1", atype = 1)))),
        )
        api.setExternalUserIds(
            listOf(ExternalUserIdData(source = "b.com", uids = listOf(UserUniqueIdData(id = "2", atype = 1)))),
        )

        assertEquals(listOf("b.com"), api.getExternalUserIds().map { it.source })
    }

    @Test
    fun setExternalUserIds_keepsTheLastIdOfEachSource() {
        api.setExternalUserIds(
            listOf(
                ExternalUserIdData(source = "a.com", uids = listOf(UserUniqueIdData(id = "old", atype = 1))),
                ExternalUserIdData(source = "b.com", uids = listOf(UserUniqueIdData(id = "b", atype = 1))),
                ExternalUserIdData(source = "a.com", uids = listOf(UserUniqueIdData(id = "new", atype = 1))),
            ),
        )

        val ids = api.getExternalUserIds()
        assertEquals(2, ids.size)
        assertEquals(
            mapOf("a.com" to "new", "b.com" to "b"),
            ids.associate { it.source to it.uids.single()?.id },
        )
    }

    @Test
    fun clearExternalUserIds_removesEveryId() {
        api.setExternalUserIds(
            listOf(ExternalUserIdData(source = "a.com", uids = listOf(UserUniqueIdData(id = "1", atype = 1)))),
        )

        api.clearExternalUserIds()

        assertEquals(emptyList(), api.getExternalUserIds())
    }
}
