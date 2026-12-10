package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.IndianBanks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.offlinePayDataStore: DataStore<Preferences> by preferencesDataStore(name = "offlinepay_prefs")

data class UserSetupPrefs(
    val setupCompleted: Boolean = false,
    val selectedBankCode: String = "SBI",
    val selectedBankName: String = "State Bank of India",
    val selectedBankIfscPrefix: String = "SBIN",
    val selectedSimSubscriptionId: Int = -1,
    val selectedSimSlotIndex: Int = 0,
    val selectedSimLabel: String = "SIM 1 (Default)",
    val preferredIvrNumber: String = IndianBanks.ivrNumbers.first().dialNumber,
    val preferredLanguage: String = "English"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val BANK_CODE = stringPreferencesKey("bank_code")
        val BANK_NAME = stringPreferencesKey("bank_name")
        val BANK_IFSC_PREFIX = stringPreferencesKey("bank_ifsc_prefix")
        val SIM_SUBSCRIPTION_ID = intPreferencesKey("sim_subscription_id")
        val SIM_SLOT_INDEX = intPreferencesKey("sim_slot_index")
        val SIM_LABEL = stringPreferencesKey("sim_label")
        val PREFERRED_IVR_NUMBER = stringPreferencesKey("preferred_ivr_number")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
    }

    val userPrefs: Flow<UserSetupPrefs> = context.offlinePayDataStore.data.map { prefs ->
        UserSetupPrefs(
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            selectedBankCode = prefs[Keys.BANK_CODE] ?: "SBI",
            selectedBankName = prefs[Keys.BANK_NAME] ?: "State Bank of India",
            selectedBankIfscPrefix = prefs[Keys.BANK_IFSC_PREFIX] ?: "SBIN",
            selectedSimSubscriptionId = prefs[Keys.SIM_SUBSCRIPTION_ID] ?: -1,
            selectedSimSlotIndex = prefs[Keys.SIM_SLOT_INDEX] ?: 0,
            selectedSimLabel = prefs[Keys.SIM_LABEL] ?: "SIM 1 (Default)",
            preferredIvrNumber = prefs[Keys.PREFERRED_IVR_NUMBER] ?: IndianBanks.ivrNumbers.first().dialNumber,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "English"
        )
    }

    suspend fun saveSetup(
        bankCode: String,
        bankName: String,
        ifscPrefix: String,
        simSubscriptionId: Int,
        simSlotIndex: Int,
        simLabel: String,
        ivrNumber: String,
        language: String,
        markCompleted: Boolean = true
    ) {
        context.offlinePayDataStore.edit { prefs ->
            prefs[Keys.SETUP_COMPLETED] = markCompleted
            prefs[Keys.BANK_CODE] = bankCode
            prefs[Keys.BANK_NAME] = bankName
            prefs[Keys.BANK_IFSC_PREFIX] = ifscPrefix
            prefs[Keys.SIM_SUBSCRIPTION_ID] = simSubscriptionId
            prefs[Keys.SIM_SLOT_INDEX] = simSlotIndex
            prefs[Keys.SIM_LABEL] = simLabel
            prefs[Keys.PREFERRED_IVR_NUMBER] = ivrNumber
            prefs[Keys.PREFERRED_LANGUAGE] = language
        }
    }

    suspend fun updatePreferredIvr(ivrNumber: String) {
        context.offlinePayDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_IVR_NUMBER] = ivrNumber
        }
    }
}
