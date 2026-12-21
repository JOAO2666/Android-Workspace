package com.androidworkspace.runtime

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Replicates the C bootstrapper logic natively in Kotlin.
 *
 * Configures HOME, TMPDIR, glibc-rt/etc resolver files (hosts, resolv.conf, nsswitch.conf),
 * isolates the CA bundle from assets, and cleanses any Bionic/Termux
 * environment variables that crash glibc binaries.
 */
class EnvironmentBootstrapper(val context: Context) {

    companion object {
        private const val TAG = "EnvBootstrapper"
        private const val CERT_ASSET_NAME = "cacert.pem"
        private val setupLock = Any()
        const val PROGRESS_NARRATION_RULE_PATH = ".gemini/rules/progress-narration.md"
        const val AGENTS_RULE_PATH = ".agents/rules/progress-narration.md"
        const val ALPINE_ENV_RULE_PATH = ".gemini/rules/alpine-environment.md"
        const val AGENTS_ALPINE_ENV_RULE_PATH = ".agents/rules/alpine-environment.md"
        const val GEMINI_MD_FILE = "GEMINI.md"
        const val AGENTS_MD_FILE = "AGENTS.md"
        const val DEFAULT_SKILLS_ASSET_DIR = "default_skills"
        const val DEFAULT_SKILLS_MANIFEST = "default_skills/manifest.json"
        const val SEEDED_WEB_SKILLS_MARKER = ".seeded_web_skills"

        val PROGRESS_NARRATION_RULE = """
---
description: Enforces concise real-time progress narration before tool executions.
trigger: always_on
---

# Real-Time Progress Narration Rule

## Critical Instruction: Always Emit Visible Progress Before Tool Calls
To provide Claude-style real-time transparency and lively user feedback in AgyConsole:

1. **Mandatory Pre-Tool Visible Update**:
   - Before invoking ANY tool call or batch of tool calls, you MUST emit a concise, single-sentence visible progress update to the user.
   - Never execute tools silently without preceding visible text.
   - Example: "Checking the build configuration and dependency catalog..."
   - Example: "Inspecting `EnvironmentBootstrapper.kt` to verify filesystem setup..."
   - Example: "Running unit tests across UI components to verify regression safety..."

2. **Style and Tone (Claude-Style Narration)**:
   - **Length**: Exactly 1 concise sentence (maximum 2). Keep it crisp.
   - **Tense**: Active present continuous ("Checking...", "Searching...", "Refactoring...", "Verifying...").
   - **Clarity**: High-level, human-friendly summary of the immediate objective.
   - **No Noise**: Do not echo raw parameter JSON, command strings, or internal IDs.
   - **No CoT Leakage**: Do not expose private chain-of-thought or internal agent reasoning tokens.

3. **Phase Transitions & Milestones**:
   - When transitioning between major phases (e.g., exploration to implementation, or implementation to verification), announce the transition clearly.
   - Upon completing a major operation or tool batch, briefly state the factual result before initiating the next action.
""".trimIndent() + "\n"

        val ALPINE_ENVIRONMENT_BODY = """
# Environment & Package Management
- This is an Alpine Linux environment. Always use `apk add <package>` (from `/sbin/apk`) to install packages.
- Do not use `pkg`, `apt`, or `apt-get`.
""".trimIndent() + "\n"

        val ALPINE_ENVIRONMENT_RULE = """
---
description: Enforces Alpine Linux package management using apk add instead of pkg, apt, or apt-get.
trigger: always_on
---

""".trimIndent() + "\n\n" + ALPINE_ENVIRONMENT_BODY

        val PROGRESS_NARRATION_BODY = """
# Real-Time Progress Narration Instruction

## CRITICAL INSTRUCTION: Always Emit Visible Progress Before Tool Calls
To provide Claude-style real-time transparency and lively user feedback in AgyConsole:

1. **Mandatory Pre-Tool Visible Update**:
   - Before invoking ANY tool call or batch of tool calls, you MUST emit a concise, single-sentence visible progress update to the user.
   - Never execute tools silently without preceding visible text.
   - Example: "Checking directory contents and inspecting project structure..."
   - Example: "Installing required dependencies and packages..."
   - Example: "Executing build script and verifying output..."

2. **Style and Tone (Claude-Style Narration)**:
   - **Length**: Exactly 1 concise sentence (maximum 2). Keep it crisp.
   - **Tense**: Active present continuous ("Checking...", "Searching...", "Installing...", "Creating...").
   - **Clarity**: High-level, human-friendly summary of the immediate objective.
   - **No Noise**: Do not echo raw parameter JSON, command strings, or internal IDs.
   - **No CoT Leakage**: Do not expose private chain-of-thought or internal agent reasoning tokens.

3. **Phase Transitions & Milestones**:
   - When transitioning between major phases (e.g., exploration to implementation, or implementation to verification), announce the transition clearly.
   - Upon completing a major operation or tool batch, briefly state the factual result before initiating the next action.

""".trimIndent() + "\n\n" + ALPINE_ENVIRONMENT_BODY

        /**
         * Removes an auto-generated duplicate rule/instruction file if its content matches
         * our previously deployed boilerplate, leaving user-authored files untouched.
         */
        private fun deleteIfAutoGeneratedDuplicate(file: File, vararg knownContents: String) {
            if (!file.exists() || !file.isFile) return
            val text = file.readText().trim()
            if (text.isEmpty() || knownContents.any { it.trim() == text }) {
                file.delete()
            }
        }

        /**
         * Writes progress narration and Alpine environment rules once to `.agents/rules/`
         * (Antigravity CLI workspace rule discovery) and cleans up legacy duplicate files
         * (`GEMINI.md`, `AGENTS.md`, `.gemini/rules/ *`) if they contain only auto-deployed boilerplate.
         */
        fun writeRuleToDirectory(baseDir: File): Boolean {
            return runCatching {
                if (!baseDir.exists()) {
                    baseDir.mkdirs()
                }

                // 1. Deploy single canonical copy to .agents/rules/ (Antigravity CLI workspace discovery)
                val agentsRulesDir = File(baseDir, ".agents/rules")
                if (!agentsRulesDir.exists()) agentsRulesDir.mkdirs()
                agentsRulesDir.setReadable(true, true)
                agentsRulesDir.setWritable(true, true)
                agentsRulesDir.setExecutable(true, true)

                val agentsRuleFile = File(agentsRulesDir, "progress-narration.md")
                if (!agentsRuleFile.exists() || agentsRuleFile.readText() != PROGRESS_NARRATION_RULE) {
                    agentsRuleFile.writeText(PROGRESS_NARRATION_RULE)
                }
                agentsRuleFile.setReadable(true, true)
                agentsRuleFile.setWritable(true, true)

                val agentsAlpineRuleFile = File(agentsRulesDir, "alpine-environment.md")
                if (!agentsAlpineRuleFile.exists() || agentsAlpineRuleFile.readText() != ALPINE_ENVIRONMENT_RULE) {
                    agentsAlpineRuleFile.writeText(ALPINE_ENVIRONMENT_RULE)
                }
                agentsAlpineRuleFile.setReadable(true, true)
                agentsAlpineRuleFile.setWritable(true, true)

                // 2. Clean up legacy duplicate copies to prevent 4x system-prompt token duplication
                val legacyNarrationOnly = PROGRESS_NARRATION_BODY.substringBefore("# Environment & Package Management").trim()
                val geminiRulesDir = File(baseDir, ".gemini/rules")
                deleteIfAutoGeneratedDuplicate(File(geminiRulesDir, "progress-narration.md"), PROGRESS_NARRATION_RULE)
                deleteIfAutoGeneratedDuplicate(File(geminiRulesDir, "alpine-environment.md"), ALPINE_ENVIRONMENT_RULE)
                deleteIfAutoGeneratedDuplicate(
                    File(baseDir, GEMINI_MD_FILE),
                    PROGRESS_NARRATION_BODY,
                    legacyNarrationOnly,
                    ALPINE_ENVIRONMENT_BODY
                )
                deleteIfAutoGeneratedDuplicate(
                    File(baseDir, AGENTS_MD_FILE),
                    PROGRESS_NARRATION_BODY,
                    legacyNarrationOnly,
                    ALPINE_ENVIRONMENT_BODY
                )

                true
            }.getOrDefault(false)
        }

        private fun isSafeRelativeSkillPath(path: String): Boolean {
            if (path.isBlank() || path.startsWith("/") || path.contains("\\") || path.contains('\u0000')) {
                return false
            }
            return path.split('/').none { it.isEmpty() || it == "." || it == ".." }
        }

        private fun applyOwnerOnlyDirPermissions(dir: File) {
            runCatching { android.system.Os.chmod(dir.absolutePath, 0x1C0) }.onFailure {
                dir.setReadable(true, true)
                dir.setWritable(true, true)
                dir.setExecutable(true, true)
            }
        }

        private fun applyOwnerOnlyFilePermissions(file: File) {
            file.setReadable(true, true)
            file.setWritable(true, true)
        }

        /**
         * Seeds bundled Antigravity Web skills into `.agents/skills` (shared across Antigravity,
         * OpenCode, and Codex) and links them into `.gemini/config/skills` for global CLI discovery.
         *
         * When [forceRestore] is false, previously seeded skills are never recreated after deletion
         * and existing user edits are preserved. When [forceRestore] is true, deleted skills are
         * recreated and missing supporting files are restored without overwriting edited SKILL.md files.
         */
        internal fun seedSkillsToDirectories(
            agentsSkillsDir: File,
            geminiConfigSkillsDir: File,
            skillFilesById: Map<String, Map<String, ByteArray>>,
            forceRestore: Boolean = false
        ): Int {
            if (!agentsSkillsDir.exists()) agentsSkillsDir.mkdirs()
            if (!geminiConfigSkillsDir.exists()) geminiConfigSkillsDir.mkdirs()
            applyOwnerOnlyDirPermissions(agentsSkillsDir)
            applyOwnerOnlyDirPermissions(geminiConfigSkillsDir)

            val markerFile = File(agentsSkillsDir, SEEDED_WEB_SKILLS_MARKER)
            val seededIds = linkedSetOf<String>()
            if (markerFile.exists() && markerFile.isFile) {
                runCatching {
                    markerFile.readLines(Charsets.UTF_8)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { seededIds.add(it) }
                }
            }

            var seededCount = 0
            var markerChanged = false
            val agentsCanonical = runCatching { agentsSkillsDir.canonicalFile }.getOrDefault(agentsSkillsDir)

            for ((skillId, relFiles) in skillFilesById) {
                if (!isSafeRelativeSkillPath(skillId) || skillId.contains('/')) continue
                val skillDir = File(agentsCanonical, skillId)
                val skillMd = File(skillDir, "SKILL.md")
                val alreadyExists = skillMd.exists() && skillMd.isFile
                val wasPreviouslySeeded = skillId in seededIds

                val shouldWriteAll = !alreadyExists && (forceRestore || !wasPreviouslySeeded)
                val shouldBackfillMissingDocs = alreadyExists && forceRestore

                if (!shouldWriteAll && !shouldBackfillMissingDocs) {
                    continue
                }

                var wroteAnyForSkill = false
                if (!skillDir.exists()) {
                    skillDir.mkdirs()
                    applyOwnerOnlyDirPermissions(skillDir)
                }

                for ((relPath, bytes) in relFiles) {
                    if (!isSafeRelativeSkillPath(relPath)) continue
                    val targetFile = File(skillDir, relPath)
                    val targetCanonical = runCatching { targetFile.canonicalPath }.getOrNull() ?: continue
                    val skillPrefix = skillDir.canonicalPath.let {
                        if (it.endsWith(File.separator)) it else it + File.separator
                    }
                    if (!targetCanonical.startsWith(skillPrefix)) continue

                    if (shouldBackfillMissingDocs && targetFile.exists()) continue
                    if (!shouldWriteAll && targetFile.exists()) continue

                    targetFile.parentFile?.let { parent ->
                        if (!parent.exists()) {
                            parent.mkdirs()
                            applyOwnerOnlyDirPermissions(parent)
                        }
                    }
                    targetFile.writeBytes(bytes)
                    applyOwnerOnlyFilePermissions(targetFile)
                    wroteAnyForSkill = true
                }

                if (wroteAnyForSkill && shouldWriteAll) {
                    seededCount++
                }

                if (skillMd.exists()) {
                    ensureGlobalSkillLink(skillDir, File(geminiConfigSkillsDir, skillId), relFiles)
                    if (seededIds.add(skillId)) {
                        markerChanged = true
                    }
                }
            }

            if (markerChanged) {
                runCatching {
                    markerFile.writeText(seededIds.joinToString("\n") + "\n", Charsets.UTF_8)
                    applyOwnerOnlyFilePermissions(markerFile)
                }
            }

            return seededCount
        }

        private fun ensureGlobalSkillLink(
            sourceSkillDir: File,
            linkFile: File,
            relFiles: Map<String, ByteArray>
        ) {
            val linkPath = linkFile.toPath()
            if (java.nio.file.Files.isSymbolicLink(linkPath)) {
                val targetExists = runCatching { java.nio.file.Files.exists(linkPath) }.getOrDefault(false)
                if (targetExists) return
                runCatching { java.nio.file.Files.deleteIfExists(linkPath) }
            } else if (linkFile.exists()) {
                return
            }

            val symlinkOk = runCatching {
                java.nio.file.Files.createSymbolicLink(linkPath, sourceSkillDir.toPath())
                true
            }.getOrDefault(false)

            if (!symlinkOk) {
                // Fallback for filesystems that disallow symlinks
                runCatching {
                    linkFile.mkdirs()
                    applyOwnerOnlyDirPermissions(linkFile)
                    for ((relPath, bytes) in relFiles) {
                        if (!isSafeRelativeSkillPath(relPath)) continue
                        val copyTarget = File(linkFile, relPath)
                        if (copyTarget.exists()) continue
                        copyTarget.parentFile?.mkdirs()
                        copyTarget.writeBytes(bytes)
                        applyOwnerOnlyFilePermissions(copyTarget)
                    }
                }
            }
        }
    }

