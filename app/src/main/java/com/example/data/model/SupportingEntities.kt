package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "automation_settings")
data class AutomationSetting(
    @PrimaryKey
    val key: String,
    val value: String
)

@Entity(tableName = "sms_templates")
data class SmsTemplate(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: String,                      // SUCCESSFUL_DELIVERY, FAILED_TRANSACTION, PENDING_MANUAL, PROMOTIONAL
    val title: String,
    val templateText: String,
    val isActive: Boolean = true
)

@Entity(tableName = "automation_logs")
data class AutomationLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val level: String = "INFO",            // INFO, WARNING, ERROR, SUCCESS
    val tag: String,                       // SMS_DETECTION, OFFER_MATCH, USSD_ENGINE, DELIVERY, SIMULATION
    val message: String,
    val details: String? = null
)
