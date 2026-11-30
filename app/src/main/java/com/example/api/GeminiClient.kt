package com.example.api

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

object GeminiClient {
    fun launchOnDeviceAnalysis(context: Context, sentenceText: String) {
        val prompt = """
            Explain this sentence for a language learner.
            Include:
            1. Natural translation
            2. Word-by-word breakdown
            3. Grammar notes
            4. Common usage & alternative expressions

            Sentence: "$sentenceText"
        """.trimIndent()

        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Gemini Language Analysis", prompt)
            clipboard.setPrimaryClip(clip)

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, prompt)
                type = "text/plain"
            }

            val chooser = Intent.createChooser(sendIntent, "Analyze Sentence with Gemini").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(context, "Analysis prompt copied to clipboard", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Prompt copied. Paste it into your AI assistant.", Toast.LENGTH_LONG).show()
        }
    }
}