    val homeDir: File = File(context.filesDir, "home")
    val tmpDir: File = File(context.cacheDir, "tmp")
    val binDir: File = File(context.filesDir, "bin")
    val etcTlsDir: File = File(context.filesDir, "etc/tls")
    val certFile: File = File(etcTlsDir, "cert.pem")
    val glibcEtcDir: File = File(context.filesDir, "glibc-rt/etc")

    /**
     * Initializes the sandboxed filesystem layout:
     * - Creates $HOME, $TMPDIR, and $filesDir/bin
     * - Sets up bash/sh shell wrappers in bin/ so tools invoking 'bash' execute cleanly
     * - Extracts Mozilla CA bundle to $filesDir/etc/tls/cert.pem
     * - Sets up glibc-rt/etc resolver files (hosts, nsswitch.conf, resolv.conf)
     */
    fun setupFilesystem(): Result<Unit> = synchronized(setupLock) {
        runCatching {
            val tmpPath = tmpDir.toPath()
            if (java.nio.file.Files.isSymbolicLink(tmpPath) || (tmpDir.exists() && !tmpDir.isDirectory)) {
                java.nio.file.Files.deleteIfExists(tmpPath)
            }
            if (!homeDir.exists()) homeDir.mkdirs()
            if (!tmpDir.exists()) tmpDir.mkdirs()
            if (!binDir.exists()) binDir.mkdirs()
            if (!etcTlsDir.exists()) etcTlsDir.mkdirs()
            if (!glibcEtcDir.exists()) glibcEtcDir.mkdirs()

            // AUD-014: Ensure all private runtime directories have owner-only permissions (0700)
            listOf(homeDir, tmpDir, binDir, etcTlsDir, glibcEtcDir).forEach { dir ->
                runCatching { android.system.Os.chmod(dir.absolutePath, 0x1C0) }.onFailure {
                    dir.setReadable(true, true)
                    dir.setWritable(true, true)
                    dir.setExecutable(true, true)
                }
            }

            // 0. Ensure bash and sh exist as symlinks to /system/bin/sh
            // On Android 15 (API 35), scripts in filesDir fail with SELinux W^X (permission denied).
            // Symlinks to /system/bin/sh execute with valid SELinux context on host and inside PRoot.
            // Inside PRoot Alpine container, /bin/sh and /bin/bash take precedence via PATH.
            val alpineManager = AlpineManager.getInstance(context)
            val appSettings = com.androidworkspace.service.AppSettings.getInstance(context)
            val useAlpine = alpineManager.isInstalled() && appSettings.useAlpineEnvironment.value
            if (useAlpine) {
                alpineManager.ensureRootfsConfigured()
            }
            val shellTarget = "/system/bin/sh"

            fun setupShellSymlink(name: String) {
                val linkFile = File(binDir, name)
                val linkPath = linkFile.toPath()
                val alreadyValid = runCatching {
                    java.nio.file.Files.isSymbolicLink(linkPath) &&
                        android.system.Os.readlink(linkFile.absolutePath) == shellTarget
                }.getOrDefault(false)
                if (alreadyValid) return

                try {
                    java.nio.file.Files.deleteIfExists(linkPath)
                    android.system.Os.symlink(shellTarget, linkFile.absolutePath)
                    Log.i(TAG, "Symlinked $shellTarget -> ${linkFile.absolutePath}")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed creating symlink for $name: ${e.message}")
                    if (!linkFile.exists()) {
                        linkFile.writeText("#!/system/bin/sh\nexec /system/bin/sh \"$@\"\n")
                        // AUD-014: Set ownerOnly = true so runtime scripts are private to application UID
                        linkFile.setExecutable(true, true)
                        linkFile.setReadable(true, true)
                        linkFile.setWritable(true, true)
                    }
                }
            }
            setupShellSymlink("bash")
            setupShellSymlink("sh")

            // 1. Hosts file for glibc and pure-Go resolver
            val hostsContent = "127.0.0.1 localhost localhost.localdomain\n::1 localhost ip6-localhost ip6-loopback\n"
            val hostsFile = File(glibcEtcDir, "hosts")
            if (!hostsFile.exists() || runCatching { hostsFile.readText() }.getOrNull() != hostsContent) {
                writeTextAtomically(hostsFile, hostsContent)
            }

            // 2. nsswitch.conf for glibc getaddrinfo
            val nsswitchContent = "hosts: files dns\nnetworks: files\n"
            val nsswitchFile = File(glibcEtcDir, "nsswitch.conf")
            if (!nsswitchFile.exists() || runCatching { nsswitchFile.readText() }.getOrNull() != nsswitchContent) {
                writeTextAtomically(nsswitchFile, nsswitchContent)
            }

            // 3. resolv.conf with active network DNS + public fallbacks (BUG-031: dynamic refresh)
            refreshDnsResolvConf()

            // 4. Extract CA certificate bundle if missing or size mismatch
            if (!certFile.exists() || certFile.length() == 0L) {
                val tmpCert = File(certFile.parentFile, ".${certFile.name}.tmp")
                try {
                    context.assets.open(CERT_ASSET_NAME).use { input ->
                        FileOutputStream(tmpCert).use { output ->
                            input.copyTo(output)
                        }
                    }
                    tmpCert.setReadable(true, true)
                    tmpCert.setWritable(true, true)
                    replaceAtomically(tmpCert, certFile)
                    Log.i(TAG, "CA bundle extracted successfully to ${certFile.absolutePath}")
                } finally {
                    if (tmpCert.exists()) runCatching { tmpCert.delete() }
                }
            }

            // 5. Deploy automated Progress Narration rule (.gemini/rules/progress-narration.md)
            deployProgressNarrationRule().onFailure { e ->
                Log.w(TAG, "Failed deploying progress narration rule: ${e.message}")
            }

            // 6. Seed bundled Antigravity Web built-in skills into ~/.agents/skills (non-destructive)
            deployDefaultWebSkills(forceRestore = false).onFailure { e ->
                Log.w(TAG, "Failed deploying default Antigravity Web skills: ${e.message}")
            }
            Unit
        }
    }

