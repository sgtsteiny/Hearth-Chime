package com.example.model

data class ChangelogEntry(
    val versionName: String,
    val buildNumber: Int,
    val releaseTag: String,
    val headline: String,
    val changes: List<String>
)

/**
 * Structured build changelog surfaced in the Side Drawer's Changelog tab.
 * Add a new entry at the top of [entries] with every app version bump.
 */
object ChangelogRepository {
    val entries: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            versionName = "5.3",
            buildNumber = 9,
            releaseTag = "Current",
            headline = "Authentic Westminster Cadence, Real Chime Voices, Working Boost & Musical Key",
            changes = listOf(
                "Corrected Westminster Quarters to the exact 1325 · 3213 · 1235 · 5213 sequence (1 highest, 5 lowest) with dual-rod 5+3 hour count chimes that illuminate both rods simultaneously.",
                "Added three physically modeled real-clock chime voices—Brass Tubular, Steel Rod (Hermle style), and Bronze Tower—with realistic hammer-strike transients, stereo rod placement, and full-hour 4 o'clock previews.",
                "Repaired Chime Boost with a clean +8 dB studio loudness chain (145 Hz sub-bass trim, warm speaker-presence shelf, slow-envelope RMS sustain compression, and lookahead limiting) for an unmistakable boost without distortion.",
                "Upgraded the Chime Pitch slider into a 12-key Musical Key selector (C through B) paired with an interactive, note-labeled Chime Rod Visualizer where you can tap any rod to ring its exact note."
            )
        ),
        ChangelogEntry(
            versionName = "5.2.1",
            buildNumber = 8,
            releaseTag = "Release",
            headline = "Update Verification Release, Card Polish & Auto-Publish",
            changes = listOf(
                "Upgraded the GitHub Actions release pipeline to automatically build and publish a signed release APK whenever a new app version is pushed to main, while keeping version tags and manual runs supported.",
                "Added a live 'Last checked' timestamp to the GitHub Updates card so manual and automatic release checks give immediate visual confirmation.",
                "Added smart auto-refresh when opening Changelog & Updates if the previous release check is stale or failed, and made the sgtsteiny/Hearth-Chime header link directly to the repository."
            )
        ),
        ChangelogEntry(
            versionName = "5.2",
            buildNumber = 7,
            releaseTag = "Release",
            headline = "GitHub Releases Updates & Active-Call Auto-Mute",
            changes = listOf(
                "Linked Hearth Chime directly to the sgtsteiny/Hearth-Chime GitHub repository with automatic in-app GitHub Releases checking, drawer update badge, and one-tap browser download.",
                "Automatically mutes all clock audio—scheduled chimes, background alarms, manual previews, and pendulum tick-tock—whenever a phone or VoIP call is ringing or active, stopping any ringing chime immediately.",
                "Seamlessly restores your exact chime and tick-tock settings the moment your call ends without requiring invasive phone permissions.",
                "Added a GitHub Actions signed release workflow so pushing a version tag automatically builds and publishes a signed release APK on GitHub Releases."
            )
        ),
        ChangelogEntry(
            versionName = "5.1",
            buildNumber = 6,
            releaseTag = "Release",
            headline = "Live Volume Fix, Studio-Clean Chimes, Reworked Westminster & Cuckoo Clock",
            changes = listOf(
                "Fixed the in-app Chime Volume slider so it adjusts playing chimes live across a natural perceptual range (10% whisper to 100% full) and plays a crisp preview bell on release when idle.",
                "Eliminated high-volume roughness and choppiness by replacing wave-shaping and hardware loudness pumping with a transparent lookahead mastering limiter and clean warm speaker-clarity Boost.",
                "Reworked the Westminster chime with pure in-tune harmonic bell voicing, steady 3-beat phrase holds, and the classic parlor grandfather clock quarter and hour cadence.",
                "Added 6 new clock chimes (10 total): Ave Maria, Winchester, Canterbury, Ship's Bell, Simple Gong, and Black Forest Cuckoo.",
                "Added an animated carved Black Forest Cuckoo Clock on the main screen that automatically appears when Black Forest Cuckoo is selected, complete with a popping cuckoo door, maple-leaf pendulum, and pinecone weights."
            )
        ),
        ChangelogEntry(
            versionName = "5.0",
            buildNumber = 5,
            releaseTag = "Release",
            headline = "Louder Chimes, Battery Saver & Appearance Studio",
            changes = listOf(
                "Remastered all four clock melodies and hour strikes for louder, clearer phone-speaker projection with zero clipping or crackling.",
                "Added an optional Chime Boost switch in Chimes & Sound using hardware loudness enhancement while staying on the Notification volume channel.",
                "Overhauled Nightstand Mode into an ultra-low-power minimal AOD experience (Analog AOD & Digital AOD) with real hardware screen dimming down to 1% and 1-minute redraw cadence.",
                "Cut foreground and background battery drain: halted background ticker loops completely, paused idle pendulum/ripple animations, cached synthesized chimes on disk, switched tick-tocks to a reusable SoundPool, and paused alarms while Quick Muted.",
                "Added Appearance studio with Classic, Serif, and Monospaced font selection plus 5 curated horology color themes.",
                "Consolidated all screens and settings into a Side Navigation Drawer with this versioned Changelog tab."
            )
        ),
        ChangelogEntry(
            versionName = "4.0",
            buildNumber = 4,
            releaseTag = "Release",
            headline = "Notification Channel, Grandfather Tile & Bedside Tick-Tock",
            changes = listOf(
                "Locked scheduled chimes and chime previews to Android's Notification sound channel while keeping tick-tock beats on Media volume.",
                "Replaced the Quick Settings tile and notification icons with custom active and muted grandfather clock silhouettes.",
                "Added Hushed Felt as an ultra-quiet cushioned tick-tock option.",
                "Added a direct Tick-Tock toggle right inside the Nightstand overlay controls."
            )
        ),
        ChangelogEntry(
            versionName = "3.0",
            buildNumber = 3,
            releaseTag = "Release",
            headline = "Crackle-Free Stereo Audio Engine & Long-Press Tile",
            changes = listOf(
                "Rebuilt chime playback on 48 kHz Stereo WAV rendering with a 120 ms silent lead-in, silky attack/release envelopes, and click-free stereo room reflections.",
                "Added long-press support on the Quick Settings tile to jump straight into Hearth Chime."
            )
        ),
        ChangelogEntry(
            versionName = "2.0",
            buildNumber = 2,
            releaseTag = "Release",
            headline = "Chime Tempo, Tick-Tock Profiles & Nightstand Rotation",
            changes = listOf(
                "Added Chime Speed (0.70×–1.35×) control from Stately to Brisk with live preview.",
                "Expanded mechanical tick-tock sounds with Antique Mantel, Heirloom Watch, Whisper Wood, and Basic Clock profiles.",
                "Added Nightstand rotation lock (Auto, Portrait, Landscape) with adaptive bedside layouts and reliable preview handoff."
            )
        ),
        ChangelogEntry(
            versionName = "1.0",
            buildNumber = 1,
            releaseTag = "Initial",
            headline = "Hearth Chime Launch",
            changes = listOf(
                "Four classic clock melodies (Westminster, Whittington, St. Michael, Bim-Bam) with progressive quarter-hour phrases and hourly count strikes.",
                "Background quarter-hour chimes when the screen is off, Silent Mode scheduling with 24-hour Quiet Arc, Quick Settings tile, and Nightstand Mode."
            )
        )
    )
}
