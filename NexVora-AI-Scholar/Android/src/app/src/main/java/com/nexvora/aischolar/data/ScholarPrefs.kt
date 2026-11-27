package com.nexvora.aischolar.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scholarStore: DataStore<Preferences> by preferencesDataStore("scholar_prefs")

/**
 * Ordinary UI preferences. Premium entitlements are deliberately NOT stored here: see
 * [EntitlementRepository].
 */
@Singleton
class ScholarPrefs @Inject constructor(@ApplicationContext ctx: Context) {
  private val store = ctx.scholarStore

  private object K {
    val onboarded = booleanPreferencesKey("onboarded")
    val name = stringPreferencesKey("student_name")
    val activeModel = stringPreferencesKey("active_model")
    val answerLang = stringPreferencesKey("answer_lang") // AUTO | BN | EN
    val defaultMode = stringPreferencesKey("default_mode")
    val autoSpeak = booleanPreferencesKey("auto_speak")
    val reminders = booleanPreferencesKey("reminders")
  }

  val onboarded: Flow<Boolean> = store.data.map { it[K.onboarded] ?: false }
  val studentName: Flow<String> = store.data.map { it[K.name] ?: "" }
  val activeModel: Flow<String> = store.data.map { it[K.activeModel] ?: "" }
  val answerLang: Flow<String> = store.data.map { it[K.answerLang] ?: "AUTO" }
  val defaultMode: Flow<String> = store.data.map { it[K.defaultMode] ?: "SIMPLE" }
  val autoSpeak: Flow<Boolean> = store.data.map { it[K.autoSpeak] ?: false }
  val reminders: Flow<Boolean> = store.data.map { it[K.reminders] ?: true }

  suspend fun setOnboarded() { store.edit { it[K.onboarded] = true } }
  suspend fun setName(v: String) { store.edit { it[K.name] = v.trim() } }
  suspend fun setActiveModel(v: String) { store.edit { it[K.activeModel] = v } }
  suspend fun setAnswerLang(v: String) { store.edit { it[K.answerLang] = v } }
  suspend fun setDefaultMode(v: String) { store.edit { it[K.defaultMode] = v } }
  suspend fun setAutoSpeak(v: Boolean) { store.edit { it[K.autoSpeak] = v } }
  suspend fun setReminders(v: Boolean) { store.edit { it[K.reminders] = v } }
}

/**
 * Premium entitlement source of truth. No billing provider is configured in this build, so this
 * always reports "not entitled". A future Google Play Billing integration must verify purchases
 * (ideally server-side) and only then change this value. A button press never changes it.
 */
interface EntitlementRepository {
  val isPremium: Boolean
  val billingConfigured: Boolean
}

@Singleton
class NoBillingEntitlementRepository @Inject constructor() : EntitlementRepository {
  override val isPremium: Boolean = false
  override val billingConfigured: Boolean = false
}

@Module
@InstallIn(SingletonComponent::class)
abstract class EntitlementModule {
  @Binds abstract fun bind(impl: NoBillingEntitlementRepository): EntitlementRepository
}
