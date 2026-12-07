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
package org.meshtastic.toolchain.kover

import org.jetbrains.amper.plugins.Classpath
import org.jetbrains.amper.plugins.CompilationArtifact
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.ModuleSources
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.writeText

// The agent writes its data outside the task output directories, which a rerun of either task may clear.
private fun binary(dataDir: String, module: String) = Path.of(dataDir, "$module.ic")

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun koverAgent(settings: Settings, @Input agentClasspath: Classpath, dataDir: String, moduleName: String) {
    val dir = Path.of(dataDir).createDirectories()
    val agent = agentClasspath.resolvedFiles.single { it.fileName.toString().startsWith("kover-jvm-agent") }
    binary(dataDir, moduleName).deleteIfExists()
    val args = dir.resolve("$moduleName.agent.args")
    args.writeText(
        buildString {
            appendLine("report.file=${binary(dataDir, moduleName)}")
            settings.includes.forEach { appendLine("include=$it") }
            settings.excludes.forEach { appendLine("exclude=$it") }
        },
    )
    val jvmArg = "-javaagent:$agent=file:$args"
    require(' ' !in jvmArg) { "--jvm-args splits on spaces, and the agent argument has one: $jvmArg" }
    dir.resolve("$moduleName.jvm-args").writeText(jvmArg)
    println("Kover agent ready: ./kotlin test -m $moduleName -p jvm --jvm-args=\$(cat ${dir.resolve("$moduleName.jvm-args")})")
}

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun koverReport(
    @Input cliClasspath: Classpath,
    dataDir: String,
    moduleName: String,
    @Input classes: CompilationArtifact,
    @Input sources: ModuleSources,
    @Output reportDir: Path,
) {
    val data = binary(dataDir, moduleName)
    check(data.exists()) { "no coverage data at $data: run ./kotlin do koverAgent, then the JVM tests with its --jvm-args" }
    reportDir.createDirectories()
    val command = buildList {
        add(ProcessHandle.current().info().command().orElse("java"))
        add("-cp")
        add(cliClasspath.resolvedFiles.joinToString(File.pathSeparator))
        add("kotlinx.kover.cli.MainKt")
        add("report")
        add(data.toString())
        add("--classfiles")
        add(classes.artifact.toString())
        sources.sourceDirectories.forEach {
            add("--src")
            add(it.toString())
        }
        add("--xml")
        add(Path.of(dataDir, "$moduleName.xml").toString())
        add("--html")
        add(reportDir.resolve("html").toString())
    }
    val process = ProcessBuilder(command).inheritIO().start()
    check(process.waitFor() == 0) { "kover-cli failed to write the report" }
    println("Kover report: ${Path.of(dataDir, "$moduleName.xml")} and ${reportDir.resolve("html")}")
}
