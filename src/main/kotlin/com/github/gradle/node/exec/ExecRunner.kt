package com.github.gradle.node.exec

import com.github.gradle.node.NodeExtension
import com.github.gradle.node.util.ProjectApiHelper
import com.github.gradle.node.variant.explicitNodeBinDir
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.process.ExecResult
import java.io.File

/**
 * Helper function that will calculate the environment variables that should be used.
 *
 * This is operating-system aware and will check Path and PATH in additionalBinPaths on Windows
 *
 * @param execConfiguration configuration to get environment variables from
 */
fun computeEnvironment(execConfiguration: ExecConfiguration): Map<String, String> {
    val execEnvironment = mutableMapOf<String, String>()
    execEnvironment += System.getenv()
    execEnvironment += execConfiguration.environment
    if (execConfiguration.additionalBinPaths.isNotEmpty()) {
        // Take care of Windows environments that may contain "Path" OR "PATH" - both existing
        // possibly (but not in parallel as of now)
        val pathEnvironmentVariableName = if (execEnvironment["Path"] != null) "Path" else "PATH"
        val actualPath = execEnvironment[pathEnvironmentVariableName]
        val additionalPathsSerialized = execConfiguration.additionalBinPaths.joinToString(File.pathSeparator)
        execEnvironment[pathEnvironmentVariableName] =
            "${additionalPathsSerialized}${File.pathSeparator}${actualPath}"
    }
    return execEnvironment
}

fun computeWorkingDir(nodeProjectDir: DirectoryProperty, execConfiguration: ExecConfiguration): File? {
    val workingDir = execConfiguration.workingDir ?: nodeProjectDir.get().asFile
    workingDir.mkdirs()
    return workingDir
}

/**
 * Basic execution runner that runs a given ExecConfiguration.
 *
 * Specific implementations likely use the same configuration but may assign
 * different meaning to its values.
 */
/**
 * Fails with a clear message if `nodeExecutable` is set but does not point to an executable file.
 */
internal fun validateNodeExecutable(extension: NodeExtension) {
    val file = extension.nodeExecutable.orNull?.asFile ?: return
    if (!file.exists()) {
        throw GradleException("node.nodeExecutable points to '${file.absolutePath}', which does not exist")
    }
    if (!file.isFile) {
        throw GradleException("node.nodeExecutable points to '${file.absolutePath}', which is not a file")
    }
    if (!file.canExecute()) {
        throw GradleException("node.nodeExecutable points to '${file.absolutePath}', which is not executable")
    }
}

class ExecRunner {
    fun execute(projectHelper: ProjectApiHelper, extension: NodeExtension, originalConfiguration: ExecConfiguration): ExecResult {
        validateNodeExecutable(extension)
        // The directory of an explicit node goes first on PATH for every process we start
        val explicitBinDir = explicitNodeBinDir(extension)
        val execConfiguration = if (explicitBinDir == null) originalConfiguration else originalConfiguration.copy(
            additionalBinPaths = listOf(explicitBinDir.absolutePath) + originalConfiguration.additionalBinPaths
        )
        return projectHelper.exec {
            executable = execConfiguration.executable
            args = execConfiguration.args
            environment = computeEnvironment(execConfiguration)
            isIgnoreExitValue = execConfiguration.ignoreExitValue
            workingDir = computeWorkingDir(extension.nodeProjectDir, execConfiguration)
            execConfiguration.execOverrides?.execute(this)
        }
    }
}
