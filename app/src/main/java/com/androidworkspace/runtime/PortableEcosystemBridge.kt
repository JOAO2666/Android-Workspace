package com.androidworkspace.runtime

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Coordinates portable ecosystem configs (Skills and global AGENTS.md instructions) across
 * Antigravity (host `$HOME = filesDir/home`) and Alpine PRoot runtimes (Codex & OpenCode, `$HOME = /root`).
 */
object PortableEcosystemBridge {

    private const val SYNC_MARKER_NAME = ".androidworkspace_agents_synced"

    fun canonicalSkillsDir(homeDir: File): File = File(homeDir, ".agents/skills")

    fun canonicalGlobalAgentsMd(homeDir: File): File = File(homeDir, ".agents/AGENTS.md")

    /**
     * Ensures host `.agents/skills` and corresponding PRoot guest mount points exist safely.
     * Returns `(hostPath to guestMountPath)` pairs to pass to `proot -b`.
     */
    fun prepareSkillBindMounts(homeDir: File, alpineDir: File): List<Pair<File, String>> {
        val mounts = mutableListOf<Pair<File, String>>()
        val hostSkills = canonicalSkillsDir(homeDir)
        runCatching {
            if (!hostSkills.exists()) hostSkills.mkdirs()
        }
        if (!hostSkills.exists() || !hostSkills.isDirectory) return mounts

        // Primary standard shared skills path (~/.agents/skills) for both Codex and OpenCode
        val guestAgentsSkills = File(alpineDir, "root/.agents/skills")
        runCatching {
            if (Files.isSymbolicLink(guestAgentsSkills.toPath()) ||
                (guestAgentsSkills.exists() && !guestAgentsSkills.isDirectory)
            ) {
                Files.deleteIfExists(guestAgentsSkills.toPath())
            }
            if (!guestAgentsSkills.exists()) guestAgentsSkills.mkdirs()
        }
        if (guestAgentsSkills.exists() && guestAgentsSkills.isDirectory) {
            mounts += hostSkills to "/root/.agents/skills"
        }

        // OpenCode also scans ~/.config/opencode/skills; mount only if not already a separate populated dir
        val guestOpenCodeSkills = File(alpineDir, "root/.config/opencode/skills")
        val openCodeHasOwnFiles = guestOpenCodeSkills.exists() &&
            guestOpenCodeSkills.isDirectory &&
            !Files.isSymbolicLink(guestOpenCodeSkills.toPath()) &&
            !guestOpenCodeSkills.list().isNullOrEmpty()
        if (!openCodeHasOwnFiles) {
            runCatching {
                if (Files.isSymbolicLink(guestOpenCodeSkills.toPath()) ||
                    (guestOpenCodeSkills.exists() && !guestOpenCodeSkills.isDirectory)
                ) {
                    Files.deleteIfExists(guestOpenCodeSkills.toPath())
                }
                if (!guestOpenCodeSkills.exists()) guestOpenCodeSkills.mkdirs()
            }
            if (guestOpenCodeSkills.exists() && guestOpenCodeSkills.isDirectory) {
                mounts += hostSkills to "/root/.config/opencode/skills"
            }
        }

        return mounts
    }

    /**
     * Syncs canonical global instructions (`<home>/.agents/AGENTS.md` or `<home>/AGENTS.md` or
     * `<home>/.gemini/config/AGENTS.md`) to Codex (`/root/.codex/AGENTS.md`) and OpenCode
     * (`/root/.config/opencode/AGENTS.md`) inside Alpine rootfs.
     *
     * Uses a sync-marker file per engine so user edits inside Alpine aren't silently clobbered,
     * and deleting the canonical global AGENTS.md cleans up synced copies.
     */
    fun syncGlobalAgentsMd(
        homeDir: File,
        alpineDir: File,
        alpineInstruction: String? = null
    ) {
        if (!alpineDir.exists() || !alpineDir.isDirectory) return
        val sourceFile = listOf(
            canonicalGlobalAgentsMd(homeDir),
            File(homeDir, "AGENTS.md"),
            File(homeDir, ".gemini/config/AGENTS.md")
        ).firstOrNull { it.exists() && it.isFile }

        val targetDirs = listOf(
            File(alpineDir, "root/.agents"),
            File(alpineDir, "root/.codex"),
            File(alpineDir, "root/.config/opencode")
        )

        val userContent = sourceFile?.let { runCatching { it.readText(Charsets.UTF_8) }.getOrNull() }
        val cleanAlpine = alpineInstruction?.trim()?.takeIf { it.isNotEmpty() }
        val combinedContent: String? = when {
            userContent != null && cleanAlpine != null -> {
                if (userContent.contains(cleanAlpine)) userContent
                else userContent.trimEnd() + "\n\n" + cleanAlpine + "\n"
            }
            userContent != null -> userContent
            cleanAlpine != null -> cleanAlpine + "\n"
            else -> null
        }

        if (combinedContent == null) {
            for (dir in targetDirs) {
                val marker = File(dir, SYNC_MARKER_NAME)
                val target = File(dir, "AGENTS.md")
                if (marker.exists() && target.exists()) {
                    runCatching { target.delete() }
                    runCatching { marker.delete() }
                }
            }
            return
        }

        val markerSource = sourceFile?.absolutePath ?: "alpine-environment"
        for (dir in targetDirs) {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val target = File(dir, "AGENTS.md")
                val marker = File(dir, SYNC_MARKER_NAME)
                // Write if target doesn't exist yet OR was previously managed by us
                if (!target.exists() || marker.exists()) {
                    if (!target.exists() || target.readText(Charsets.UTF_8) != combinedContent) {
                        writeFileAtomically(target, combinedContent)
                    }
                    if (!marker.exists() || marker.readText(Charsets.UTF_8).trim() != markerSource) {
                        writeFileAtomically(marker, markerSource + "\n")
                    }
                }
            }
        }
    }

    private fun writeFileAtomically(file: File, content: String) {
        val parent = file.parentFile ?: return
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${file.name}.tmp.${System.nanoTime()}")
        try {
            tmp.writeText(content, Charsets.UTF_8)
            tmp.setReadable(false, false); tmp.setReadable(true, true)
            tmp.setWritable(false, false); tmp.setWritable(true, true)
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }
}
