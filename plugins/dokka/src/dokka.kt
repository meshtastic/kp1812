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
package org.meshtastic.toolchain.dokka

import org.jetbrains.amper.plugins.Classpath
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

private fun String.json() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun dokkaHtml(
    moduleName: String,
    moduleDirPath: String,
    @Input cliClasspath: Classpath,
    @Input pluginsClasspath: Classpath,
    outDirPath: String,
    @Output configDir: Path,
) {
    val out = Path.of(outDirPath).createDirectories()
    val src = Path.of(moduleDirPath, "src")
    val config = configDir.createDirectories().resolve("dokka.json")
    config.writeText(
        """
        {
          "moduleName": ${moduleName.json()},
          "outputDir": ${out.toString().json()},
          "pluginsClasspath": [${pluginsClasspath.resolvedFiles.joinToString { it.toString().json() }}],
          "sourceSets": [{
            "sourceSetID": {"scopeId": ${moduleName.json()}, "sourceSetName": "common"},
            "displayName": "common",
            "analysisPlatform": "common",
            "sourceRoots": [${src.toString().json()}]
          }]
        }
        """.trimIndent(),
    )
    val command = listOf(
        ProcessHandle.current().info().command().orElse("java"),
        "-cp",
        cliClasspath.resolvedFiles.joinToString(File.pathSeparator),
        "org.jetbrains.dokka.MainKt",
        config.toString(),
    )
    check(ProcessBuilder(command).inheritIO().start().waitFor() == 0) { "Dokka failed" }
    println("Dokka HTML: $out")
}
