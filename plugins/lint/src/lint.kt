/*
 * Copyright (c) 2026 Meshtastic LLC
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.meshtastic.toolchain.lint

import org.jetbrains.amper.plugins.Classpath
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.io.File
import java.nio.file.Path
import java.time.Year
import kotlin.io.path.createParentDirectories
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.walk
import kotlin.io.path.writeText

// ktlint over every Kotlin source file, reading the repo's .editorconfig, plus a license header in place of everything
// above the first package, import or file annotation.
@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun lint(
    @Input settings: Settings,
    moduleDirPath: String,
    @Input ktlintClasspath: Classpath,
    format: Boolean,
    @Output report: Path,
) {
    val moduleDir = Path.of(moduleDirPath)
    val files = moduleDir.listDirectoryEntries()
        .filter { it.isDirectory() && (it.name.startsWith("src") || it.name.startsWith("test")) }
        .flatMap { dir -> dir.walk().filter { it.isRegularFile() && it.name.endsWith(".kt") }.toList() }
        .filter { it.name !in settings.excludes }
        .sorted()
    report.createParentDirectories()
    if (files.isEmpty()) {
        report.writeText("")
        return
    }

    val headerProblems = settings.licenseHeader?.let { checkHeaders(it, files, moduleDir, format) }.orEmpty()

    val command = buildList {
        add(ProcessHandle.current().info().command().orElse("java"))
        add("-cp")
        add(ktlintClasspath.resolvedFiles.joinToString(File.pathSeparator))
        add("com.pinterest.ktlint.Main")
        add("--relative")
        if (format) add("--format")
        files.forEach { add(it.relativeTo(moduleDir).toString()) }
    }
    val process = ProcessBuilder(command).directory(moduleDir.toFile()).redirectErrorStream(true).start()
    // ktlint's embedded compiler warns about sun.misc.Unsafe on newer JREs; that says nothing about the code.
    val output = process.inputStream.bufferedReader().readLines()
        .filterNot { it.startsWith("WARNING: ") && ("Unsafe" in it || "terminally deprecated" in it) }
        .joinToString("") { "$it\n" }
    val exit = process.waitFor()
    report.writeText(output + headerProblems.joinToString("\n"))
    if (output.isNotBlank()) print(output)
    headerProblems.forEach(::println)
    check(exit == 0 && headerProblems.isEmpty()) {
        "lint found problems in ${moduleDir.name}" + if (format) "" else ": run `./kotlin do format` to fix what can be fixed"
    }
}

private val headerEnd = Regex("^(package |import |@file:)", RegexOption.MULTILINE)

private fun checkHeaders(headerFile: Path, files: List<Path>, moduleDir: Path, format: Boolean): List<String> {
    val template = headerFile.readText().trimEnd()
    val pattern = Regex(
        template.split("\$YEAR").joinToString("""\d{4}(?:-\d{4})?""") { Regex.escape(it) },
    )
    val stamped = template.replace("\$YEAR", Year.now().toString())
    return files.mapNotNull { file ->
        val text = file.readText()
        // A file with no package, import or file annotation still has to open with the header.
        val start = headerEnd.find(text)?.range?.first ?: 0
        val head = text.substring(0, start).trimEnd()
        when {
            pattern.matches(head) -> null
            start == 0 && pattern.find(text)?.range?.first == 0 -> null
            format -> {
                file.writeText(stamped + "\n\n" + text.substring(start))
                null
            }
            else -> "${file.relativeTo(moduleDir)}: missing or wrong license header"
        }
    }
}
