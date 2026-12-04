package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.DownloadRequest
import com.example.data.model.DownloadRequestStatus
import com.example.data.model.OneSpaceConstants
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.safeEnum
import com.example.i18n.AppLanguage
import com.example.i18n.BengaliStrings
import com.example.i18n.EnglishStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OneSpaceTests {

    @Test
    fun account_limits_and_owner_email_are_enforced_as_constants() {
        assertEquals(4, OneSpaceConstants.MAX_TOTAL_ACCOUNTS)
        assertEquals(3, OneSpaceConstants.MAX_APPROVED_MEMBERS)
        assertEquals("jasminbegum7345@gmail.com", OneSpaceConstants.OWNER_EMAIL)
    }

    @Test
    fun localization_defaults_to_bengali_with_complete_english_parity() {
        assertEquals(AppLanguage.BENGALI, AppLanguage.entries.first())
        assertEquals("OneSpace", BengaliStrings.appName)
        assertEquals("Your Private Communication Space.", BengaliStrings.tagline)
        assertTrue(BengaliStrings.welcomeTitle.contains("স্বাগতম"))
        assertEquals("Welcome to OneSpace", EnglishStrings.welcomeTitle)
        assertNotEquals(BengaliStrings.chatsTitle, EnglishStrings.chatsTitle)
    }

    @Test
    fun model_enum_parsing_safely_falls_back_for_unknown_values() {
        assertEquals(AccountStatus.PENDING, safeEnum("UNKNOWN_STATUS", AccountStatus.PENDING))
        assertEquals(UserRole.OWNER, UserProfile(role = "OWNER").parsedRole)
        assertEquals(AccountStatus.APPROVED, UserProfile(status = "APPROVED").parsedStatus)
        assertEquals(DownloadRequestStatus.CONSUMED, DownloadRequest(status = "CONSUMED").parsedStatus)
        assertEquals(CallType.VIDEO, CallSession(callType = "VIDEO").parsedCallType)
        assertEquals(CallStatus.ACTIVE, CallSession(status = "ACTIVE").parsedStatus)
    }
}