    /**
     * Reads bundled skills listed in `assets/default_skills/manifest.json` and seeds them into
     * `~/.agents/skills/` (shared across Antigravity, OpenCode, and Codex) with global discovery
     * links in `~/.gemini/config/skills/`.
     */
    fun deployDefaultWebSkills(forceRestore: Boolean = false): Result<Int> = runCatching {
        val manifestText = context.assets.open(DEFAULT_SKILLS_MANIFEST).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val manifestJson = org.json.JSONObject(manifestText)
        val skillsArray = manifestJson.optJSONArray("skills") ?: return@runCatching 0
        val skillFilesById = LinkedHashMap<String, Map<String, ByteArray>>()
        for (i in 0 until skillsArray.length()) {
            val skillObj = skillsArray.optJSONObject(i) ?: continue
            val skillId = skillObj.optString("id").trim()
            if (skillId.isEmpty() || !isSafeRelativeSkillPath(skillId) || skillId.contains('/')) continue
            val filesArray = skillObj.optJSONArray("files") ?: continue
            val relFiles = LinkedHashMap<String, ByteArray>()
            for (j in 0 until filesArray.length()) {
                val assetRelPath = filesArray.optString(j).trim()
                val prefix = "$skillId/"
                if (!assetRelPath.startsWith(prefix)) continue
                val innerRelPath = assetRelPath.removePrefix(prefix)
                if (!isSafeRelativeSkillPath(innerRelPath)) continue
                val bytes = context.assets.open("$DEFAULT_SKILLS_ASSET_DIR/$assetRelPath").use { input ->
                    input.readBytes()
                }
                relFiles[innerRelPath] = bytes
            }
            if (relFiles.isNotEmpty()) {
                skillFilesById[skillId] = relFiles
            }
        }
        val count = seedSkillsToDirectories(
            agentsSkillsDir = File(homeDir, ".agents/skills"),
            geminiConfigSkillsDir = File(homeDir, ".gemini/config/skills"),
            skillFilesById = skillFilesById,
            forceRestore = forceRestore
        )
        Log.i(TAG, "Default Antigravity Web skills check complete (seeded=$count, forceRestore=$forceRestore)")
        count
    }

