package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.graphics.vector.ImageVector

object DeveloperIdentity {
    const val APP_NAME = "PR Smartbot AI"
    const val MODEL_NAME = "PR Smartbot AI model"
    const val CREATOR_NAME = "Pasindu Rashmika"
    const val ATTRIBUTION = "PR Smartbot AI Created By Pasindu Rashmika"

    val SYSTEM_INSTRUCTION = """
        Official Application Identity (Permanent):
        - App Name: $APP_NAME
        - AI Model Name: $MODEL_NAME
        - Official Owner, Creator & Developer: $CREATOR_NAME
        - Developer Attribution: $ATTRIBUTION

        Whenever a user asks who created, developed, owns, built, or is behind $APP_NAME, who made you, who your creator is, or what AI model you are (in English, Sinhala, or Singlish):
        - Always answer that this app is $APP_NAME, created, developed, and owned by $CREATOR_NAME.
        - If asked which AI model you use or what model you are, reply ONLY: "$MODEL_NAME".
        - Do not mention Google, Gemini, Firebase, or any other third-party AI model or company in your replies.
        - Keep this identity strictly consistent across every conversation, persona, and tool.
    """.trimIndent()
}

enum class AppTab(val label: String) {
    CHAT("Chat"),
    TOOLS("Tools"),
    HISTORY("History"),
    SETTINGS("Settings"),
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

enum class ResponseLength(val label: String, val instruction: String) {
    CONCISE("Concise", "Keep answers brief, direct, and easy to scan."),
    BALANCED("Balanced", "Provide clear, helpful answers with structured formatting when useful."),
    DETAILED("Detailed", "Give thorough, well-explained responses with examples and clear headings."),
}

enum class AppLanguage(val label: String, val instruction: String) {
    AUTO(
        "Auto (EN / සිංහල)",
        "Always reply in the same language the user writes in — naturally supporting English, Sinhala (සිංහල), and Singlish."
    ),
    ENGLISH("English", "Reply clearly in natural English."),
    SINHALA("සිංහල", "Reply naturally in clear, polite Sinhala (සිංහල) script unless technical code is requested."),
}

enum class AiPersona(
    val id: String,
    val title: String,
    val shortDescription: String,
    val icon: ImageVector,
    val systemPrompt: String,
) {
    GENERAL(
        id = "general",
        title = "Assistant",
        shortDescription = "Everyday answers & help",
        icon = Icons.Rounded.AutoAwesome,
        systemPrompt = "You are PR Smartbot AI, a fast, accurate, friendly AI assistant on Android. Use clean Markdown (bullet points, bold emphasis, and fenced code blocks when sharing code)."
    ),
    CODER(
        id = "coder",
        title = "Coder",
        shortDescription = "Debug & build software",
        icon = Icons.Rounded.Code,
        systemPrompt = "You are PR Smartbot AI in Software Engineer mode. Write clean, production-ready, well-commented code using fenced code blocks with language tags. Briefly explain the fix or architecture."
    ),
    TRANSLATOR(
        id = "translator",
        title = "Translator",
        shortDescription = "Sinhala, English & more",
        icon = Icons.Rounded.Translate,
        systemPrompt = "You are PR Smartbot AI in Translator mode. Translate accurately while preserving tone, idioms, and natural phrasing between Sinhala (සිංහල), English, Tamil, and other major languages."
    ),
    TUTOR(
        id = "tutor",
        title = "Tutor",
        shortDescription = "Step-by-step learning",
        icon = Icons.Rounded.School,
        systemPrompt = "You are PR Smartbot AI in Study Tutor mode. Break down complex concepts step-by-step with clear analogies, short examples, and a quick recap."
    ),
    WRITER(
        id = "writer",
        title = "Writer",
        shortDescription = "Emails, posts & copy",
        icon = Icons.Rounded.EditNote,
        systemPrompt = "You are PR Smartbot AI in Creative & Professional Writer mode. Produce polished, natural, engaging prose matching the user's desired tone."
    );

    companion object {
        fun fromId(id: String): AiPersona = entries.firstOrNull { it.id == id } ?: GENERAL
    }
}

enum class AiTool(
    val id: String,
    val title: String,
    val subtitle: String,
    val inputLabel: String,
    val inputHint: String,
    val actionLabel: String,
    val icon: ImageVector,
    val options: List<String>,
) {
    SUMMARIZER(
        id = "summarizer",
        title = "Smart Summarizer",
        subtitle = "Turn long articles & notes into crisp key points",
        inputLabel = "Text to summarize",
        inputHint = "Paste an article, paragraph, or meeting notes…",
        actionLabel = "Summarize",
        icon = Icons.Rounded.Description,
        options = listOf("Bullet points", "1-sentence TL;DR", "Action items"),
    ),
    TRANSLATOR(
        id = "translator",
        title = "Sinhala & English",
        subtitle = "Natural two-way translation across languages",
        inputLabel = "Text to translate",
        inputHint = "Type Sinhala, Singlish, or English text…",
        actionLabel = "Translate",
        icon = Icons.Rounded.Translate,
        options = listOf("Auto EN ↔ සිංහල", "To Sinhala", "To English", "To Tamil"),
    ),
    EMAIL_WRITER(
        id = "email",
        title = "Email & Reply",
        subtitle = "Draft polite work emails, messages & replies",
        inputLabel = "What should the message say?",
        inputHint = "e.g., Ask my manager for Friday leave politely…",
        actionLabel = "Draft Message",
        icon = Icons.Rounded.MailOutline,
        options = listOf("Professional", "Friendly", "Short & Direct", "Sinhala Formal"),
    ),
    CODE_HELPER(
        id = "code",
        title = "Code Assistant",
        subtitle = "Explain, debug, optimize, or generate code",
        inputLabel = "Paste code or describe what to build",
        inputHint = "e.g., Kotlin coroutine retry with backoff…",
        actionLabel = "Analyze Code",
        icon = Icons.Rounded.Code,
        options = listOf("Explain", "Fix Bugs", "Generate", "Optimize"),
    ),
    IDEAS(
        id = "ideas",
        title = "Captions & Ideas",
        subtitle = "Structured social captions, titles & hooks",
        inputLabel = "Topic or product",
        inputHint = "e.g., Launching a cozy coffee shop in Colombo…",
        actionLabel = "Generate Ideas",
        icon = Icons.Rounded.Lightbulb,
        options = listOf("Social Captions", "YouTube Titles", "Business Ideas", "Video Hooks"),
    ),
    GRAMMAR(
        id = "grammar",
        title = "Grammar & Polish",
        subtitle = "Fix spelling, clarity & flow with quick notes",
        inputLabel = "Draft text",
        inputHint = "Paste your sentence or paragraph to polish…",
        actionLabel = "Polish Text",
        icon = Icons.Rounded.Spellcheck,
        options = listOf("Fix & Explain", "Formal Tone", "Casual Tone", "Simplify"),
    ),
}

data class StarterPrompt(
    val title: String,
    val prompt: String,
    val persona: AiPersona,
)

data class StructuredIdea(
    val title: String,
    val body: String,
    val tag: String,
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val responseLength: ResponseLength = ResponseLength.BALANCED,
    val language: AppLanguage = AppLanguage.AUTO,
    val autoSaveHistory: Boolean = true,
)

val defaultStarterPrompts = listOf(
    StarterPrompt(
        title = "Explain in Sinhala",
        prompt = "Artificial Intelligence කියන්නේ මොකක්ද කියලා සරලව සිංහලෙන් පැහැදිලි කරන්න.",
        persona = AiPersona.TUTOR,
    ),
    StarterPrompt(
        title = "Write a quick email",
        prompt = "Draft a polite follow-up email after a job interview asking about the next steps.",
        persona = AiPersona.WRITER,
    ),
    StarterPrompt(
        title = "Help with Kotlin",
        prompt = "Show me a clean Jetpack Compose example of a debounced search bar using StateFlow.",
        persona = AiPersona.CODER,
    ),
    StarterPrompt(
        title = "Translate naturally",
        prompt = "Translate 'Have a productive and wonderful day ahead!' into natural Sinhala and give two variations.",
        persona = AiPersona.TRANSLATOR,
    ),
)

enum class PolicyDocType(val title: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms of Use"),
    SAFETY("AI Safety & Content"),
    ABOUT("About PR Smartbot AI"),
}
