package com.example.data.db

import androidx.room.*
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationSetting
import com.example.data.model.SmsTemplate
import kotlinx.coroutines.flow.Flow

@Dao
interface AutomationDao {
    // Settings
    @Query("SELECT * FROM automation_settings")
    fun getAllSettings(): Flow<List<AutomationSetting>>

    @Query("SELECT value FROM automation_settings WHERE `key` = :key")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSetting(setting: AutomationSetting)

    // Templates
    @Query("SELECT * FROM sms_templates")
    fun getAllTemplates(): Flow<List<SmsTemplate>>

    @Query("SELECT * FROM sms_templates WHERE type = :type AND isActive = 1 LIMIT 1")
    suspend fun getActiveTemplateByType(type: String): SmsTemplate?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: SmsTemplate)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<SmsTemplate>)

    @Update
    suspend fun updateTemplate(template: SmsTemplate)

    // Logs
    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 300")
    fun getRecentLogs(): Flow<List<AutomationLog>>

    @Insert
    suspend fun insertLog(log: AutomationLog)

    @Query("DELETE FROM automation_logs")
    suspend fun clearLogs()
}
