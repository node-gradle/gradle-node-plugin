package com.github.gradle.node


import com.github.cliftonlabs.json_simple.JsonObject
import com.github.cliftonlabs.json_simple.Jsoner
import com.github.cliftonlabs.json_simple.Jsoner.mintJsonKey
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import java.io.File


/**
 * Provides a parsed view of package.json
 */
open class PackageJsonExtension(project: Project) {
    private val node: Provider<JsonObject>

    init {
        node = project.provider { project.file("package.json")
            .let(File::readText)
            .let { Jsoner.deserialize(it, JsonObject()) }
        }
    }

    val name = project.provider { node.get().getString(mintJsonKey("name", null)) }

    val version = project.provider { node.get().getString(mintJsonKey("version", null)) }

    val description = project.provider { node.get().getString(mintJsonKey("description", null)) }

    val homepage = project.provider { node.get().getString(mintJsonKey("homepage", null)) }

    val license = project.provider { node.get().getString(mintJsonKey("license", null)) }

    val private = project.provider { node.get().getBoolean(mintJsonKey("private", null)) }

    /**
     * Get the text value of a given field
     */
    fun get(name: String): String? {
        return node.get().getString(mintJsonKey(name, null))
    }

    /**
     * Get the boolean value of a given field
     */
    fun getBoolean(name: String): Boolean? {
        return node.get().getBoolean(mintJsonKey(name, null))
    }

    /**
     * Get the text value of a field containing nested objects
     *
     * e.g. <pre>{ "outer": { "inner": "nested } }</pre>
     */
    fun get(vararg name: String): String? {
        return name.dropLast(1)
            .fold(node.get()) { acc, next -> acc.getMapOrDefault(mintJsonKey(next, JsonObject())) }
            .getString(mintJsonKey(name.last(), null))
    }

    companion object {
        /**
         * Extension name in Gradle
         */
        const val NAME = "packageJson"
    }
}