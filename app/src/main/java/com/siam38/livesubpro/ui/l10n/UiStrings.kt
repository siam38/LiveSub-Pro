package com.siam38.livesubpro.ui.l10n

import java.util.Locale

/**
 * Runtime-localized string table for the app UI.
 * Keys are canonical English strings; missing translations fall back cleanly to English.
 */
class UiStrings(private val map: Map<String, String> = emptyMap()) {

    operator fun get(key: String): String = map[key] ?: key

    val isLocalized: Boolean get() = map.isNotEmpty()

    fun translated(key: String): String? = map[key]

    fun format(template: String, vararg args: Any?): String {
        val localized = map[template] ?: template
        if (localized != template &&
            UiStringCatalog.placeholderCount(localized) != UiStringCatalog.placeholderCount(template)
        ) {
            return typedFormat(template, args) ?: template
        }
        return typedFormat(localized, args) ?: typedFormat(template, args) ?: template
    }

    private fun typedFormat(template: String, args: Array<out Any?>): String? = try {
        String.format(Locale.getDefault(), template, *args)
    } catch (_: Throwable) {
        null
    }

    companion object {
        val EMPTY = UiStrings(emptyMap())
    }
}

/**
 * Curated English string catalog for runtime UI localization (trimmed of legacy
 * Vosk/Pro/Ad-Free dead strings and updated for the Studio UI & In-App Updater).
 */
object UiStringCatalog {

    const val appName = "LiveSub Pro"

    val ALL: List<String> = listOf(
        // Navigation & App chrome
        appName,
        "Live",
        "Overlay",
        "Tools",
        "Settings",
        "Start",
        "Start Captions",
        "Stop",
        "Pause",
        "Resume",
        "Ready",
        "Status",
        "Idle",
        "Listening",
        "Processing",
        "Paused",
        "Error",
        "History",
        "Back",
        "Close",
        "Cancel",
        "Save",
        "Delete",
        "Copy",
        "Copied",
        "Refresh",
        "Retry",
        "Dismiss",
        "Done",
        "Skip",
        "Grant",
        "Search",

        // Permissions & Audio source
        "Permissions",
        "Microphone",
        "Display over other apps",
        "Audio Source",
        "System Audio",
        "Speech Engine",
        "On-Device Sherpa",
        "Android Built-in",
        "Remote Whisper",

        // Languages
        "Languages",
        "Source (spoken)",
        "Target (translation)",
        "Swap",
        "Choose language",
        "Auto-detect source",
        "No languages match \"%s\".",
        "Download model",

        // Overlay Studio
        "Overlay Studio",
        "Style Presets",
        "Typography",
        "Text size",
        "Font",
        "Bold text",
        "Text outline",
        "Alignment",
        "Max lines",
        "Box & Position",
        "Background opacity",
        "Corner radius",
        "Overlay width",
        "Position",
        "Reset position",
        "Behavior",
        "Show original text",
        "Original above translation",
        "Auto-clear idle subtitles",
        "Auto-hide overlay controls",
        "Touch pass-through lock",
        "Pause captioning",
        "Resume captioning",
        "Minimize overlay",
        "Maximize overlay",
        "Close overlay",
        "Lock overlay",
        "Unlock overlay",

        // Tools & Models
        "Speech Models",
        "On-device speech models",
        "Installed",
        "Download",
        "Saved Presets",
        "Custom Glossary",
        "Transcript History",
        "No transcripts yet",
        "No matching transcripts",
        "Search transcripts…",
        "Clear search",
        "Clear",
        "Delete entry",
        "Export",

        // Settings & Translation
        "Appearance",
        "App theme",
        "System",
        "Light",
        "Dark",
        "Interface language",
        "Choose interface language",
        "English",
        "Machine-translated interface",
        "Translation Engine",
        "On-device (ML Kit)",
        "LibreTranslate",
        "LibreTranslate URL",
        "API key (optional)",
        "Whisper ASR URL",
        "Example: %s",
        "Endpoint sensitivity",
        "Fast",
        "Balanced",
        "Accurate",
        "Adaptive gain (AGC)",
        "DC offset filter",
        "Save transcript history",
        "History limit",
        "Clear all history",
        "Setup Guide",
        "Device & Diagnostics",
        "Report an Issue",

        // Software Updater
        "Software Update",
        "Update available",
        "View update",
        "Check for updates",
        "Up to date",
        "Include pre-releases",
        "What's New",
        "Download & Install",
        "Install Update",
        "Skip this version",
        "View on GitHub",
        "LiveSub Pro update available",
        "%s is ready to install",
        "App updates",
        "Notifies you when a new version of LiveSub Pro is available on GitHub",
        "Comments (%d)",
        "Opacity: %d%%",
        "Text size: %dsp",

        // Foreground service notification
        "Captioning in progress",
        "Listening and translating speech.",
        "Overlay is locked (touch pass-through active).",
        "Pause/Resume",

        // Onboarding
        "Welcome",
        "Live captions & translation on your device",
        "Choose your interface language",
        "You can change this later in Settings.",
        "Download later",
        "Get started",
        "Downloading translation model…",
        "Translating the interface…",
        "Translating the interface… (%d/%d)",
        "Translation failed. Tap to retry.",
        "Switch to English",
        "Current"
    ).distinct()

    private val PLACEHOLDER = Regex("%\\d*[_a-zA-Z%]")

    fun placeholderCount(text: String): Int = PLACEHOLDER.findAll(text).count()

    fun isSegmentTranslatable(segment: String): Boolean {
        val trimmed = segment.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.length < 2) return false
        if (trimmed.all { it.isWhitespace() || !it.isLetter() }) return false
        return true
    }
}