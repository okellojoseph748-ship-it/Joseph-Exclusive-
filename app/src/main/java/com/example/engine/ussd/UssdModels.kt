package com.example.engine.ussd

data class UssdStep(
    val stepOrder: Int,
    val inputKey: String,                // e.g. "1", "2", or "{PHONE}"
    val expectedHeaderPattern: String,   // e.g. "(?i).*select bundle.*"
    val description: String = ""
)

data class UssdFlow(
    val id: String,
    val name: String,
    val network: String,                 // SAFARICOM or AIRTEL
    val rootCode: String,                // e.g. "*544#" or "*456#"
    val steps: List<UssdStep> = emptyList(),
    val directPattern: String = "",      // e.g. "*544*50*1*{PHONE}#"
    val successKeywords: List<String> = listOf("confirmed", "successful", "purchased", "delivered", "sent to"),
    val failureKeywords: List<String> = listOf("insufficient", "invalid", "failed", "cancelled", "not allowed", "expired", "unable"),
    val expectedCompletionPhrase: String = "Bundle delivered successfully"
)

sealed class UssdResult {
    data class Success(val carrierResponse: String, val rawCode: String) : UssdResult()
    data class Failed(val error: String, val carrierResponse: String? = null) : UssdResult()
    data class StepRequired(val prompt: String, val nextExpectedInput: String) : UssdResult()
    data class SignatureMismatch(val actualPrompt: String, val expectedPattern: String) : UssdResult()
}