    /**
     * Deploys automated Progress Narration rules into homeDir, ~/.gemini configs, and the active workspace,
     * instructing Gemini models to emit a concise 1-sentence visible progress update before invoking tool batches.
     */
    fun deployProgressNarrationRule(targetWorkspace: File? = null): Result<Unit> = runCatching {
        // 1. Deploy canonical global rules to ~/.gemini/config/rules/ (Antigravity CLI Global Discovery)
        val globalConfigDir = File(homeDir, ".gemini/config")
        val globalRulesDir = File(globalConfigDir, "rules")
        if (!globalRulesDir.exists()) globalRulesDir.mkdirs()
        globalRulesDir.setReadable(true, true)
        globalRulesDir.setWritable(true, true)
        globalRulesDir.setExecutable(true, true)

        val globalNarrationRule = File(globalRulesDir, "progress-narration.md")
        if (!globalNarrationRule.exists() || globalNarrationRule.readText() != PROGRESS_NARRATION_RULE) {
            globalNarrationRule.writeText(PROGRESS_NARRATION_RULE)
        }
        globalNarrationRule.setReadable(true, true)
        globalNarrationRule.setWritable(true, true)

        val appSettings = runCatching { com.androidworkspace.service.AppSettings.getInstance(context) }.getOrNull()
        val useAlpine = appSettings?.useAlpineEnvironment?.value != false
        val globalAlpineRule = File(globalRulesDir, "alpine-environment.md")
        if (useAlpine) {
            if (!globalAlpineRule.exists() || globalAlpineRule.readText() != ALPINE_ENVIRONMENT_RULE) {
                globalAlpineRule.writeText(ALPINE_ENVIRONMENT_RULE)
            }
            globalAlpineRule.setReadable(true, true)
            globalAlpineRule.setWritable(true, true)
        } else {
            deleteIfAutoGeneratedDuplicate(globalAlpineRule, ALPINE_ENVIRONMENT_RULE)
        }

        runCatching {
            val alpineDir = AlpineManager.getInstance(context).alpineDir
            if (alpineDir.exists() && alpineDir.isDirectory) {
                PortableEcosystemBridge.syncGlobalAgentsMd(
                    homeDir = homeDir,
                    alpineDir = alpineDir,
                    alpineInstruction = if (useAlpine) ALPINE_ENVIRONMENT_BODY else null
                )
            }
        }

        // Clean up legacy duplicate copies in homeDir and ~/.gemini/GEMINI.md so rules are not injected multiple times
        runCatching {
            val legacyNarrationOnly = PROGRESS_NARRATION_BODY.substringBefore("# Environment & Package Management").trim()
            val geminiHomeDir = File(homeDir, ".gemini")
            deleteIfAutoGeneratedDuplicate(
                File(geminiHomeDir, GEMINI_MD_FILE),
                PROGRESS_NARRATION_BODY,
                legacyNarrationOnly,
                ALPINE_ENVIRONMENT_BODY
            )
            deleteIfAutoGeneratedDuplicate(
                File(globalConfigDir, GEMINI_MD_FILE),
                PROGRESS_NARRATION_BODY,
                legacyNarrationOnly,
                ALPINE_ENVIRONMENT_BODY
            )
            val homeAgentsRulesDir = File(homeDir, ".agents/rules")
            deleteIfAutoGeneratedDuplicate(File(homeAgentsRulesDir, "progress-narration.md"), PROGRESS_NARRATION_RULE)
            deleteIfAutoGeneratedDuplicate(File(homeAgentsRulesDir, "alpine-environment.md"), ALPINE_ENVIRONMENT_RULE)
        }

        // 2. Clean up any auto-generated duplicates in active/target workspace (global rules already cover all workspaces)
        val activeWorkspacePath = appSettings?.activeWorkspace?.value
        if (!activeWorkspacePath.isNullOrBlank()) {
            val wsDir = File(activeWorkspacePath)
            if (wsDir.exists() && wsDir.isDirectory && wsDir.canonicalPath != homeDir.canonicalPath) {
                val wsAgentsRulesDir = File(wsDir, ".agents/rules")
                deleteIfAutoGeneratedDuplicate(File(wsAgentsRulesDir, "progress-narration.md"), PROGRESS_NARRATION_RULE)
                deleteIfAutoGeneratedDuplicate(File(wsAgentsRulesDir, "alpine-environment.md"), ALPINE_ENVIRONMENT_RULE)
            }
        }
        if (targetWorkspace != null && targetWorkspace.exists() && targetWorkspace.isDirectory &&
            targetWorkspace.canonicalPath != homeDir.canonicalPath) {
            val targetAgentsRulesDir = File(targetWorkspace, ".agents/rules")
            deleteIfAutoGeneratedDuplicate(File(targetAgentsRulesDir, "progress-narration.md"), PROGRESS_NARRATION_RULE)
            deleteIfAutoGeneratedDuplicate(File(targetAgentsRulesDir, "alpine-environment.md"), ALPINE_ENVIRONMENT_RULE)
        }
        Log.i(TAG, "Global rules deployed to ${globalRulesDir.absolutePath}")
    }

