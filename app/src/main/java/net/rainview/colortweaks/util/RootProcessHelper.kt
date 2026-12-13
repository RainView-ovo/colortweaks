package net.rainview.colortweaks.util

import java.io.IOException

object RootProcessHelper {

    fun isPackageRunning(packageName: String): Result<Boolean> {
        return runSuCommand("pidof $packageName").mapCatching { result ->
            when {
                result.exitCode == 0 && result.stdout.isNotBlank() -> true
                result.exitCode == 1 && result.stderr.isBlank() -> false
                else -> {
                    val detail = result.stderr.ifBlank { "exit code ${result.exitCode}" }
                    throw IOException(detail)
                }
            }
        }
    }

    fun restartPackage(packageName: String): Result<Unit> {
        return runSuCommand("am force-stop $packageName").mapCatching { result ->
            if (result.exitCode != 0) {
                val detail = result.stderr.ifBlank { "exit code ${result.exitCode}" }
                throw IOException(detail)
            }
        }
    }

    private data class CommandResult(
        val exitCode: Int,
        val stdout: String,
        val stderr: String,
    )

    private fun runSuCommand(command: String): Result<CommandResult> {
        return runCatching {
            val process = ProcessBuilder("su", "-c", command).start()
            val stdout = process.inputStream.bufferedReader().use { it.readText().trim() }
            val stderr = process.errorStream.bufferedReader().use { it.readText().trim() }
            val exitCode = process.waitFor()
            CommandResult(exitCode = exitCode, stdout = stdout, stderr = stderr)
        }
    }
}
