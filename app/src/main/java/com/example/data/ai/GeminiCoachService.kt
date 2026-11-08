package com.example.data.ai

import com.example.BuildConfig
import com.example.data.model.DailySummary
import com.example.data.model.RecoveryState
import com.example.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiCoachService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun askCoach(
        userPrompt: String,
        currentSummary: DailySummary,
        userProfile: UserProfile,
        recentSummaries: List<DailySummary>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            val field = BuildConfig::class.java.getField("GEMINI_API_KEY")
            field.get(null) as? String ?: ""
        } catch (e: Throwable) {
            ""
        }

        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            // Intelligent on-device Sports Science Coach fallback
            return@withContext generateLocalSportsScienceResponse(userPrompt, currentSummary, userProfile, recentSummaries)
        }

        try {
            val systemContext = buildSystemContext(currentSummary, userProfile, recentSummaries)
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"

            val jsonBody = JSONObject().apply {
                val contents = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", "$systemContext\n\nUser Question: $userPrompt"))
                        })
                    })
                }
                put("contents", contents)
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 600)
                })
            }

            val request = Request.Builder()
                .url(endpoint)
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string()

            if (response.isSuccessful && !responseBody.isNullOrBlank()) {
                val parsed = JSONObject(responseBody)
                val candidates = parsed.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        return@withContext parts.getJSONObject(0).optString("text")
                    }
                }
            }

            // If API returned error or empty, fall back to offline coach
            generateLocalSportsScienceResponse(userPrompt, currentSummary, userProfile, recentSummaries)
        } catch (e: Exception) {
            generateLocalSportsScienceResponse(userPrompt, currentSummary, userProfile, recentSummaries)
        }
    }

    private fun buildSystemContext(
        summary: DailySummary,
        profile: UserProfile,
        recent: List<DailySummary>
    ): String {
        val hrvDelta = summary.hrvRmssd - summary.hrvBaselineMean
        val rhrDelta = summary.restingHeartRate - summary.rhrBaselineMean
        val avg7DayRecovery = if (recent.isNotEmpty()) recent.take(7).map { it.recoveryScore }.average().toInt() else summary.recoveryScore

        return """
            You are "Verve AI Coach", an elite athletic performance and recovery specialist (similar to the AI coach in Bevel and WHOOP).
            You analyze physiological biometrics grounded strictly in scientific literature (HRV ln-rMSSD autonomic balance, Banister cardiovascular TRIMP strain, and sleep architecture).

            User's Current Biometrics Today:
            - Recovery Score: ${summary.recoveryScore}% (${summary.recoveryState})
            - Overnight HRV (rMSSD): ${summary.hrvRmssd.toInt()} ms (30-day baseline: ${summary.hrvBaselineMean.toInt()} ms, Delta: ${if (hrvDelta >= 0) "+${hrvDelta.toInt()}" else "${hrvDelta.toInt()}"} ms)
            - Resting Heart Rate: ${summary.restingHeartRate} bpm (30-day baseline: ${summary.rhrBaselineMean.toInt()} bpm)
            - Respiratory Rate: ${summary.respiratoryRate} brpm
            - Blood Oxygen (SpO2): ${summary.spo2}%
            - Sleep Last Night: ${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m (Sleep Need: ${summary.sleepNeedMinutes / 60}h, Sleep Debt: ${summary.sleepDebtMinutes}m)
            - Deep Sleep: ${summary.deepSleepMinutes}m (${summary.deepSleepMinutes * 100 / (summary.totalSleepMinutes.coerceAtLeast(1))}%) | REM: ${summary.remSleepMinutes}m
            - Sleep Performance Score: ${summary.sleepScore}% (Efficiency: ${summary.sleepEfficiencyPercent}%)
            - Today's Accumulated Strain: ${summary.strainScore} / 21.0
            - Recommended Target Strain for Today: ${summary.targetStrainMin} - ${summary.targetStrainMax}
            - 7-Day Average Recovery: $avg7DayRecovery%

            Guidelines:
            1. Be concise, motivating, actionable, and scientifically grounded.
            2. Explain the "why" behind the numbers (parasympathetic tone vs sympathetic fatigue).
            3. Answer directly in 2-3 short structured paragraphs or bullet points.
            4. Include a reminder that this is for athletic wellness and not medical diagnosis.
        """.trimIndent()
    }

    private fun generateLocalSportsScienceResponse(
        prompt: String,
        summary: DailySummary,
        profile: UserProfile,
        recent: List<DailySummary>
    ): String {
        val p = prompt.lowercase()
        val hrvDiff = summary.hrvRmssd - summary.hrvBaselineMean
        val rhrDiff = summary.restingHeartRate - summary.rhrBaselineMean

        return when {
            p.contains("why") && (p.contains("low") || p.contains("recovery")) -> {
                val reasons = mutableListOf<String>()
                if (hrvDiff < -4.0) {
                    reasons.add("• **Autonomic Suppression:** Your overnight HRV was ${summary.hrvRmssd.toInt()} ms, which is ${-hrvDiff.toInt()} ms below your baseline (${summary.hrvBaselineMean.toInt()} ms), signaling increased sympathetic tone.")
                }
                if (rhrDiff > 2.0) {
                    reasons.add("• **Elevated Resting HR:** Your resting heart rate was ${summary.restingHeartRate} bpm (+${rhrDiff.toInt()} bpm over baseline), indicating your cardiovascular system was working harder during sleep.")
                }
                if (summary.sleepDebtMinutes > 45) {
                    reasons.add("• **Accumulated Sleep Debt:** You missed your sleep need by ${summary.sleepDebtMinutes} minutes, curtailing your cellular restorative cycle.")
                }
                if (summary.respiratoryRate > 15.8) {
                    reasons.add("• **Respiratory Elevation:** Sleeping respiratory rate of ${summary.respiratoryRate} brpm reflects potential physiological stress, late digestion, or mild inflammation.")
                }
                if (reasons.isEmpty()) {
                    reasons.add("• Your nervous system is currently consolidating prior training stimulus, with subtle variances in sleep architecture (${summary.sleepEfficiencyPercent}% efficiency).")
                }

                """
                **Why Your Recovery Is at ${summary.recoveryScore}% (${summary.recoveryState}):**

                ${reasons.joinToString("\n")}

                **Actionable Advice:**
                Target a modest strain of **${summary.targetStrainMin} - ${summary.targetStrainMax}** today. Focus on zone 1 active recovery (light walking or mobility), hydrate with electrolytes, and aim for an earlier bedtime to eliminate your ${summary.sleepDebtMinutes}-minute sleep debt.
                """.trimIndent()
            }

            p.contains("train") || p.contains("work out") || p.contains("workout") || p.contains("hard") || p.contains("rest") -> {
                when (summary.recoveryState) {
                    RecoveryState.GREEN -> """
                        **Yes! Today is a Prime Training Day (Recovery ${summary.recoveryScore}% 🟢):**

                        Your autonomic nervous system is fully primed. Overnight HRV (${summary.hrvRmssd.toInt()} ms) is thriving above your 30-day baseline, and your resting HR is calm at ${summary.restingHeartRate} bpm.

                        • **Target Strain:** **${summary.targetStrainMin} - ${summary.targetStrainMax}** (Optimal High Output)
                        • **Ideal Workouts:** High-intensity intervals (HIIT), heavy resistance training, or threshold tempo runs.
                        • **Fueling:** Ensure adequate carbohydrate intake before and protein within 45 minutes post-workout.
                    """.trimIndent()

                    RecoveryState.YELLOW -> """
                        **Moderate Training Day (Recovery ${summary.recoveryScore}% 🟡):**

                        Your body is in a steady maintenance state. You have baseline capacity, but pushing for maximal PRs today may compromise tomorrow's readiness.

                        • **Target Strain:** **${summary.targetStrainMin} - ${summary.targetStrainMax}** (Aerobic Maintenance)
                        • **Ideal Workouts:** Zone 2 steady-state cardio, moderate resistance hypertrophy work, or technical drills.
                        • **Pacing:** Listen to heart rate recovery between sets and avoid going to absolute muscular failure.
                    """.trimIndent()

                    RecoveryState.RED -> """
                        **Active Recovery Recommended (Recovery ${summary.recoveryScore}% 🔴):**

                        Your body is currently under-recovered (HRV suppressed by ${-hrvDiff.toInt()} ms). Pushing heavy cardiovascular strain today will prolong systemic fatigue and increase injury risk.

                        • **Target Strain:** **${summary.targetStrainMin} - ${summary.targetStrainMax}** (Restorative)
                        • **Recommended:** 30-minute easy walk, gentle yoga, foam rolling, and sauna or contrast showers.
                        • **Recovery Strategy:** Disconnect from screens 60 minutes before bed and target 8.5 hours in bed tonight.
                    """.trimIndent()
                }
            }

            p.contains("sleep") || p.contains("debt") -> {
                """
                **Sleep Performance Breakdown (${summary.sleepScore}%):**

                • **Time Asleep:** ${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m vs ${summary.sleepNeedMinutes / 60}h need.
                • **Current Sleep Debt:** **${summary.sleepDebtMinutes} minutes**.
                • **Deep (SWS) Sleep:** ${summary.deepSleepMinutes}m (${summary.deepSleepMinutes * 100 / summary.totalSleepMinutes.coerceAtLeast(1)}%) — crucial for physical tissue repair and growth hormone release.
                • **REM Sleep:** ${summary.remSleepMinutes}m (${summary.remSleepMinutes * 100 / summary.totalSleepMinutes.coerceAtLeast(1)}%) — essential for memory consolidation and emotional regulation.

                **Optimization Tip:**
                To extinguish your sleep debt without throwing off circadian consistency, add 25-30 minutes to your sleep window tonight rather than a large disruptive weekend binge.
                """.trimIndent()
            }

            else -> {
                """
                **Verve Performance Briefing:**

                Today your **Recovery is ${summary.recoveryScore}%** (${summary.recoveryState}), and you have accumulated **${summary.strainScore} Strain** so far towards your target of **${summary.targetStrainMin} - ${summary.targetStrainMax}**.

                • **Overnight HRV:** ${summary.hrvRmssd.toInt()} ms (Baseline: ${summary.hrvBaselineMean.toInt()} ms)
                • **Resting HR:** ${summary.restingHeartRate} bpm
                • **Sleep Score:** ${summary.sleepScore}% (${summary.totalSleepMinutes / 60}h ${summary.totalSleepMinutes % 60}m)

                Ask me anything about your training readiness, sleep architecture, heart-rate zones, or how to reach your strain goal today!
                """.trimIndent()
            }
        }
    }
}