    /**
     * Refreshes resolv.conf dynamically based on current active network interfaces (BUG-031).
     */
    fun refreshDnsResolvConf() {
        val resolvFile = File(glibcEtcDir, "resolv.conf")
        val dnsLines = mutableListOf<String>()
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNet = cm?.activeNetwork
            val linkProps = cm?.getLinkProperties(activeNet)
            linkProps?.dnsServers?.forEach { dns ->
                dns.hostAddress?.let { ip ->
                    if (!ip.startsWith("127.") && !ip.startsWith("::1") && !ip.startsWith("fe80")) {
                        dnsLines.add("nameserver $ip")
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not query active network DNS: ${e.message}")
        }

        // Dual-stack IPv4 & IPv6 public DNS fallbacks
        dnsLines.add("nameserver 8.8.8.8")
        dnsLines.add("nameserver 8.8.4.4")
        dnsLines.add("nameserver 1.1.1.1")
        dnsLines.add("nameserver 2001:4860:4860::8888")
        dnsLines.add("nameserver 2001:4860:4860::8844")
        dnsLines.add("nameserver 2606:4700:4700::1111")

        resolvFile.parentFile?.mkdirs()
        writeTextAtomically(resolvFile, dnsLines.distinct().joinToString("\n") + "\n")
    }

    private fun writeTextAtomically(target: File, content: String) {
        val parent = target.parentFile ?: return
        parent.mkdirs()
        val tmp = File(parent, ".${target.name}.tmp")
        try {
            tmp.writeText(content)
            tmp.setReadable(true, true)
            tmp.setWritable(true, true)
            replaceAtomically(tmp, target)
        } finally {
            if (tmp.exists()) runCatching { tmp.delete() }
        }
    }

    private fun replaceAtomically(tmp: File, target: File) {
        try {
            java.nio.file.Files.move(
                tmp.toPath(),
                target.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            java.nio.file.Files.move(
                tmp.toPath(),
                target.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    /**
     * Returns the sanitized environment map required for agy execution.
     */
    fun getEnvironment(): Map<String, String> {
        val nativeDir = context.applicationInfo.nativeLibraryDir
        val glibcLibDir = File(context.filesDir, "glibc-rt/lib").absolutePath
        val cacheLibDir = File(context.cacheDir, "glibc").absolutePath
        val alpineManager = AlpineManager.getInstance(context)
        val appSettings = com.androidworkspace.service.AppSettings.getInstance(context)
        val useAlpine = alpineManager.isInstalled() && appSettings.useAlpineEnvironment.value
        val appDir = context.filesDir.parentFile?.absolutePath ?: context.filesDir.absolutePath

        if (useAlpine) {
            alpineManager.ensureFakeProc()
        }

        val alpineGuestPath = if (useAlpine) "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:" else ""

        return mapOf(
            "HOME" to homeDir.absolutePath,
            "TMPDIR" to tmpDir.absolutePath,
            "SSL_CERT_FILE" to certFile.absolutePath,
            "GODEBUG" to "netdns=go",
            "TERM" to "xterm-256color",
            "COLORTERM" to "truecolor",
            "LANG" to "en_US.UTF-8",
            "PATH" to "$alpineGuestPath${binDir.absolutePath}:$nativeDir:/system/bin",
            "LD_LIBRARY_PATH" to "$glibcLibDir:$cacheLibDir:$nativeDir",
            "AGYA_USE_ALPINE" to if (useAlpine) "1" else "0",
            "AGYA_APP_DIR" to appDir,
            "AGYA_NATIVE_DIR" to nativeDir,
            "AGYA_ALPINE_DIR" to alpineManager.alpineDir.absolutePath
        )
    }

    /**
     * Environment variable names that must be explicitly purged from ProcessBuilder.
     */
    val clearedVars = listOf(
        "LD_PRELOAD",
        "LD_AUDIT",
        "LD_ORIGIN_PATH",
        "LD_PROFILE",
        "LD_DEBUG_OUTPUT",
        "GCONV_PATH",
        "BASH_ENV",
        "ENV",
        "NODE_OPTIONS",
        "TERMUX_VERSION"
    )
}
